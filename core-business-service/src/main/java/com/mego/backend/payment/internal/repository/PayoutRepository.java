package com.mego.backend.payment.internal.repository;

import com.mego.backend.payment.internal.entity.Payout;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PayoutRepository extends JpaRepository<Payout, Long> {
    List<Payout> findByPartnerProfileIdOrderByRequestedAtDesc(Long partnerProfileId);

    List<Payout> findAllByOrderByRequestedAtDesc();

    List<Payout> findByStatusOrderByRequestedAtAsc(com.mego.backend.payment.internal.domain.PayoutStatus status);
}

