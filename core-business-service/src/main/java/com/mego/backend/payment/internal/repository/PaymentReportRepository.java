package com.mego.backend.payment.internal.repository;

import com.mego.backend.payment.internal.domain.PaymentReportStatus;
import com.mego.backend.payment.internal.entity.PaymentReport;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentReportRepository extends JpaRepository<PaymentReport, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PaymentReport r WHERE r.id = :id")
    Optional<PaymentReport> findByIdForUpdate(@Param("id") Long id);

    boolean existsByBookingIdAndStatusIn(Long bookingId, Collection<PaymentReportStatus> statuses);

    List<PaymentReport> findByBookingIdAndStatusIn(Long bookingId, Collection<PaymentReportStatus> statuses);

    List<PaymentReport> findByBookingIdOrderByCreatedAtDesc(Long bookingId);

    List<PaymentReport> findAllByOrderByCreatedAtDesc();

    List<PaymentReport> findByStatusOrderByCreatedAtDesc(PaymentReportStatus status);

    List<PaymentReport> findByHotelIdOrderByCreatedAtDesc(Long hotelId);

    List<PaymentReport> findByStatusAndHotelIdOrderByCreatedAtDesc(PaymentReportStatus status, Long hotelId);
}
