package com.example.disbursement_service.repository;

import com.example.disbursement_service.entity.DisbursementOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DisbursementOrderRepository extends JpaRepository<DisbursementOrder, Long> {
    List<DisbursementOrder> findAllByOrderByIdDesc();
}