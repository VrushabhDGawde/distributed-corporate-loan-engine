package com.example.limit_service.repository;

import com.example.limit_service.entity.CreditLimit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CreditLimitRepository extends JpaRepository<CreditLimit, Long> {
    Optional<CreditLimit> findByCorpId(String corpId);
    @Modifying
    @Query("UPDATE CreditLimit c SET c.availableLimitCr = :avail WHERE c.corpId = :corpId AND c.availableLimitCr > :avail")
    void syncLowerLimit(@Param("corpId") String corpId, @Param("avail") long avail);

    @Modifying
    @Query("UPDATE CreditLimit c SET c.availableLimitCr = :avail, c.lastFenceToken = :token WHERE c.corpId = :corpId AND c.lastFenceToken < :token")
    int updateWithFence(@Param("corpId") String corpId, @Param("avail") long avail, @Param("token") long token);
}