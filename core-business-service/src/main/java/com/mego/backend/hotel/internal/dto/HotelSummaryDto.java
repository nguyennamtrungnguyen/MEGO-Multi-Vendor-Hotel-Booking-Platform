package com.mego.backend.hotel.internal.dto;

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
    private String promotionCode;
    private String promotionType;
    private BigDecimal promotionValue;
    private boolean isPopular;
    private String badge;
    private HotelPolicyDto policies;
    private LocationDto location;
    private List<HotelRoomDto> rooms;

    /** Điểm tương đồng từ Vector Search (0.0 - 1.0, ví dụ 0.95 = 95% phù hợp ngữ nghĩa) */
    private Double matchScore;

    /** Tóm tắt lý do gợi ý / điểm phù hợp theo câu hỏi của người dùng */
    private String matchReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationDto {
        private BigDecimal lat;
        private BigDecimal lng;
    }
}
