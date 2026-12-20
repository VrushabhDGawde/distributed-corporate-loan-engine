package com.example.limit_service.service;

import com.example.limit_service.repository.CreditLimitRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class LimitSagaConsumer {

    private final CreditLimitRepository repository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public LimitSagaConsumer(
            CreditLimitRepository repository,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    @KafkaListener(topics = "payment-results", groupId = "limit-saga-group")
    public void onPaymentResult(String message, Acknowledgment ack) {
        var json = objectMapper.readTree(message);
        String status = json.get("status").asText();
        if (!"FAILED".equals(status)) {
            ack.acknowledge();
            return; // Happy path: no compensation needed!
        }

        String corpId = json.get("corpId").asText();
        long amountCr = json.get("amountCr").asLong();

        repository.findByCorpId(corpId).ifPresent(limit -> {
            long refunded = Math.min(limit.getSanctionedLimitCr(), limit.getAvailableLimitCr() + amountCr);
            limit.setAvailableLimitCr(refunded);
            repository.save(limit);
            redisTemplate.opsForValue().set("limit:avail:" + corpId, String.valueOf(refunded));
            System.out.printf("[SAGA COMPENSATE] Refunded +%d Cr to %s -> Available=%d Cr%n",
                    amountCr, corpId, refunded);
        });
        ack.acknowledge();
    }
}