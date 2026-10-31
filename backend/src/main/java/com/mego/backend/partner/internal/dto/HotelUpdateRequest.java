package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelUpdateRequest {
    private String name;
    private Long destinationId;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private int starRating;
    private String description;
    private String checkInTime;
    private String checkOutTime;
    private BigDecimal distanceToCenterKm;
}

