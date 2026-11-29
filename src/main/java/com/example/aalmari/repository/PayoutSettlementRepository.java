package com.example.aalmari.repository;

import com.example.aalmari.model.PayoutSettlement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PayoutSettlementRepository extends JpaRepository<PayoutSettlement, Long> {
    List<PayoutSettlement> findAllBySellerIdAndPeriodOrderByIdAsc(Long sellerId, String period);
}
