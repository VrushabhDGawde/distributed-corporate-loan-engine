package com.example.payment_service.repository;

import com.example.payment_service.entity.PaymentSettlement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentSettlementRepository extends JpaRepository<PaymentSettlement, Long> {
    List<PaymentSettlement> findAllByOrderByIdDesc();
}