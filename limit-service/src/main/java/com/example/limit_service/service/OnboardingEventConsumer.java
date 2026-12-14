package com.example.limit_service.service;

import com.example.limit_service.entity.CreditLimit;
import com.example.limit_service.repository.CreditLimitRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class OnboardingEventConsumer {

    private final CreditLimitRepository repository;
    private final ObjectMapper objectMapper;

    public OnboardingEventConsumer(CreditLimitRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "corporate-onboarded", groupId = "limit-service-group")
    public void onCorporateOnboarded(ConsumerRecord<String, String> record) {
        System.out.printf("[KAFKA CONSUMER] key=%s | partition=%d | offset=%d | value=%s%n",
                record.key(), record.partition(), record.offset(), record.value());

        try {
            Thread.sleep(1000); // Simulate 1s heavy KYC / DB work
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        JsonNode json = objectMapper.readTree(record.value());
        String corpId = json.get("corpId").asText();
        String companyName = json.get("companyName").asText();
        long limitCr = json.get("sanctionedLimitCr").asLong();

        if (repository.findByCorpId(corpId).isEmpty()) {
            repository.save(new CreditLimit(corpId, companyName, limitCr));
            System.out.println("[KAFKA CONSUMER] Saved limit in limit_db for " + corpId);
        }
    }
}