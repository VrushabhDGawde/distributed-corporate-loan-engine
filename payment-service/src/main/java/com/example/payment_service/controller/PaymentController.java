package com.example.payment_service.controller;

import com.example.payment_service.entity.PaymentSettlement;
import com.example.payment_service.service.PaymentBusinessService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin(origins = "http://localhost:5173")
public class PaymentController {

    private final PaymentBusinessService service;

    public PaymentController(PaymentBusinessService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("forceFail", service.isForceFail(), "delayMs", service.getDelayMs());
    }

    @PostMapping("/toggle-fail")
    public Map<String, Object> toggleFail() {
        return Map.of("forceFail", service.toggleFail());
    }

    @PostMapping("/delay")
    public Map<String, Object> setDelay(@RequestParam long ms) {
        service.setDelayMs(ms);
        return Map.of("delayMs", service.getDelayMs());
    }

    @GetMapping("/history")
    public List<PaymentSettlement> history() {
        return service.getHistory();
    }

    @PostMapping("/rtgs")
    public ResponseEntity<Map<String, Object>> rtgs(@RequestParam String corpId, @RequestParam long amount) {
        Map<String, Object> res = service.processRtgs(corpId, amount);
        boolean settled = Boolean.TRUE.equals(res.get("settled"));
        return settled ? ResponseEntity.ok(res) : ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(res);
    }
}