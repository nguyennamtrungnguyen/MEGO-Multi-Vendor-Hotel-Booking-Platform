package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Số liệu điều hành bổ sung cho Tổng quan khách sạn, theo 4 câu hỏi của chủ cơ sở:
 * hôm nay cần làm gì · hiệu suất · khách và đơn · chất lượng. Khối nào người xem không có quyền thì là null.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardInsightsDto {
    private String period;
    /** ISO date "hôm nay" */
    private String today;
    private Today todayBoard;
    /** Cần quyền xem báo cáo doanh thu */
    private Performance performance;
    /** Cần quyền xem đặt phòng */
    private Demand demand;
    /** Cần quyền xem đánh giá */
    private Quality quality;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Today {
        /** Khách đến hôm nay (gồm cả khách đã nhận phòng trong ngày) */
        private int arrivalsToday;
        /** Khách đến hôm nay chưa nhận phòng */
        private int arrivalsPending;
        private int departuresToday;
        /** Khách đang ở đã tới hạn trả phòng mà chưa trả */
        private int departuresPending;
        private int inHouse;
        private int arrivalsTomorrow;
        private int roomsToClean;
        private int roomsInMaintenance;
        /** Số phòng còn bán được đêm nay */
        private int sellableTonight;
        private int paymentDisputes;
        private int pendingCancellations;
        private int overdueArrivals;
        private int overdueReviews;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Performance {
        private String from;
        private String to;
        /** Doanh thu ghi nhận trong kỳ, cùng cách tính với trang Doanh thu */
        private BigDecimal revenue;
        private Double revenueChangePct;
        /** Giá phòng bình quân mỗi đêm đã bán */
        private BigDecimal adr;
        private Double adrChangePct;
        /** Doanh thu trên mỗi phòng sẵn có */
        private BigDecimal revpar;
        private Double revparChangePct;
        private int stays;
        /** Tổng tiền các đơn đã xác nhận, khách chưa đến */
        private BigDecimal onTheBooks;
        private int futureBookings;
        private int newBookings;
        private Double newBookingsChangePct;
        /** 14 ngày tới: số phòng đã có đơn xác nhận */
        private List<ForecastPoint> forecast;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ForecastPoint {
        private String date;
        private int roomsBooked;
        private int totalRooms;
        private double occupancyPct;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Demand {
        private String from;
        private String to;
        /** true khi kỳ "Hôm nay" được mở rộng ra 30 ngày để đủ mẫu */
        private boolean widened;
        /** Số đơn thật (đã xác nhận, hoặc đã trả tiền rồi hủy) tạo trong kỳ */
        private int bookings;
        private List<Bucket> statusMix;
        /** % đơn đã thanh toán rồi hủy trên số đơn thật; null nếu chưa có đơn */
        private Double cancellationRatePct;
        /** % khách không đến trên số khách đến hạn trong kỳ */
        private Double noShowRatePct;
        private List<Bucket> cancelReasons;
        private Double avgNights;
        private Double avgLeadDays;
        private List<Bucket> leadTime;
        private List<Bucket> stayLength;
        private Double avgGuests;
        private Double childrenSharePct;
        private List<RoomTypeStat> topRoomTypes;
        private Double voucherSharePct;
        /** Chỉ có khi người xem được xem tiền */
        private BigDecimal discountTotal;
        private List<Bucket> memberMix;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Bucket {
        private String key;
        private String label;
        private int count;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RoomTypeStat {
        private Long roomTypeId;
        private String name;
        private int bookings;
        private long roomNights;
        /** Chỉ có khi người xem được xem tiền */
        private BigDecimal revenue;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Quality {
        private String from;
        private String to;
        private boolean widened;
        /** Đánh giá hiển thị tạo trong kỳ: điểm, 5 tiêu chí, phân bố sao, tỷ lệ trả lời */
        private ReviewSummaryDto summary;
        private Double previousAverage;
        private int previousCount;
        /** Đánh giá trong kỳ trên số lượt trả phòng trong kỳ, tối đa 100% */
        private Double reviewRatePct;
        private int negativeUnreplied;
    }
}
