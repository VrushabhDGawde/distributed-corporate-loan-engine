package com.example.limit_service.service;

import com.example.limit_service.entity.CreditLimit;
import com.example.limit_service.repository.CreditLimitRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RedisCacheService {

    private final CreditLimitRepository repository;
    private final StringRedisTemplate redisTemplate;
    private final RedisLockService lockService;

    public RedisCacheService(CreditLimitRepository repository, StringRedisTemplate redisTemplate, RedisLockService lockService) {
        this.repository = repository;
        this.redisTemplate = redisTemplate;
        this.lockService = lockService;
    }

    // WITHOUT REDIS: Har single read seedhe Postgres DB par hit karta hai!
    public Map<String, Object> getCachedLimit(String corpId, AtomicInteger dbHitCounter) {
        String cacheKey = "cache:limit:" + corpId;
        String cached = redisTemplate.opsForValue().get(cacheKey);
        if ("NULL".equals(cached)) {
            return Map.of("corpId", corpId, "found", false, "source", "REDIS_NULL_CACHE");
        }
        if (cached != null) {
            return Map.of("corpId", corpId, "found", true, "availableLimitCr", Long.parseLong(cached), "source", "REDIS_CACHE_HIT");
        }

        String lockKey = "lock:cache:" + corpId;
        String token = lockService.tryLock(lockKey, 3000);

        try {
            cached = redisTemplate.opsForValue().get(cacheKey);
            if ("NULL".equals(cached)) {
                return Map.of("corpId", corpId, "found", false, "source", "REDIS_NULL_CACHE");
            }
            if (cached != null) {
                return Map.of("corpId", corpId, "found", true, "availableLimitCr", Long.parseLong(cached), "source", "REDIS_CACHE_HIT_AFTER_WAIT");
            }

            if (dbHitCounter != null) dbHitCounter.incrementAndGet();
            CreditLimit dbLimit = repository.findByCorpId(corpId).orElse(null);

            if (dbLimit == null) {
                redisTemplate.opsForValue().set(cacheKey, "NULL", Duration.ofSeconds(15));
                return Map.of("corpId", corpId, "found", false, "source", "POSTGRES_DIRECT_NOT_FOUND");
            }
            redisTemplate.opsForValue().set(cacheKey, String.valueOf(dbLimit.getAvailableLimitCr()), Duration.ofSeconds(30));
            return Map.of("corpId", corpId, "found", true, "availableLimitCr", dbLimit.getAvailableLimitCr(), "source", "POSTGRES_DIRECT");
        } finally {
            lockService.unlock(lockKey, token);
        }
    }

    public Map<String, Object> runStampedeTest(String corpId, int threads) {
        redisTemplate.delete("cache:limit:" + corpId);
        AtomicInteger dbHits = new AtomicInteger(0);

        CountDownLatch gate = new CountDownLatch(1);
        List<Thread> workers = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(() -> {
                try {
                    gate.await();
                    getCachedLimit(corpId, dbHits);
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

        return Map.of("threads", threads, "dbHits", dbHits.get(), "message", String.format("%d parallel reads -> Postgres DB Hits: %d (NO REDIS!)", threads, dbHits.get()));
    }

    public Map<String, Object> runPenetrationTest(String fakeCorpId, int requests) {
        AtomicInteger dbHits = new AtomicInteger(0);

        for (int i = 0; i < requests; i++) {
            getCachedLimit(fakeCorpId, dbHits);
        }

        return Map.of("requests", requests, "dbHits", dbHits.get(), "message", String.format("%d fake requests for %s -> Postgres DB Hits: %d (NO REDIS!)", requests, fakeCorpId, dbHits.get()));
    }
}