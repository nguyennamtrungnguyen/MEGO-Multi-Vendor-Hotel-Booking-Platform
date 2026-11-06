package com.mego.backend.booking.internal.repository;

import com.mego.backend.booking.internal.entity.BookingEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingEventRepository extends JpaRepository<BookingEvent, Long> {
    List<BookingEvent> findByBookingIdOrderByEventTimeAsc(Long bookingId);
}

