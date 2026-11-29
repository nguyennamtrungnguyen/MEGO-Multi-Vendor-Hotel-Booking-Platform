package com.mego.backend.shared.internalapi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatBookingResponseDto {

    private boolean success;
    private Long bookingId;
    private String bookingCode;
    private String status;
    private String paymentStatus;
    private String message;
    private String hotelId;
    private String hotelName;
    private String roomId;
    private String roomName;
    private String checkIn;
    private String checkOut;
    private int nights;
    private int rooms;
    private BigDecimal pricePerNight;
    private BigDecimal totalAmount;
    private int remainingAvailableRooms;
}

