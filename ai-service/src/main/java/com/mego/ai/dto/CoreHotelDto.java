package com.mego.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoreHotelDto {

    private Long id;
    private String name;
    private String slug;
    private String destinationName;
    private String province;
    private String address;
    private Integer starRating;
    private BigDecimal avgRating;
    private Integer reviewCount;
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

    public int getStarRating() {
        return starRating != null ? starRating : 0;
    }

    public int getReviewCount() {
        return reviewCount != null ? reviewCount : 0;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CoreRoomDto {
        private Long id;
        private Long hotelId;
        private String name;
        private String description;
        private BigDecimal areaM2;
        private Integer maxAdults;
        private Integer maxChildren;
        private String bedType;
        private BigDecimal basePrice;
        private Integer totalRooms;
        private Integer availableRooms;
        private Integer heldRooms;
        private String primaryImageUrl;

        public int getMaxAdults() {
            return maxAdults != null ? maxAdults : 0;
        }

        public int getMaxChildren() {
            return maxChildren != null ? maxChildren : 0;
        }

        public int getTotalRooms() {
            return totalRooms != null ? totalRooms : 0;
        }

        public int getAvailableRooms() {
            return availableRooms != null ? availableRooms : 0;
        }

        public int getHeldRooms() {
            return heldRooms != null ? heldRooms : 0;
        }

        public String frontendRoomId() {
            if (description != null && description.contains("|")) {
                return description.split("\\|", 2)[0].trim();
            }
            return "room-" + id;
        }

        public String imageUrl() {
            if (primaryImageUrl != null && !primaryImageUrl.isBlank()) {
                return primaryImageUrl.trim();
            }
            if (description != null && description.contains("|")) {
                String url = description.split("\\|", 2)[1].trim();
                if (url.startsWith("http") || url.startsWith("/")) return url;
            }
            return "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=80";
        }
    }
}

