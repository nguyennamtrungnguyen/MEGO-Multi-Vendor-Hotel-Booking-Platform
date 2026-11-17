package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingStatsDto {
    private Map<String, Integer> byStatus;
    private int total;
    private int arrivingToday;
    private int inHouse;
    private int totalRooms;
    private int departingToday;
    private int pendingCancellations;
    /** Đơn khách đã thanh toán, đang chờ khách sạn xác nhận. */
    private int awaitingPayments;
    private int overdueArrivals;
    private int resolvedLast7Days;
}

