package com.mego.ai.rag;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoreHotelDto {

    private Long id;
    private String name;
    private String slug;
    private String destinationName;
    private String province;
    private String address;
    private int starRating;
    private BigDecimal avgRating;
    private int reviewCount;
    private String checkInTime;
    private String checkOutTime;
    private BigDecimal distanceToCenterKm;
    private String description;
    private Integer freeCancelHours;
    private BigDecimal cancelFeePercent;
    private Boolean refundable;
    private Boolean allowPayAtHotel;
    private String childPolicy;
    private String petPolicy;

    @Builder.Default
    private List<String> amenities = new ArrayList<>();

    @Builder.Default
    private List<CoreRoomDto> rooms = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoreRoomDto {
        private Long id;
        private Long hotelId;
        private String name;
        private String description;
        private BigDecimal areaM2;
        private int maxAdults;
        private int maxChildren;
        private String bedType;
        private BigDecimal basePrice;
        private int totalRooms;
        private int availableRooms;
        private int heldRooms;

        public String frontendRoomId() {
            if (description != null && description.contains("|")) {
                return description.split("\\|", 2)[0].trim();
            }
            return "room-" + id;
        }

        public String imageUrl() {
            if (description != null && description.contains("|")) {
                String url = description.split("\\|", 2)[1].trim();
                if (url.startsWith("http")) return url;
            }
            return "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=80";
        }
    }
}

