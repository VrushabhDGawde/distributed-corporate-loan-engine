package com.example.limit_service.service;

import com.example.limit_service.entity.CreditLimit;
import com.example.limit_service.repository.CreditLimitRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

@Service
public class LimitBusinessService {

    private final CreditLimitRepository repository;
    private final RedisLockService lockService;
    private final RedisLuaLimitService luaLimitService;
    private final TransactionTemplate transactionTemplate;
    private final StringRedisTemplate redisTemplate;


    public LimitBusinessService(
            CreditLimitRepository repository,
            RedisLockService lockService,
            RedisLuaLimitService luaLimitService,
            TransactionTemplate transactionTemplate,
            StringRedisTemplate redisTemplate) {
        this.repository = repository;
        this.lockService = lockService;
        this.luaLimitService = luaLimitService;
        this.transactionTemplate = transactionTemplate;
        this.redisTemplate = redisTemplate;
    }

    public List<CreditLimit> getAll() {
        return repository.findAll(Sort.by("id"));
    }

    public CreditLimit getByCorpId(String corpId) {
        return repository.findByCorpId(corpId).orElse(null);
    }

    public Map<String, Object> deductWithLock(String corpId, long amount) {
        String lockKey = "lock:limit:" + corpId;
        String token = lockService.tryLock(lockKey, 3000);
        if (token == null) {
            return Map.of("approved", false, "corpId", corpId, "availableLimitCr", 0, "message", "Busy, try again");
        }
        try {
            // Execute DB update in its own committed transaction BEFORE releasing the Redis lock
            return transactionTemplate.execute(status -> deductLimitInDb(corpId, amount));
        } finally {
            lockService.unlock(lockKey, token);
        }
    }

    public Map<String, Object> simulateLockRace(String corpId, long amount, int threads) {
        return runConcurrentRace(
                "Race",
                corpId,
                amount,
                threads,
                () -> Boolean.TRUE.equals(deductWithLock(corpId, amount).get("approved"))
        );
    }

    public Map<String, Object> deductWithLua(String corpId, long amount) {
        return luaLimitService.deductAtomic(corpId, amount);
    }

    public Map<String, Object> simulateLuaRace(String corpId, long amount, int threads) {
        return runConcurrentRace(
                "Lua Race",
                corpId,
                amount,
                threads,
                () -> Boolean.TRUE.equals(luaLimitService.deductAtomic(corpId, amount).get("approved"))
        );
    }

    public Map<String, String> resetAll() {
        transactionTemplate.executeWithoutResult(status -> {
            List<CreditLimit> all = repository.findAll();
            all.forEach(l -> l.setAvailableLimitCr(l.getSanctionedLimitCr()));
            repository.saveAll(all);
        });
        return Map.of("status", "reset");
    }

    public Map<String, String> resetDbAndRedis() {
        resetAll();
        luaLimitService.resetRedisLimits(getAll());
        return Map.of("status", "reset-db-and-redis");
    }

