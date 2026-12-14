package com.example.limit_service.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "credit_limits")
@Data
@NoArgsConstructor
public class CreditLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String corpId;

    @Column(nullable = false)
    private String companyName;

    @Column(nullable = false)
    private long sanctionedLimitCr;

    @Column(nullable = false)
    private long availableLimitCr;

    @Column(nullable = false, columnDefinition = "bigint default 0")
    private long lastFenceToken = 0L;

    public CreditLimit(String corpId, String companyName, long sanctionedLimitCr) {
        this.corpId = corpId;
        this.companyName = companyName;
        this.sanctionedLimitCr = sanctionedLimitCr;
        this.availableLimitCr = sanctionedLimitCr;
    }
}