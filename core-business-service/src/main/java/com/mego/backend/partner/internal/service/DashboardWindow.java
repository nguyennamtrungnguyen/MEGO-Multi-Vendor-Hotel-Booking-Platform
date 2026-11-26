package com.mego.backend.partner.internal.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Kỳ đang xem và kỳ trước để so sánh. "Hôm nay" / "7 ngày" so với khoảng liền trước cùng độ dài;
 * "Tháng này" so với cùng số ngày đầu của tháng trước (không lệch giữa tháng như trước đây).
 */
record DashboardWindow(LocalDate from, LocalDate to, LocalDate prevFrom, LocalDate prevTo) {

    static DashboardWindow of(String period, LocalDate today) {
        String p = period == null ? "" : period.trim().toUpperCase(Locale.ROOT);
        return switch (p) {
            case "TODAY" -> rolling(today, 1);
            case "LAST_7_DAYS" -> rolling(today, 7);
            default -> month(today);
        };
    }

    /** Hành vi khách và đánh giá cần đủ mẫu: "Hôm nay" mở rộng thành 30 ngày gần nhất. */
    static DashboardWindow sampleOf(String period, LocalDate today) {
        return isToday(period) ? rolling(today, 30) : of(period, today);
    }

    static boolean isToday(String period) {
        return period != null && "TODAY".equalsIgnoreCase(period.trim());
    }

    static DashboardWindow rolling(LocalDate today, int days) {
        LocalDate from = today.minusDays(days - 1L);
        LocalDate prevTo = from.minusDays(1);
        return new DashboardWindow(from, today, prevTo.minusDays(days - 1L), prevTo);
    }

    static DashboardWindow month(LocalDate today) {
        LocalDate from = today.withDayOfMonth(1);
        long days = ChronoUnit.DAYS.between(from, today) + 1;
        LocalDate prevFrom = from.minusMonths(1);
        LocalDate prevMonthEnd = prevFrom.withDayOfMonth(prevFrom.lengthOfMonth());
        LocalDate prevTo = prevFrom.plusDays(days - 1);
        return new DashboardWindow(from, today, prevFrom, prevTo.isAfter(prevMonthEnd) ? prevMonthEnd : prevTo);
    }

    long days() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    long prevDays() {
        return ChronoUnit.DAYS.between(prevFrom, prevTo) + 1;
    }
}
