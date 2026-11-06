package com.mego.backend.partner.internal.repository;

import com.mego.backend.partner.internal.entity.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {
    List<SupportTicket> findByPartnerProfileIdOrderByUpdatedAtDesc(Long partnerProfileId);
}

