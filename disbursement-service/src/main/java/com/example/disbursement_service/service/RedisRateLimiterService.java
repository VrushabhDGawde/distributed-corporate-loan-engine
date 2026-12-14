package com.example.disbursement_service.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class RedisRateLimiterService {

    // Sliding Window Log (ZSET):
    // KEYS[1] = rate:limit:<corpId>
    // ARGV[1] = windowStartMs, ARGV[2] = nowMs, ARGV[3] = maxRequests, ARGV[4] = uniqueMember, ARGV[5] = windowMs
    private static final String SLIDING_WINDOW_LUA = """
            redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, tonumber(ARGV[1]))
            local count = redis.call('ZCARD', KEYS[1])
            if count < tonumber(ARGV[3]) then
                redis.call('ZADD', KEYS[1], tonumber(ARGV[2]), ARGV[4])
                redis.call('PEXPIRE', KEYS[1], tonumber(ARGV[5]))
                return 1
            else
                return 0
            end
            """;

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> script;

    public RedisRateLimiterService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.script = new DefaultRedisScript<>(SLIDING_WINDOW_LUA, Long.class);
    }

    public boolean isAllowed(String corpId, int maxRequests, long windowMs) {
        long now = System.currentTimeMillis();
        long windowStart = now - windowMs;
        String key = "rate:limit:" + corpId;
        String member = now + "-" + UUID.randomUUID();

        Long allowed = redisTemplate.execute(
                script,
                List.of(key),
                String.valueOf(windowStart),
                String.valueOf(now),
                String.valueOf(maxRequests),
                member,
                String.valueOf(windowMs)
        );
        return allowed != null && allowed == 1L;
    }
}