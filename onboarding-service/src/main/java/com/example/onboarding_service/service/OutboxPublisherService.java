package com.example.onboarding_service.service;

import com.example.onboarding_service.entity.OutboxEvent;
import com.example.onboarding_service.repository.OutboxEventRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class OutboxPublisherService {

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisherService(OutboxEventRepository outboxRepository, KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxRepository.findByStatusOrderByIdAsc("PENDING");
        for (OutboxEvent event : pending) {
            try {
                // Wait for Kafka broker ACK before marking SENT!
                kafkaTemplate.send(event.getTopic(), event.getAggregateId(), event.getPayload())
                        .get(3, TimeUnit.SECONDS);
                event.setStatus("SENT");
                outboxRepository.save(event);
                System.out.println("[OUTBOX POLLER] Published & marked SENT: " + event.getAggregateId());
            } catch (Exception e) {
                System.err.println("[OUTBOX POLLER] Kafka unreachable, will retry: " + event.getAggregateId());
                break; // Preserve ordering: stop this batch until Kafka is back!
            }
        }
    }
}