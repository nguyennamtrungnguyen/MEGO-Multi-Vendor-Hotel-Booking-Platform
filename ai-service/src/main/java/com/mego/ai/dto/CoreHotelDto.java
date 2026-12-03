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

    /**
     * Trả về hạng sao của khách sạn (mặc định là 0 nếu trường starRating bị null).
     */
    public int getStarRating() {
        return starRating != null ? starRating : 0;
    }

    /**
     * Trả về tổng số lượt đánh giá của khách sạn (mặc định là 0 nếu null).
     */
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

        /**
         * Trả về sức chứa người lớn tối đa của hạng phòng (mặc định 0 nếu null).
         */
        public int getMaxAdults() {
            return maxAdults != null ? maxAdults : 0;
        }

        /**
         * Trả về sức chứa trẻ em tối đa của hạng phòng (mặc định 0 nếu null).
         */
        public int getMaxChildren() {
            return maxChildren != null ? maxChildren : 0;
        }

        /**
         * Trả về tổng số lượng phòng vật lý của hạng phòng (mặc định 0 nếu null).
         */
        public int getTotalRooms() {
            return totalRooms != null ? totalRooms : 0;
        }

        /**
         * Trả về số lượng phòng trống thực tế còn có thể đặt được (mặc định 0 nếu null).
         */
        public int getAvailableRooms() {
            return availableRooms != null ? availableRooms : 0;
        }

        /**
         * Trả về số lượng phòng hiện đang được giữ chỗ tạm thời chờ thanh toán (mặc định 0 nếu null).
         */
        public int getHeldRooms() {
            return heldRooms != null ? heldRooms : 0;
        }

        /**
         * Tách mã định danh phòng phía Frontend từ chuỗi mô tả hoặc sinh mã mặc định `room-{id}`.
         */
        public String frontendRoomId() {
            if (description != null && description.contains("|")) {
                return description.split("\\|", 2)[0].trim();
            }
            return "room-" + id;
        }

        /**
         * Lấy đường dẫn ảnh đại diện của hạng phòng (ưu tiên ảnh chính trong DB, sau đó đến mô tả hoặc ảnh dự phòng).
         */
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

