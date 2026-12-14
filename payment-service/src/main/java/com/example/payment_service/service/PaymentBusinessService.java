package com.example.payment_service.service;

import com.example.payment_service.entity.PaymentSettlement;
import com.example.payment_service.repository.PaymentSettlementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentBusinessService {

    private final PaymentSettlementRepository repository;
    private volatile boolean forceFail = false;
    private volatile long delayMs = 0;

    public PaymentBusinessService(PaymentSettlementRepository repository) {
        this.repository = repository;
    }

    public boolean isForceFail() {
        return forceFail;
    }

    public boolean toggleFail() {
        this.forceFail = !this.forceFail;
        return this.forceFail;
    }

    public long getDelayMs() {
        return delayMs;
    }

    public void setDelayMs(long delayMs) {
        this.delayMs = Math.max(0, delayMs);
    }

    public List<PaymentSettlement> getHistory() {
        return repository.findAllByOrderByIdDesc();
    }

    @Transactional
    public Map<String, Object> processRtgs(String corpId, long amount) {
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        String txnId = "RTGS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (forceFail) {
            repository.save(new PaymentSettlement(txnId, corpId, amount, "FAILED"));
            return Map.of(
                    "settled", false,
                    "txnId", txnId,
                    "corpId", corpId,
                    "amountCr", amount,
                    "message", "RTGS Gateway Down (Simulated Failure)"
            );
        }

        repository.save(new PaymentSettlement(txnId, corpId, amount, "SETTLED"));
        return Map.of(
                "settled", true,
                "txnId", txnId,
                "corpId", corpId,
                "amountCr", amount,
                "message", "RTGS Settled"
        );
    }
}