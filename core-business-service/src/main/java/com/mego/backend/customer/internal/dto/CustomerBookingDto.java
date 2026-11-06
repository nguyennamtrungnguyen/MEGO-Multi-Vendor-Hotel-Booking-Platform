package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerBookingDto {
    private String id;
    private String bookingCode;
    private String status;
    private String createdAt;
    private String checkIn;
    private String checkOut;
    private int numberOfNights;
    private int numberOfRooms;
    private int numberOfGuests;
    private String hotelId;
    private String hotelName;
    private String hotelAddress;
    private String hotelImageUrl;
    private String roomName;
    private BigDecimal pricePerNight;
    private BigDecimal taxes;
    private BigDecimal discount;
    private BigDecimal total;
    private String paymentMethod;
    private String paymentStatus;
    private String cancellationPolicy;
    private String holdUntil;
    private boolean reviewed;
    private String contactName;
    private String contactEmail;
    private String contactPhone;
    private String guestName;
    private String specialRequest;
    private boolean payAtHotel;
}

