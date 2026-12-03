package com.mego.tracking.controller;


import com.mego.tracking.service.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.document.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * REST Controller cung cấp các API thống kê và phân tích hành vi người dùng dành riêng cho Quản trị viên (ADMIN).
 */
@RestController
@RequestMapping("/api/tracking/stats")
@RequiredArgsConstructor
public class TrackingAnalyticsController {

    private final TrackingAnalyticsService analyticsService;

    /**
     * Lấy danh sách top khách sạn phổ biến nhất dựa trên lượt xem khách sạn, lượt xem phòng và đơn xác nhận trong N ngày qua.
     */
    @GetMapping("/popular-hotels")
    public ResponseEntity<List<PopularHotelStatDto>> getPopularHotels(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "30") int days,
            @RequestHeader(value = "X-User-Role", required = false) String roleHeader) {
        requireAdmin(roleHeader);
        return ResponseEntity.ok(analyticsService.getPopularHotels(limit, days));
    }

    /**
     * Lấy báo cáo tổng quan hoạt động người dùng (tổng sự kiện, khách đăng nhập/vãng lai duy nhất, phân bổ theo loại sự kiện).
     */
    @GetMapping("/overview")
    public ResponseEntity<TrackingOverviewDto> getOverview(
            @RequestParam(defaultValue = "30") int days,
            @RequestHeader(value = "X-User-Role", required = false) String roleHeader) {
        requireAdmin(roleHeader);
        return ResponseEntity.ok(analyticsService.getOverview(days));
    }

    /**
     * Kiểm tra bắt buộc người gọi phải có quyền ADMIN trong header X-User-Role, nếu không sẽ ném lỗi 403 Forbidden.
     */
    private void requireAdmin(String roleHeader) {
        if (roleHeader == null || roleHeader.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ ADMIN mới có quyền truy cập thống kê tracking");
        }
        for (String part : roleHeader.split(",")) {
            String trimmed = part.trim();
            if ("ADMIN".equalsIgnoreCase(trimmed) || "ROLE_ADMIN".equalsIgnoreCase(trimmed)) {
                return;
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ ADMIN mới có quyền truy cập thống kê tracking");
    }
}

