package com.example.payment_service.service;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Service
public class PaymentSagaListener {

    private final PaymentBusinessService paymentService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public PaymentSagaListener(
            PaymentBusinessService paymentService,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper) {
        this.paymentService = paymentService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "payment-requests", groupId = "payment-saga-group")
    public void onPaymentRequest(String message) {
        var json = objectMapper.readTree(message);
        String orderId = json.get("orderId").asText();
        String corpId = json.get("corpId").asText();
        long amountCr = json.get("amountCr").asLong();

        Map<String, Object> res = paymentService.processRtgs(corpId, amountCr);
        boolean settled = Boolean.TRUE.equals(res.get("settled"));

        String resultEvent = objectMapper.writeValueAsString(Map.of(
                "orderId", orderId,
                "corpId", corpId,
                "amountCr", amountCr,
                "txnId", String.valueOf(res.get("txnId")),
                "status", settled ? "SETTLED" : "FAILED"
        ));
        kafkaTemplate.send("payment-results", corpId, resultEvent);
        System.out.printf("[PAYMENT SAGA] %s -> %s (%s)%n", orderId, settled ? "SETTLED" : "FAILED", corpId);
    }
}