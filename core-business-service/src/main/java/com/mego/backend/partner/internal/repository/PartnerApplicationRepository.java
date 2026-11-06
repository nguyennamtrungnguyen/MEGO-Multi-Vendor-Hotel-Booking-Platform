package com.mego.backend.partner.internal.repository;

import com.mego.backend.partner.internal.entity.PartnerApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PartnerApplicationRepository extends JpaRepository<PartnerApplication, Long> {
    Optional<PartnerApplication> findTopByEmailOrderByCreatedAtDesc(String email);
    Optional<PartnerApplication> findTopByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<PartnerApplication> findByCode(String code);
}

