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

@RestController
@RequestMapping("/api/tracking/stats")
@RequiredArgsConstructor
public class TrackingAnalyticsController {

    private final TrackingAnalyticsService analyticsService;

    @GetMapping("/popular-hotels")
    public ResponseEntity<List<PopularHotelStatDto>> getPopularHotels(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "30") int days,
            @RequestHeader(value = "X-User-Role", required = false) String roleHeader) {
        requireAdmin(roleHeader);
        return ResponseEntity.ok(analyticsService.getPopularHotels(limit, days));
    }

    @GetMapping("/overview")
    public ResponseEntity<TrackingOverviewDto> getOverview(
            @RequestParam(defaultValue = "30") int days,
            @RequestHeader(value = "X-User-Role", required = false) String roleHeader) {
        requireAdmin(roleHeader);
        return ResponseEntity.ok(analyticsService.getOverview(days));
    }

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

