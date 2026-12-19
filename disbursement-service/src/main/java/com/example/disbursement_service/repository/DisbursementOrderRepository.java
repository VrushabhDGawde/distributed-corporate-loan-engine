package com.example.disbursement_service.repository;

import com.example.disbursement_service.entity.DisbursementOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DisbursementOrderRepository extends JpaRepository<DisbursementOrder, Long> {
    List<DisbursementOrder> findAllByOrderByIdDesc();

    Optional<DisbursementOrder> findByOrderId(String orderId);
}