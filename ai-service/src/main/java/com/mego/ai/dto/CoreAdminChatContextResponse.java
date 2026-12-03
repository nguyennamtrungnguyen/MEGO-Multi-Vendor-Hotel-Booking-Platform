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
 * DTO nhận dữ liệu từ {@code POST /internal/api/admin/chat-context} của {@code core-business-service}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoreAdminChatContextResponse {

    private String fromDate;
    private String toDate;
    private OverviewStats overview;

    @Builder.Default
    private List<PendingPartnerItem> pendingPartners = new ArrayList<>();

    @Builder.Default
    private List<DisputedPaymentReportItem> paymentDisputeReports = new ArrayList<>();

    private String verifiedContext;

    @Builder.Default
    private Boolean fallback = false;

    /**
     * Kiểm tra xem phản hồi ngữ cảnh Admin có đang ở chế độ dự phòng (fallback) hay không.
     */
    public boolean isFallback() {
        return Boolean.TRUE.equals(fallback);
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OverviewStats {
        private long totalHotels;
        private long approvedHotels;
        private long pendingHotels;
        private long totalPartners;
        private long pendingPartnersCount;
        private long totalBookingsInRange;
        private long confirmedBookingsInRange;
        private long disputedBookingsCount;
        @Builder.Default
        private BigDecimal totalRevenueInRange = BigDecimal.ZERO;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PendingPartnerItem {
        private Long applicationId;
        private String applicationCode;
        private String propertyName;
        private String representativeName;
        private String hotelCategory;
        private int totalRooms;
        private String status;
        private String submittedAt;
        private String slaDueAt;
        private boolean overdue;
        private String documentSummary;
        @Builder.Default
        private List<String> documentStatuses = new ArrayList<>();
        private String reviewNote;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DisputedPaymentReportItem {
        private Long reportId;
        private Long bookingId;
        private String bookingCode;
        private Long hotelId;
        private String hotelName;
        private String customerName;
        private BigDecimal amount;
        private String bookingStatus;
        private String reportStatus;
        private String description;
        private String claimedAt;
        private String partnerRespondBy;
        private long overdueMinutes;
        private String createdAt;
    }
}
