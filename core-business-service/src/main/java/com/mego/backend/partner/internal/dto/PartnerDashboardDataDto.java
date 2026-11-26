package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Dữ liệu trang Tổng quan đối tác.
 * Khớp 1-1 với {@code PartnerDashboardData} ở frontend
 * ({@code frontend/src/modules/partner/types/partner.types.ts}).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerDashboardDataDto {
    /** ISO datetime lần đồng bộ gần nhất */
    private String syncedAt;
    /** ISO date "hôm nay" */
    private String today;
    private DashboardKpis kpis;
    /** 14 ngày gần nhất: doanh thu và công suất theo ngày */
    private List<DailyTrendPoint> trend;
    private RoomStatusSummary roomStatus;
    private List<UrgentTask> urgentTasks;
    private List<RecentBooking> recentBookings;
    /** Tổng số đơn của khách sạn (mọi trạng thái) */
    private int totalBookings;
    /** false khi người xem là nhân viên không có quyền xem báo cáo doanh thu: doanh thu bị che (bằng 0) */
    private boolean canViewRevenue;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DashboardKpis {
        private BigDecimal revenue;
        /** null khi kỳ trước chưa có doanh thu để so sánh */
        private Double revenueChangePct;
        private double occupancyPct;
        private double occupancyChangePct;
        private double occupancyTargetPct;
        private int bookings;
        private int newBookings24h;
        private int checkInsToday;
        private int checkOutsToday;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DailyTrendPoint {
        /** yyyy-MM-dd */
        private String date;
        private BigDecimal revenue;
        private double occupancyPct;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RoomStatusSummary {
        private int occupied;
        private int vacantReady;
        private int cleaning;
        private int maintenance;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UrgentTask {
        private String id;
        private String label;
        private int count;
        private String to;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RecentBooking {
        private Long id;
        private String code;
        private String guestName;
        private String guestNote;
        private String roomType;
        private String roomNumber;
        private String bedInfo;
        private String checkIn;
        private String checkOut;
        private int guests;
        private BigDecimal totalAmount;
        private String paymentMethod;
        /** PAID | CARD_GUARANTEE | PAY_AT_HOTEL */
        private String paymentStatus;
        /** ARRIVING | IN_HOUSE | CONFIRMED | DEPARTING */
        private String stayStatus;
        /** HH:mm, chỉ có với khách sắp đến / sắp trả phòng */
        private String expectedTime;
    }
}
