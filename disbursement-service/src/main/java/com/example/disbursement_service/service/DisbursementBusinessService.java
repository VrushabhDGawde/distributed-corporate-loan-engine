package com.example.disbursement_service.service;

import com.example.disbursement_service.entity.DisbursementOrder;
import com.example.disbursement_service.repository.DisbursementOrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DisbursementBusinessService {

    private final DisbursementOrderRepository repository;
    private final RestClient restClient;
    private final String limitUrl;
    private final String paymentUrl;
    private final RedisRateLimiterService rateLimiter;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public DisbursementBusinessService(
            DisbursementOrderRepository repository,
            @Value("${services.limit.url}") String limitUrl,
            @Value("${services.payment.url}") String paymentUrl, RedisRateLimiterService rateLimiter, KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.repository = repository;
        this.restClient = RestClient.create();
        this.limitUrl = limitUrl;
        this.paymentUrl = paymentUrl;
        this.rateLimiter = rateLimiter;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public List<DisbursementOrder> getAllOrders() {
        return repository.findAllByOrderByIdDesc();
    }

    public DisbursementOrder disburse(String corpId, long amountCr) {
        String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        // Step 0: Distributed Rate Limiter (Max 3 requests per 10 seconds per corpId)
        if (!rateLimiter.isAllowed(corpId, 3, 10_000)) {
            return repository.save(new DisbursementOrder(orderId, corpId, amountCr,
                    "RATE_LIMITED", "429 Too Many Requests: Max 3 drawdowns per 10s"));
        }
        // Step 1: Deduct limit synchronously (8082)
        try {
            Map<String, Object> limitRes = restClient.post()
                    .uri(limitUrl + "/api/limits/{corpId}/deduct?amount={amount}", corpId, amountCr)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });

            if (limitRes == null || !Boolean.TRUE.equals(limitRes.get("approved"))) {
                return repository.save(new DisbursementOrder(orderId, corpId, amountCr,
                        "REJECTED_BY_LIMIT", "Limit rejected"));
            }
        } catch (Exception e) {
            return repository.save(new DisbursementOrder(orderId, corpId, amountCr,
                    "FAILED_LIMIT_CALL", e.getMessage()));
        }

        // Step 2: Settle RTGS synchronously (8084)
        try {
            // Step 2 (SAGA): Save as PENDING_PAYMENT & publish to Kafka (non-blocking!)
            DisbursementOrder order = repository.save(new DisbursementOrder(
                    orderId, corpId, amountCr, "PENDING_PAYMENT", "Waiting for RTGS settlement..."));

            String event = objectMapper.writeValueAsString(Map.of(
                    "orderId", orderId,
                    "corpId", corpId,
                    "amountCr", amountCr
            ));
            kafkaTemplate.send("payment-requests", corpId, event);
            return order;
        } catch (Exception e) {
            // INTENTIONAL SPLIT-BRAIN BUG: Limit already deducted in Step 1, RTGS failed here!
            return repository.save(new DisbursementOrder(orderId, corpId, amountCr,
                    "FAILED_AFTER_LIMIT_DEDUCTION",
                    "SPLIT-BRAIN BUG! Limit deducted, but RTGS failed: " + e.getMessage()));
        }
    }

    @KafkaListener(topics = "payment-results", groupId = "disbursement-saga-group")
    public void onPaymentResult(String message) {
        var json = objectMapper.readTree(message);
        String orderId = json.get("orderId").asText();
        String status = json.get("status").asText();
        String txnId = json.get("txnId").asText();

        repository.findByOrderId(orderId).ifPresent(order -> {
            if ("SETTLED".equals(status)) {
                order.setStatus("COMPLETED");
                order.setMessage("Settled via " + txnId);
            } else {
                order.setStatus("ROLLED_BACK");
                order.setMessage("RTGS Failed (" + txnId + ") -> Compensating limit refund triggered!");
            }
            repository.save(order);
        });
    }
}
