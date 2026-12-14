package com.example.disbursement_service.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "disbursement_orders")
@Data
@NoArgsConstructor
public class DisbursementOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String orderId;

    @Column(nullable = false)
    private String corpId;

    @Column(nullable = false)
    private long amountCr;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public DisbursementOrder(String orderId, String corpId, long amountCr, String status, String message) {
        this.orderId = orderId;
        this.corpId = corpId;
        this.amountCr = amountCr;
        this.status = status;
        this.message = message;
        this.createdAt = LocalDateTime.now();
    }
}