    private Map<String, Object> deductLimitInDb(String corpId, long amount) {
        CreditLimit limit = repository.findByCorpId(corpId).orElse(null);
        if (limit == null) {
            return Map.of("approved", false, "corpId", corpId, "availableLimitCr", 0, "message", "Corp not found");
        }

        long currentAvailable = limit.getAvailableLimitCr();
        try {
            Thread.sleep(60);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        if (currentAvailable >= amount) {
            limit.setAvailableLimitCr(currentAvailable - amount);
            repository.save(limit);
            return Map.of(
                    "approved", true,
                    "corpId", corpId,
                    "availableLimitCr", limit.getAvailableLimitCr(),
                    "message", "Limit deducted"
            );
        }
        return Map.of(
                "approved", false,
                "corpId", corpId,
                "availableLimitCr", currentAvailable,
                "message", "Insufficient limit"
        );
    }

    private Map<String, Object> runConcurrentRace(
            String label,
            String corpId,
            long amount,
            int threads,
            BooleanSupplier deductAction) {

        CreditLimit before = getByCorpId(corpId);
        if (before == null) {
            return Map.of("oversold", false, "message", "Account not found: " + corpId);
        }

        CountDownLatch gate = new CountDownLatch(1);
        AtomicInteger approved = new AtomicInteger();
        List<Thread> workers = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(() -> {
                try {
                    gate.await();
                    if (deductAction.getAsBoolean()) {
                        approved.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            workers.add(t);
            t.start();
        }

        gate.countDown();
        for (Thread t : workers) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        CreditLimit after = getByCorpId(corpId);
        long totalApproved = approved.get() * amount;
        boolean oversold = totalApproved > before.getAvailableLimitCr();

        String msg = String.format(
                "%s (%d threads x %d Cr): Approved %d/%d (%d Cr total) | Available: %d Cr -> %d Cr",
                label, threads, amount, approved.get(), threads, totalApproved,
                before.getAvailableLimitCr(), after.getAvailableLimitCr());

        return Map.of("oversold", oversold, "message", oversold ? "RACE BUG! " + msg : msg);
    }

    public Map<String, Object> runGcPauseTest(String corpId, boolean useFence) {
        CreditLimit initial = getByCorpId(corpId);
        if (initial == null) {
            return Map.of("corrupted", false, "message", "Corp not found");
        }

        // Thread A gets 2s lock, reads DB, then hits 3s GC pause!
        long fenceA = lockService.nextFenceToken(corpId);
        String lockKey = "lock:gc:" + corpId;
        redisTemplate.opsForValue().set(lockKey, "thread-A", java.time.Duration.ofSeconds(2));

        long readByA = initial.getAvailableLimitCr(); // e.g. 500 Cr
        StringBuilder log = new StringBuilder();

        Thread threadA = new Thread(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            long staleValueFromA = readByA - 100; // Thread A thinks it's deducting from 500 -> 400!
            if (useFence) {
                int updated = transactionTemplate.execute(s ->
                        repository.updateWithFence(corpId, staleValueFromA, fenceA));
                log.append(" | Thread-A (fence=").append(fenceA).append(") woke up -> DB rows updated=").append(updated);
            } else {
                transactionTemplate.executeWithoutResult(s -> {
                    CreditLimit l = repository.findByCorpId(corpId).orElseThrow();
                    l.setAvailableLimitCr(staleValueFromA); // Blind overwrite!
                    repository.save(l);
                });
                log.append(" | Thread-A (no fence) woke up -> BLINDLY OVERWROTE DB with ").append(staleValueFromA);
            }
        });

        Thread threadB = new Thread(() -> {
            try {
                Thread.sleep(2200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            // Lock expired at 2.0s! Thread B grabs new lock + higher fence token
            long fenceB = lockService.nextFenceToken(corpId);
            redisTemplate.opsForValue().set(lockKey, "thread-B", java.time.Duration.ofSeconds(5));
            transactionTemplate.executeWithoutResult(s -> {
                if (useFence) {
                    repository.updateWithFence(corpId, readByA - 100, fenceB);
                } else {
                    CreditLimit l = repository.findByCorpId(corpId).orElseThrow();
                    l.setAvailableLimitCr(l.getAvailableLimitCr() - 100);
                    repository.save(l);
                }
            });
            log.append("Thread-B (fence=").append(fenceB).append(") committed ").append(readByA - 100);
        });

        threadA.start();
        threadB.start();
        try {
            threadA.join();
            threadB.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Notice: Both A and B deducted 100 Cr each -> expected remaining = readByA - 200 (or B won cleanly & A rejected)
        CreditLimit after = getByCorpId(corpId);
        boolean corrupted = !useFence;
        String msg = String.format("%s | Final DB Available: %d Cr", log, after.getAvailableLimitCr());
        return Map.of("corrupted", corrupted, "message", msg);
    }
}
