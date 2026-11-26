package com.mego.backend.shared.internalapi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO phản hồi cho {@code POST /internal/api/admin/chat-context}.
 * Cung cấp dữ liệu điều hành toàn sàn cho Admin (đối tác chờ duyệt kèm trạng thái giấy tờ,
 * khiếu nại quá hạn 10 phút xác nhận thanh toán, và thống kê tổng quan theo khoảng thời gian).
 * Đã loại bỏ hoàn toàn các thông tin nhạy cảm (mật khẩu, token, STK đầy đủ, URL ảnh giấy tờ gốc).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalAdminChatContextResponse {

    private String fromDate;
    private String toDate;
    private OverviewStats overview;

    @Builder.Default
    private List<PendingPartnerItem> pendingPartners = new ArrayList<>();

    @Builder.Default
    private List<DisputedPaymentReportItem> paymentDisputeReports = new ArrayList<>();

    private String verifiedContext;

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
