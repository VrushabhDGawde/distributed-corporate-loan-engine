package com.example.disbursement_service.service;

import com.example.disbursement_service.entity.DisbursementOrder;
import com.example.disbursement_service.repository.DisbursementOrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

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

    public DisbursementBusinessService(
            DisbursementOrderRepository repository,
            @Value("${services.limit.url}") String limitUrl,
            @Value("${services.payment.url}") String paymentUrl, RedisRateLimiterService rateLimiter) {
        this.repository = repository;
        this.restClient = RestClient.create();
        this.limitUrl = limitUrl;
        this.paymentUrl = paymentUrl;
        this.rateLimiter = rateLimiter;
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
            Map<String, Object> payRes = restClient.post()
                    .uri(paymentUrl + "/api/payments/rtgs?corpId={corpId}&amount={amount}", corpId, amountCr)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });

            String txnId = payRes != null ? String.valueOf(payRes.get("txnId")) : "RTGS-OK";
            return repository.save(new DisbursementOrder(orderId, corpId, amountCr,
                    "COMPLETED", "Settled via " + txnId));
        } catch (Exception e) {
            // INTENTIONAL SPLIT-BRAIN BUG: Limit already deducted in Step 1, RTGS failed here!
            return repository.save(new DisbursementOrder(orderId, corpId, amountCr,
                    "FAILED_AFTER_LIMIT_DEDUCTION",
                    "SPLIT-BRAIN BUG! Limit deducted, but RTGS failed: " + e.getMessage()));
        }
    }
}
