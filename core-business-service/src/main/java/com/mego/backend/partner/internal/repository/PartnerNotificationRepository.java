package com.mego.backend.partner.internal.repository;

import com.mego.backend.partner.internal.entity.PartnerNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PartnerNotificationRepository extends JpaRepository<PartnerNotification, Long> {
    List<PartnerNotification> findByPartnerProfileIdOrderByCreatedAtDesc(Long partnerProfileId);
    List<PartnerNotification> findByPartnerProfileIdAndHotelIdOrderByCreatedAtDesc(Long partnerProfileId, Long hotelId);
}

