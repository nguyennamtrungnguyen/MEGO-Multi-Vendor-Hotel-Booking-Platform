package com.mego.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO nhận dữ liệu từ {@code POST /internal/api/partners/{partnerId}/chat-context} của {@code core-business-service}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CorePartnerChatContextResponse {

    private Long partnerId;
    private String businessName;
    private String approvalStatus;
    private String fromDate;
    private String toDate;
    @Builder.Default
    private BigDecimal totalRevenue = BigDecimal.ZERO;
    private int confirmedBookingCountInRange;

    @Builder.Default
    private List<PartnerHotelSummary> hotels = new ArrayList<>();

    @Builder.Default
    private List<PendingBookingItem> pendingConfirmBookings = new ArrayList<>();

    @Builder.Default
    private List<ConfirmedBookingItem> recentConfirmedBookings = new ArrayList<>();

    @Builder.Default
    private List<DailyRoomInventoryItem> roomInventories = new ArrayList<>();

    @Builder.Default
    private List<CustomerReportItem> customerReports = new ArrayList<>();

    private String verifiedContext;

    @Builder.Default
    private Boolean fallback = false;

    /**
     * Kiểm tra xem phản hồi ngữ cảnh Partner có đang ở chế độ dự phòng (fallback) hay không.
     */
    public boolean isFallback() {
        return Boolean.TRUE.equals(fallback);
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PartnerHotelSummary {
        private Long hotelId;
        private String hotelName;
        private String slug;
        private int starRating;
        private String approvalStatus;
        private boolean active;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PendingBookingItem {
        private String bookingCode;
        private Long hotelId;
        private String hotelName;
        private String roomName;
        private String guestName;
        private String checkInDate;
        private String checkOutDate;
        private int rooms;
        private BigDecimal totalAmount;
        private String status;
        private String paymentStatus;
        private String submittedAt;
        private String respondBy;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConfirmedBookingItem {
        private String bookingCode;
        private Long hotelId;
        private String hotelName;
        private String roomName;
        private String guestName;
        private String checkInDate;
        private String checkOutDate;
        private int rooms;
        private BigDecimal totalAmount;
        private String status;
        private String confirmedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyRoomInventoryItem {
        private Long hotelId;
        private String hotelName;
        private Long roomTypeId;
        private String roomName;
        private String date;
        private int totalRooms;
        private int availableRooms;
        private int heldRooms;
        private BigDecimal effectivePrice;
        private boolean closed;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomerReportItem {
        private Long reportId;
        private String bookingCode;
        private Long hotelId;
        private String hotelName;
        private String customerName;
        private String status;
        private String description;
        private String createdAt;
    }
}
