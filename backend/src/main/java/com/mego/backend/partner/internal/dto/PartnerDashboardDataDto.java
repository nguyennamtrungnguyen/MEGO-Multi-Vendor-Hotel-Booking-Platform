package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerDashboardDataDto {
    private String syncedAt;
    private String today;
    private DashboardKpis kpis;
    private RoomStatusSummary roomStatus;
    private List<UrgentTask> urgentTasks;
    private List<RecentBooking> recentBookings;
    private RevenueSeries chart;
    private OccupancySeries occupancyChart;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DashboardKpis {
        private BigDecimal revenue;
        private Double revenueGrowth;
        private double occupancyRate;
        private Double occupancyGrowth;
        private int totalBookings;
        private int bookingsGrowth;
        private int checkInsToday;
        private int checkOutsToday;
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
        private String paymentStatus;
        private String stayStatus;
        private String expectedTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RevenueSeries {
        private List<String> labels;
        private List<BigDecimal> current;
        private List<BigDecimal> previous;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OccupancySeries {
        private List<String> dates;
        private List<Double> rates;
        private double target;
    }
}

