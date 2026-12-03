package com.mego.backend.shared.internalapi;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Internal REST API trên {@code core-business-service} phục vụ giao tiếp nội bộ từ {@code ai-service}.
 *
 * <ul>
 *   <li>Được bảo vệ nghiêm ngặt bởi {@code JwtTokenValidator} thông qua header {@code X-Internal-Token}.</li>
 *   <li>API Gateway tuyệt đối không định tuyến {@code /internal/**} ra ngoài.</li>
 * </ul>
 */
@RestController
@RequestMapping("/internal/api")
@RequiredArgsConstructor
public class InternalCoreApiController {

    private final InternalCoreService internalCoreService;

    /**
     * Cung cấp danh sách toàn bộ khách sạn đang hoạt động và đã được duyệt để `ai-service` đồng bộ Vector DB.
     */
    @GetMapping("/hotels")
    public ResponseEntity<List<InternalHotelDetailDto>> listHotels() {
        return ResponseEntity.ok(internalCoreService.getInternalHotels());
    }

    /**
     * Cung cấp thông tin chi tiết của một khách sạn theo ID khi `ai-service` nhận sự kiện cập nhật `HOTEL_CHANGED`.
     */
    @GetMapping("/hotels/{id}")
    public ResponseEntity<InternalHotelDetailDto> getHotelById(@PathVariable Long id) {
        return internalCoreService.getInternalHotelById(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Không tìm thấy khách sạn id=" + id));
    }

    /**
     * Trả về khối dữ liệu tồn kho phòng trống và giá thực tế theo thời gian thực (`VERIFIED_CONTEXT`) cho luồng chat Customer.
     */
    @PostMapping("/hotels/realtime-context")
    public ResponseEntity<InternalRealtimeContextResponse> getRealtimeContext(
            @RequestBody(required = false) InternalRealtimeContextRequest request) {
        return ResponseEntity.ok(internalCoreService.buildRealtimeContext(request));
    }

    /**
     * Trả về dữ liệu vận hành thực tế (doanh thu, đơn chờ duyệt, tồn kho, khiếu nại) thuộc riêng đối tác `partnerId`.
     */
    @PostMapping("/partners/{partnerId}/chat-context")
    public ResponseEntity<InternalPartnerChatContextResponse> getPartnerChatContext(
            @PathVariable Long partnerId,
            @RequestBody(required = false) InternalChatContextFilterRequest request) {
        return ResponseEntity.ok(internalCoreService.buildPartnerChatContext(partnerId, request));
    }

    /**
     * Trả về dữ liệu điều hành toàn sàn (hồ sơ chờ duyệt, khiếu nại quá hạn 10 phút, thống kê hệ thống) cho luồng chat Admin.
     */
    @PostMapping("/admin/chat-context")
    public ResponseEntity<InternalAdminChatContextResponse> getAdminChatContext(
            @RequestBody(required = false) InternalChatContextFilterRequest request) {
        return ResponseEntity.ok(internalCoreService.buildAdminChatContext(request));
    }

    /**
     * Xử lý yêu cầu đặt phòng trực tiếp từ AI Chatbox kèm khóa tồn kho theo ngày và tạo đơn đặt phòng thật trong MariaDB.
     */
    @PostMapping("/bookings/chat-book")
    public ResponseEntity<ChatBookingResponseDto> createBookingFromAiService(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @Valid @RequestBody ChatBookingRequestDto request) {
        if (headerUserId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Bắt buộc phải có header X-User-Id được chuyển tiếp từ API Gateway");
        }
        return ResponseEntity.ok(internalCoreService.createBookingFromChat(request, headerUserId));
    }
}

