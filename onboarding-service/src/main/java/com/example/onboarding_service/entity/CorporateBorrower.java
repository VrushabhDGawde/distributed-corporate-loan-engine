package com.example.onboarding_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "corporate_borrowers")
@Data
@NoArgsConstructor
public class CorporateBorrower {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String corpId;

    @Column(nullable = false)
    private String companyName;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private long sanctionedLimitCr;

    @Column(nullable = false)
    private LocalDateTime onboardedAt = LocalDateTime.now();

    public CorporateBorrower(String corpId, String companyName, String email, long sanctionedLimitCr) {
        this.corpId = corpId;
        this.companyName = companyName;
        this.email = email;
        this.sanctionedLimitCr = sanctionedLimitCr;
        this.onboardedAt = LocalDateTime.now();
    }
}
