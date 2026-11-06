package com.mego.backend.booking.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "booking_events",
        indexes = {
                @Index(name = "idx_be_booking", columnList = "booking_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingEvent extends BaseEntity {

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(name = "actor", nullable = false, length = 150)
    private String actor;

    @Column(name = "message", nullable = false, length = 500)
    private String message;

    @Column(name = "event_time")
    private LocalDateTime eventTime;
}

