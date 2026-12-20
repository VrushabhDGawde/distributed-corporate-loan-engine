package com.example.onboarding_service.controller;

import com.corploan.avro.CorporateOnboardedEvent;
import com.example.onboarding_service.config.AvroProducerConfig;
import com.example.onboarding_service.entity.CorporateBorrower;
import com.example.onboarding_service.entity.OutboxEvent;
import com.example.onboarding_service.repository.CorporateBorrowerRepository;
import com.example.onboarding_service.repository.OutboxEventRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class CorporateController {

    private final CorporateBorrowerRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final KafkaTemplate<String, CorporateOnboardedEvent> avroKafkaTemplate;
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxRepository;

    public CorporateController(CorporateBorrowerRepository repository, KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper, OutboxEventRepository outboxRepository, KafkaTemplate<String, CorporateOnboardedEvent> avroKafkaTemplate) {

        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.outboxRepository = outboxRepository;
        this.avroKafkaTemplate = avroKafkaTemplate;
    }

    public record CreateCorporateRequest(String corpId, String companyName, String email, long sanctionedLimitCr) {
    }

    @GetMapping
    public List<CorporateBorrower> listAll() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    @Transactional
    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateCorporateRequest req) {
        String normalizedId = req.corpId().trim().toUpperCase();
        if (repository.existsByCorpId(normalizedId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Corp ID already exists: " + normalizedId));
        }

        CorporateBorrower saved = repository.save(new CorporateBorrower(
                normalizedId, req.companyName().trim(), req.email().trim(), req.sanctionedLimitCr()));

        // Publish Kafka Event with key = corpId (guarantees same partition & ordering!)
        String payload = objectMapper.writeValueAsString(Map.of(
                "eventId", java.util.UUID.randomUUID().toString(),
                "corpId", saved.getCorpId(),
                "companyName", saved.getCompanyName(),
                "sanctionedLimitCr", saved.getSanctionedLimitCr()
        ));
        // Atomic DB write: saved in the SAME @Transactional as corporate_borrowers!
        outboxRepository.save(new OutboxEvent(saved.getCorpId(), "corporate-onboarded", payload));
        return ResponseEntity.ok(saved);
    }

    @PostMapping("/bulk")
    public Map<String, Object> bulkOnboard(@RequestParam(defaultValue = "30") int count) {
        long batchId = System.currentTimeMillis() % 10000;
        for (int i = 1; i <= count; i++) {
            String corpId = String.format("CORP-B%d-%02d", batchId, i);
            CorporateBorrower saved = repository.save(new CorporateBorrower(
                    corpId, "Bulk Corp " + i, "bulk" + i + "@corp.com", 500));

            String payload = objectMapper.writeValueAsString(Map.of(
                    "corpId", saved.getCorpId(),
                    "companyName", saved.getCompanyName(),
                    "sanctionedLimitCr", saved.getSanctionedLimitCr()
            ));
            kafkaTemplate.send("corporate-onboarded", saved.getCorpId(), payload);
        }
        return Map.of("queued", count, "message", "Queued " + count + " corporate events to Kafka!");
    }

    @PostMapping("/avro-test")
    public Map<String, Object> sendAvro(
            @RequestParam String corpId,
            @RequestParam String companyName,
            @RequestParam long limitCr) {

        CorporateOnboardedEvent event = CorporateOnboardedEvent.newBuilder()
                .setCorpId(corpId)
                .setCompanyName(companyName)
                .setSanctionedLimitCr(limitCr)
                .setRiskRating("LOW")
                .build();

        avroKafkaTemplate.send("corporate-onboarded-avro", corpId, event);
        return Map.of("sent", corpId, "format", "AVRO_SPECIFIC_RECORD");
    }
}
