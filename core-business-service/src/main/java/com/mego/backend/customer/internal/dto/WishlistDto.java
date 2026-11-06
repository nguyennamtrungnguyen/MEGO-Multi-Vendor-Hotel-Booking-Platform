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
public class WishlistDto {
    private String id;
    private String hotelId;
    private String name;
    private String location;
    private int stars;
    private BigDecimal rating;
    private BigDecimal priceFrom;
    private String imageUrl;
    private String addedAt;
}

