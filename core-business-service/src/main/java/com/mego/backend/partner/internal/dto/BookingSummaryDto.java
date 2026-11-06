package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingSummaryDto {
    private Long id;
    private String code;
    private Long hotelId;
    private Long roomTypeId;
    private String roomTypeName;
    private int roomCount;
    private String guestName;
    private String guestPhone;
    private String guestEmail;
    private String memberTier;
    private int adults;
    private int children;
    private String checkIn;
    private String checkOut;
    private int nights;
    private String channel;
    private String status;
    private String paymentMethod;
    private String paymentStatus;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private boolean hasPendingCancellation;
    private boolean overdueArrival;
    private String createdAt;
}

