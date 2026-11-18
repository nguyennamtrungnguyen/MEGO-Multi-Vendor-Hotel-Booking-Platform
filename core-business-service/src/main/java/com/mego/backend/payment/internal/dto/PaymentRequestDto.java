package com.mego.backend.payment.internal.dto;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRequestDto {
    private Long id;
    private Long bookingId;
    private String bookingCode;
    private Long hotelId;
    private String hotelName;
    private String guestName;
    private String guestPhone;
    private String roomName;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private Long amount;
    private String transferContent;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime respondBy;
    private LocalDateTime respondedAt;
    private String rejectReason;
    private Long respondedBy;
}
