package com.example.limit_service.controller;

import com.example.limit_service.entity.CreditLimit;
import com.example.limit_service.service.LimitBusinessService;
import com.example.limit_service.service.RedisCacheService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/limits")
@CrossOrigin(origins = "http://localhost:5173")
public class LimitController {

    private final LimitBusinessService service;
    private final RedisCacheService cacheService;

    public LimitController(LimitBusinessService service, RedisCacheService cacheService) {
        this.service = service;
        this.cacheService = cacheService;
    }

    @GetMapping
    public List<CreditLimit> listAll() {
        return service.getAll();
    }

    @PostMapping("/{corpId}/deduct")
    public ResponseEntity<Map<String, Object>> deductWithLock(@PathVariable String corpId, @RequestParam long amount) {
        return toDeductResponse(service.deductWithLock(corpId, amount));
    }

    @PostMapping("/{corpId}/race")
    public Map<String, Object> simulateRace(
            @PathVariable String corpId,
            @RequestParam(defaultValue = "100") long amount,
            @RequestParam(defaultValue = "10") int threads) {
        return service.simulateLockRace(corpId, amount, threads);
    }

    @PostMapping("/reset")
    public Map<String, String> reset() {
        return service.resetAll();
    }

    @PostMapping("/{corpId}/deduct-lua")
    public ResponseEntity<Map<String, Object>> deductLua(@PathVariable String corpId, @RequestParam long amount) {
        return toDeductResponse(service.deductWithLua(corpId, amount));
    }

    @PostMapping("/{corpId}/race-lua")
    public Map<String, Object> simulateRaceLua(
            @PathVariable String corpId,
            @RequestParam(defaultValue = "100") long amount,
            @RequestParam(defaultValue = "10") int threads) {
        return service.simulateLuaRace(corpId, amount, threads);
    }

    @PostMapping("/reset-lua")
    public Map<String, String> resetLua() {
        return service.resetDbAndRedis();
    }

    @GetMapping("/{corpId}/cached")
    public Map<String, Object> readCached(@PathVariable String corpId) {
        return cacheService.getCachedLimit(corpId, null);
    }

    @PostMapping("/{corpId}/stampede-test")
    public Map<String, Object> stampedeTest(
            @PathVariable String corpId,
            @RequestParam(defaultValue = "50") int threads) {
        return cacheService.runStampedeTest(corpId, threads);
    }

    @PostMapping("/{corpId}/penetration-test")
    public Map<String, Object> penetrationTest(
            @PathVariable String corpId,
            @RequestParam(defaultValue = "20") int requests) {
        return cacheService.runPenetrationTest(corpId, requests);
    }

    @PostMapping("/{corpId}/gc-pause-test")
    public Map<String, Object> gcPauseTest(
            @PathVariable String corpId,
            @RequestParam(defaultValue = "false") boolean useFence) {
        return service.runGcPauseTest(corpId, useFence);
    }

    private ResponseEntity<Map<String, Object>> toDeductResponse(Map<String, Object> res) {
        boolean approved = Boolean.TRUE.equals(res.get("approved"));
        return approved ? ResponseEntity.ok(res) : ResponseEntity.status(HttpStatus.CONFLICT).body(res);
    }

}
