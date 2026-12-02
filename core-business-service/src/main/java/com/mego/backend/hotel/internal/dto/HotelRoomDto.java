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
public class HotelRoomDto {
    private String id;
    private String name;
    private String bedType;
    private int maxGuests;
    private int maxAdults;
    private int maxChildren;
    private BigDecimal areaM2;
    private BigDecimal originalPrice;
    private BigDecimal pricePerNight;
    /** Tổng tiền phòng (1 phòng, chưa thuế, chưa giảm) cho đúng các đêm đã chọn: khớp với bước đặt phòng. */
    private BigDecimal stayTotal;
    private int stayNights;
    private Integer discountPercent;
    private String promotionCode;
    private String promotionType;
    private BigDecimal promotionValue;
    private String imageUrl;
    private List<String> amenities;
    private boolean freeCancellation;
    private boolean breakfastIncluded;
    private int availableRooms;
    private String subTitle;
    private String badge;
    private String view;
    private Double rating;
    private List<RoomImageItemDto> images;
    private List<RoomAmenityGroupDto> amenityGroups;
    private List<String> perks;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoomImageItemDto {
        private String url;
        private String label;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoomAmenityGroupDto {
        private String groupTitle;
        private String iconName;
        private List<String> items;
    }
}

