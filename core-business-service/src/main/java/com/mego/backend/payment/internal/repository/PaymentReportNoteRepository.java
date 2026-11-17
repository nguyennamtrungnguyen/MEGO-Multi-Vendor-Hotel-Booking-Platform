package com.mego.backend.payment.internal.repository;

import com.mego.backend.payment.internal.entity.PaymentReportNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentReportNoteRepository extends JpaRepository<PaymentReportNote, Long> {
    List<PaymentReportNote> findByReportIdOrderByCreatedAtAsc(Long reportId);
}
