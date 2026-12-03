package com.mego.backend.shared.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Nhãn thời gian dễ đọc cho thông báo ("Vừa xong", "5 phút trước"...), tính từ thời điểm tạo thật. */
public final class RelativeTime {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * Hàm khởi tạo private ngăn việc tạo đối tượng cho lớp tiện ích tĩnh (utility class).
     */
    private RelativeTime() {
    }

    /**
     * Tính và trả về chuỗi thời gian tương đối bằng tiếng Việt ("Vừa xong", "5 phút trước", "2 giờ trước"...) so với thời điểm hiện tại.
     */
    public static String label(LocalDateTime at, String fallback) {
        if (at == null) return fallback != null ? fallback : "Gần đây";
        Duration d = Duration.between(at, LocalDateTime.now());
        long minutes = d.toMinutes();
        if (minutes < 1) return "Vừa xong";
        if (minutes < 60) return minutes + " phút trước";
        long hours = d.toHours();
        if (hours < 24) return hours + " giờ trước";
        long days = d.toDays();
        if (days < 7) return days + " ngày trước";
        return at.format(DATE);
    }
}
