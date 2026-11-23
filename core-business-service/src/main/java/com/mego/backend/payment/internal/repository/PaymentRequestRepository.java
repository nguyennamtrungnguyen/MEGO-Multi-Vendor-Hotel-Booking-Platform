package com.mego.backend.payment.internal.repository;

import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.payment.internal.entity.PaymentRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PaymentRequest r WHERE r.id = :id")
    Optional<PaymentRequest> findByIdForUpdate(@Param("id") Long id);

    Optional<PaymentRequest> findFirstByBookingIdOrderByCreatedAtDesc(Long bookingId);

    Optional<PaymentRequest> findFirstByBookingIdAndStatus(Long bookingId, PaymentRequestStatus status);

    List<PaymentRequest> findByHotelIdInOrderByCreatedAtDesc(Collection<Long> hotelIds);

    List<PaymentRequest> findByHotelIdInAndStatusOrderByCreatedAtDesc(Collection<Long> hotelIds, PaymentRequestStatus status);

    List<PaymentRequest> findByBookingIdAndStatusIn(Long bookingId, Collection<PaymentRequestStatus> statuses);

    List<PaymentRequest> findByStatusAndCreatedAtBefore(PaymentRequestStatus status, LocalDateTime before);
}
