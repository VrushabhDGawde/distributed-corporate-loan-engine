package com.example.limit_service.service;

import com.example.limit_service.entity.CreditLimit;
import com.example.limit_service.repository.CreditLimitRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class RedisLuaLimitService {

    // Atomic Lua: returns >= 0 (new balance), -1 (key missing), -2 (insufficient limit)
    private static final String DEDUCT_LUA = """
            local current = tonumber(redis.call('GET', KEYS[1]))
            if not current then
                return -1
            end
            local amount = tonumber(ARGV[1])
            if current >= amount then
                return redis.call('DECRBY', KEYS[1], amount)
            else
                return -2
            end
            """;

    private final StringRedisTemplate redisTemplate;
    private final CreditLimitRepository repository;
    private final DefaultRedisScript<Long> deductScript;

    public RedisLuaLimitService(StringRedisTemplate redisTemplate, CreditLimitRepository repository) {
        this.redisTemplate = redisTemplate;
        this.repository = repository;
        this.deductScript = new DefaultRedisScript<>(DEDUCT_LUA, Long.class);
    }

    @Transactional
    public Map<String, Object> deductAtomic(String corpId, long amount) {
        String key = "limit:avail:" + corpId;

        Long result = redisTemplate.execute(deductScript, List.of(key), String.valueOf(amount));

        // Cache miss (-1): warm Redis from Postgres once, then retry Lua
        if (result != null && result == -1L) {
            CreditLimit dbLimit = repository.findByCorpId(corpId).orElse(null);
            if (dbLimit == null) {
                return Map.of("approved", false, "corpId", corpId, "availableLimitCr", 0, "message", "Corp not found");
            }
            redisTemplate.opsForValue().setIfAbsent(key, String.valueOf(dbLimit.getAvailableLimitCr()));
            result = redisTemplate.execute(deductScript, List.of(key), String.valueOf(amount));
        }

        if (result != null && result >= 0) {
            repository.syncLowerLimit(corpId, result);
            return Map.of(
                    "approved", true,
                    "corpId", corpId,
                    "availableLimitCr", result,
                    "message", "Deducted atomically via Redis Lua"
            );
        }

        String currentVal = redisTemplate.opsForValue().get(key);
        long avail = currentVal != null ? Long.parseLong(currentVal) : 0L;
        return Map.of(
                "approved", false,
                "corpId", corpId,
                "availableLimitCr", avail,
                "message", "Insufficient limit (Redis Lua)"
        );
    }

    public void resetRedisLimits(List<CreditLimit> limits) {
        for (CreditLimit l : limits) {
            redisTemplate.opsForValue().set("limit:avail:" + l.getCorpId(), String.valueOf(l.getSanctionedLimitCr()));
        }
    }
}