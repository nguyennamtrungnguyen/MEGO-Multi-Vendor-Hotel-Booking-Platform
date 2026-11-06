package com.mego.backend.chat.internal.controller;

import com.mego.backend.chat.internal.dto.ChatBookingRequestDto;
import com.mego.backend.chat.internal.dto.ChatBookingResponseDto;
import com.mego.backend.chat.internal.dto.InternalHotelDetailDto;
import com.mego.backend.chat.internal.dto.InternalRealtimeContextRequest;
import com.mego.backend.chat.internal.dto.InternalRealtimeContextResponse;
import com.mego.backend.chat.internal.service.ChatService;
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
import org.springframework.web.bind.annotation.RestController;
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

    private final ChatService chatService;

    @GetMapping("/hotels")
    public ResponseEntity<List<InternalHotelDetailDto>> listHotels() {
        return ResponseEntity.ok(chatService.getInternalHotels());
    }

    @GetMapping("/hotels/{id}")
    public ResponseEntity<InternalHotelDetailDto> getHotelById(@PathVariable Long id) {
        return chatService.getInternalHotelById(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Không tìm thấy khách sạn id=" + id));
    }

    @PostMapping("/hotels/realtime-context")
    public ResponseEntity<InternalRealtimeContextResponse> getRealtimeContext(
            @RequestBody(required = false) InternalRealtimeContextRequest request) {
        return ResponseEntity.ok(chatService.buildRealtimeContext(request));
    }

    @PostMapping("/bookings/chat-book")
    public ResponseEntity<ChatBookingResponseDto> createBookingFromAiService(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @Valid @RequestBody ChatBookingRequestDto request) {
        if (headerUserId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Bắt buộc phải có header X-User-Id được chuyển tiếp từ API Gateway");
        }
        return ResponseEntity.ok(chatService.createBookingFromChat(request, headerUserId));
    }
}

