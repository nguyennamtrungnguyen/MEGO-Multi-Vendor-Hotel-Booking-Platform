package com.mego.backend.booking.internal.repository;

import com.mego.backend.booking.internal.entity.BookingSurcharge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingSurchargeRepository extends JpaRepository<BookingSurcharge, Long> {
    List<BookingSurcharge> findByBookingId(Long bookingId);

    /** Phụ phí của nhiều đơn một lần (báo cáo doanh thu). */
    List<BookingSurcharge> findByBookingIdIn(java.util.Collection<Long> bookingIds);
}

