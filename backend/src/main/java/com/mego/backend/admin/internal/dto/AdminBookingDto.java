package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminBookingDto {
    private String id;
    private String bookingCode;
    private String customerName;
    private String customerPhone;
    private String customerEmail;
    private String hotelName;
    private String roomType;
    private String checkIn;
    private String checkOut;
    private double totalAmount;
    private String paymentMethod; // vnpay, stripe, hotel_pay
    private String paymentStatus; // paid, pending, refunded
    private String bookingStatus; // confirmed, completed, cancelled
    private String createdAt;
}

