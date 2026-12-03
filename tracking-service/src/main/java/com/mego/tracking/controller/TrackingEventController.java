package com.mego.tracking.controller;


import com.mego.tracking.service.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.document.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * REST Controller tiếp nhận sự kiện hành vi từ Frontend và truy vấn lịch sử xem khách sạn gần đây của người dùng.
 */
@RestController
@RequestMapping("/api/tracking")
@RequiredArgsConstructor
public class TrackingEventController {

    private final UserActivityService userActivityService;

    /**
     * Tiếp nhận sự kiện đơn hoặc batch từ Frontend qua API Gateway.
     * Hỗ trợ cả người dùng đã đăng nhập (header {@code X-User-Id}) và khách vãng lai ({@code anonymousId}/{@code sessionId}).
     */
    @PostMapping("/events")
    public ResponseEntity<TrackingEventResponse> ingestEvents(
            @RequestHeader(value = "X-User-Id", required = false) Long gatewayUserId,
            @RequestHeader(value = "X-Anonymous-Id", required = false) String headerAnonId,
            @RequestHeader(value = "X-Session-Id", required = false) String headerSessionId,
            @Valid @RequestBody TrackingEventIngestRequest request) {
        TrackingEventResponse response = userActivityService.ingestEvents(
                request, gatewayUserId, headerAnonId, headerSessionId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Lấy danh sách khách sạn/phòng vừa xem gần đây của 1 người dùng.
     * Chỉ chính chủ ({@code X-User-Id == userId}) hoặc {@code ADMIN} mới được phép truy cập.
     */
    @GetMapping("/users/{userId}/recent-views")
    public ResponseEntity<List<RecentHotelViewDto>> getRecentViews(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "10") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long requesterUserId,
            @RequestHeader(value = "X-User-Role", required = false) String requesterRole) {

        if (requesterUserId == null && !isAdmin(requesterRole)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Yêu cầu đăng nhập để xem lịch sử hoạt động");
        }
        if (!isAdmin(requesterRole) && !userId.equals(requesterUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chỉ chính chủ hoặc ADMIN mới được xem lịch sử xem khách sạn của người dùng này");
        }

        return ResponseEntity.ok(userActivityService.getRecentViewsForUser(userId, limit));
    }

    /**
     * Kiểm tra chuỗi header X-User-Role có chứa quyền ADMIN (hoặc ROLE_ADMIN) hay không.
     */
    private boolean isAdmin(String roleHeader) {
        if (roleHeader == null || roleHeader.isBlank()) {
            return false;
        }
        for (String r : roleHeader.split(",")) {
            String trimmed = r.trim();
            if ("ADMIN".equalsIgnoreCase(trimmed) || "ROLE_ADMIN".equalsIgnoreCase(trimmed)) {
                return true;
            }
        }
        return false;
    }
}

