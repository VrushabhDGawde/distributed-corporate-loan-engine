package com.example.disbursement_service.controller;
import com.example.disbursement_service.entity.DisbursementOrder;
import com.example.disbursement_service.service.DisbursementBusinessService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

@RestController
@RequestMapping("/api/disbursements")
@CrossOrigin(origins = "http://localhost:5173")
public class DisbursementController {

    private final DisbursementBusinessService service;

    public DisbursementController(DisbursementBusinessService service) {
        this.service = service;
    }

    @GetMapping
    public List<DisbursementOrder> listAll() {
        return service.getAllOrders();
    }

    @PostMapping
    public DisbursementOrder disburse(@RequestParam String corpId, @RequestParam long amount) {
        return service.disburse(corpId, amount);
    }

    @PostMapping("/burst")
    public Map<String, Object> burst(
            @RequestParam String corpId,
            @RequestParam(defaultValue = "100") long amount,
            @RequestParam(defaultValue = "10") int count) {

        CountDownLatch gate = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Thread t = new Thread(() -> {
                try {
                    gate.await();
                    service.disburse(corpId, amount);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads.add(t);
            t.start();
        }
        gate.countDown();
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return Map.of("status", "completed", "count", count);
    }
}