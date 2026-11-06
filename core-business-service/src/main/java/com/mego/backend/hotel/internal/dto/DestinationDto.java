package com.mego.backend.hotel.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DestinationDto {
    private Long id;
    private String name;
    private String cityKey;
    private String slug;
    private String province;
    private String country;
    private String imageUrl;
    private String description;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private int hotelCount;
    private String accommodationBadge;
    private String startingPrice;
    private String badgeLabel;
}

