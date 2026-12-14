package com.example.onboarding_service.repository;

import com.example.onboarding_service.entity.CorporateBorrower;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CorporateBorrowerRepository extends JpaRepository<CorporateBorrower, Long> {
    boolean existsByCorpId(String corpId);
}
