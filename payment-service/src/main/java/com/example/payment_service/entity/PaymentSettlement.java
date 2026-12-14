package com.example.payment_service.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "payment_settlements")
@Data
@NoArgsConstructor
public class PaymentSettlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String txnId;

    @Column(nullable = false)
    private String corpId;

    @Column(nullable = false)
    private long amountCr;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public PaymentSettlement(String txnId, String corpId, long amountCr, String status) {
        this.txnId = txnId;
        this.corpId = corpId;
        this.amountCr = amountCr;
        this.status = status;
        this.createdAt = LocalDateTime.now();
    }
}