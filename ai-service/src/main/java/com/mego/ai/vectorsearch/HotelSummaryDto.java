package com.mego.ai.vectorsearch;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotelSummaryDto {

    private String id;
    private String name;
    private String slug;
    private String city;
    private String district;
    private String address;
    private String propertyType;
    private int stars;
    private BigDecimal rating;
    private int reviewCount;
    private String ratingText;
    private List<String> images;
    private String coverImage;
    private List<String> amenities;
    private String description;
    private String shortDescription;
    private String distanceToBeach;
    private String distanceToCenter;
    private BigDecimal originalPrice;
    private BigDecimal pricePerNight;
    private Integer discountPercent;
    private boolean isPopular;
    private String badge;
    private HotelPolicyDto policies;
    private LocationDto location;

    /** Điểm tương đồng ngữ nghĩa từ pgvector (%) */
    private Double matchScore;

    /** Lý do gợi ý ngữ nghĩa */
    private String matchReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HotelPolicyDto {
        private boolean freeCancellation;
        private boolean payAtHotel;
        private boolean breakfastIncluded;
        private String checkInTime;
        private String checkOutTime;
        private String childPolicy;
        private String petPolicy;
        private String otherRules;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationDto {
        private BigDecimal lat;
        private BigDecimal lng;
    }
}

