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
public class CheckoutInputDto {
    private String hotelId;
    private String roomTypeId;
    private String checkIn;
    private String checkOut;
    private int rooms;
    private int adults;
    private int children;
    private String holdUntil;
    private String fullName;
    private String email;
    private String phone;
    private String guestName;
    private String specialRequest;
    private String promoCode;
    private Boolean useMeGoPoints;
    private String hotelName;
    private String hotelAddress;
    private String hotelImageUrl;
    private String roomName;
    private BigDecimal roomPricePerNight;
}

