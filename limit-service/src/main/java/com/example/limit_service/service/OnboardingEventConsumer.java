package com.example.limit_service.service;

import com.example.limit_service.entity.CreditLimit;
import com.example.limit_service.entity.ProcessedEvent;
import com.example.limit_service.repository.CreditLimitRepository;
import com.example.limit_service.repository.ProcessedEventRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class OnboardingEventConsumer {

    private final CreditLimitRepository repository;
    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEventRepository;

    public OnboardingEventConsumer(CreditLimitRepository repository, ObjectMapper objectMapper, ProcessedEventRepository processedEventRepository) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    @KafkaListener(topics = "corporate-onboarded", groupId = "limit-service-group")
    public void onCorporateOnboarded(ConsumerRecord<String, String> record, Acknowledgment ack) {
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
        String eventId = json.has("eventId") ? json.get("eventId").asText() : record.key();

        // 1. Idempotency Check: Agar yeh eventId pehle process ho chuka hai, skip!
        if (processedEventRepository.existsByEventId(eventId)) {
            System.out.println("[IDEMPOTENT SKIP] Duplicate event ignored: " + eventId);
            ack.acknowledge();
            return;
        }
        if ("CORP-POISON".equals(corpId) || limitCr <= 0) {
            throw new IllegalArgumentException("POISON PILL! Invalid corporate limit for: " + corpId);
        }
        if (repository.findByCorpId(corpId).isEmpty()) {
            repository.save(new CreditLimit(corpId, companyName, limitCr));
            System.out.println("[KAFKA CONSUMER] Saved limit in limit_db for " + corpId);
        }
        processedEventRepository.save(new ProcessedEvent(eventId));
        // 4. Commit Offset ONLY after DB commit succeeds!
        ack.acknowledge();
        System.out.println("[KAFKA ACK] Processed & Committed eventId=" + eventId);
    }

    @KafkaListener(topics = "corporate-onboarded-dlt", groupId = "limit-dlq-group")
    public void onDeadLetter(ConsumerRecord<String, String> record, Acknowledgment ack) {
        System.err.printf("[DLQ ALERT] Poison pill moved to DLT! key=%s | value=%s%n",
                record.key(), record.value());
        ack.acknowledge();
    }
}