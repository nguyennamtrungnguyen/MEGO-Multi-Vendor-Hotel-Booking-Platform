package com.mego.backend.admin.internal.dto;

import lombok.*;
import java.util.List;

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
    private String guestName;
    private String hotelName;
    private String hotelAddress;
    private String hotelImageUrl;
    private String roomType;
    private String roomNumber;
    private String checkIn;
    private String checkOut;
    private int numberOfNights;
    private int numberOfRooms;
    private int numberOfGuests;
    private int adults;
    private int children;
    private double pricePerNight;
    private double taxes;
    private double discount;
    private double totalAmount;
    private double paidAmount;
    private Double refundAmount;
    private String refundDate;
    private String paymentMethod; // VNPAY, MOMO, STRIPE, HOTEL_PAY
    private String paymentStatus; // UNPAID, PROCESSING, PAID, FAILED, REFUNDED, PARTIALLY_REFUNDED
    private String bookingStatus; // PENDING, CONFIRMED, COMPLETED, CANCELLED
    private String channel;
    private String memberTier;
    private String specialRequest;
    private String cancellationPolicy;
    private String cancellationReason;
    private String transactionCode;
    private String createdAt;
    private List<TimelineEvent> timeline;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TimelineEvent {
        private String id;
        private String timestamp;
        private String actor;
        private String action;
        private String message;
        private String type; // CREATE, PAYMENT, CONFIRM, CANCEL, REFUND, INFO
    }
}
