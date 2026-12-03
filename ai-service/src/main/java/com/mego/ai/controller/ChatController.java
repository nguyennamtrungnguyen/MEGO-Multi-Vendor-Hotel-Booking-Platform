package com.mego.ai.controller;

import com.mego.ai.context.Role;
import com.mego.ai.context.UserContext;
import com.mego.ai.dto.ChatBookingRequestDto;
import com.mego.ai.dto.ChatBookingResponseDto;
import com.mego.ai.dto.ChatHistoryItemDto;
import com.mego.ai.dto.ChatRequestDto;
import com.mego.ai.dto.ChatResponseDto;
import com.mego.ai.entity.ConversationEntity;
import com.mego.ai.service.AiChatService;
import com.mego.ai.service.ConversationService;
import com.mego.ai.service.RedisConversationMemoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * REST Controller cho `ai-service` (`/api/chat/**`):
 * - `POST /api/chat/customer` (và alias `POST /api/chat`): Phục vụ Customer / khách vãng lai qua {@code CustomerChatContextProvider}.
 * - `POST /api/chat/partner`: Phục vụ Partner qua {@code PartnerChatContextProvider}, lấy {@code partnerId} từ header {@code X-Partner-Id} (không lấy từ body).
 * - `POST /api/chat/admin`: Phục vụ Admin qua {@code AdminChatContextProvider}.
 * - `GET /api/chat/conversations` & `GET /api/chat/conversations/{conversationId}/messages`:
 *   Truy vấn hội thoại và lịch sử tin nhắn lọc chặt theo `userId` (`X-User-Id`) và `role` (`X-User-Role`).
 * - `GET /api/chat/health`: Kiểm tra trạng thái hoạt động của `ai-service`.
 * - `POST /api/chat/book`: Đặt phòng trực tiếp từ Chatbox, lấy `userId` từ header `X-User-Id` của Gateway.
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final AiChatService aiChatService;
    private final ConversationService conversationService;
    private final RedisConversationMemoryService memoryService;

    /**
     * Endpoint `POST /api/chat` (giữ tương thích Frontend hiện tại) và `POST /api/chat/customer`:
     * Chỉ cho phép khách vãng lai hoặc `ROLE_CUSTOMER`; từ chối `PARTNER` / `ADMIN` gọi nhầm vào luồng Customer.
     */
    @PostMapping({"", "/customer"})
    public ResponseEntity<ChatResponseDto> chatCustomer(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            @RequestHeader(value = "X-Partner-Id", required = false) Long headerPartnerId,
            @RequestHeader(value = "X-Session-Id", required = false) String headerSessionId,
            @Valid @RequestBody ChatRequestDto request
    ) {
        if (headerUserRole != null && !headerUserRole.isBlank() && Role.fromHeader(headerUserRole) != Role.CUSTOMER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Endpoint /api/chat/customer chỉ dành cho khách hàng (ROLE_CUSTOMER)"
            );
        }
        UserContext userContext = UserContext.builder()
                .userId(headerUserId)
                .role(Role.CUSTOMER)
                .partnerId(null)
                .sessionId(headerSessionId)
                .build();
        return ResponseEntity.ok(aiChatService.processChat(request, userContext));
    }

    /**
     * Endpoint dành riêng cho Đối tác (`POST /api/chat/partner`):
     * Bắt buộc `X-User-Role = PARTNER`, lấy `partnerId` từ header `X-Partner-Id` (không lấy từ body).
     */
    @PostMapping("/partner")
    public ResponseEntity<ChatResponseDto> chatPartner(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            @RequestHeader(value = "X-Partner-Id", required = false) Long headerPartnerId,
            @RequestHeader(value = "X-Session-Id", required = false) String headerSessionId,
            @Valid @RequestBody ChatRequestDto request
    ) {
        if (headerUserRole == null || headerUserRole.isBlank() || Role.fromHeader(headerUserRole) != Role.PARTNER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Chỉ đối tác (ROLE_PARTNER) mới được phép truy cập /api/chat/partner"
            );
        }
        Long resolvedPartnerId = (headerPartnerId != null) ? headerPartnerId : headerUserId;
        if (resolvedPartnerId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thiếu định danh đối tác (header X-Partner-Id)"
            );
        }
        UserContext userContext = UserContext.builder()
                .userId(headerUserId)
                .role(Role.PARTNER)
                .partnerId(resolvedPartnerId)
                .sessionId(headerSessionId)
                .build();
        return ResponseEntity.ok(aiChatService.processChat(request, userContext));
    }

    /**
     * Endpoint dành riêng cho Quản trị viên (`POST /api/chat/admin`):
     * Bắt buộc `X-User-Role = ADMIN`.
     */
    @PostMapping("/admin")
    public ResponseEntity<ChatResponseDto> chatAdmin(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            @RequestHeader(value = "X-Session-Id", required = false) String headerSessionId,
            @Valid @RequestBody ChatRequestDto request
    ) {
        if (headerUserRole == null || headerUserRole.isBlank() || Role.fromHeader(headerUserRole) != Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Chỉ quản trị viên (ROLE_ADMIN) mới được phép truy cập /api/chat/admin"
            );
        }
        UserContext userContext = UserContext.builder()
                .userId(headerUserId)
                .role(Role.ADMIN)
                .partnerId(null)
                .sessionId(headerSessionId)
                .build();
        return ResponseEntity.ok(aiChatService.processChat(request, userContext));
    }

    /** Giữ tương thích cho các lời gọi trực tiếp trong test (không truyền headerPartnerId). */
    public ResponseEntity<ChatResponseDto> chat(
            Long headerUserId,
            String headerUserRole,
            String headerSessionId,
            ChatRequestDto request
    ) {
        return chat(headerUserId, headerUserRole, null, headerSessionId, request);
    }

    /**
     * Hàm nạp chồng phục vụ gọi chat tổng quát theo bộ header định danh người dùng.
     */
    public ResponseEntity<ChatResponseDto> chat(
            Long headerUserId,
            String headerUserRole,
            Long headerPartnerId,
            String headerSessionId,
            ChatRequestDto request
    ) {
        UserContext userContext = UserContext.fromHeaders(
                headerUserId,
                headerUserRole,
                headerPartnerId,
                headerSessionId
        );
        return ResponseEntity.ok(aiChatService.processChat(request, userContext));
    }

    /**
     * Lấy danh sách các cuộc hội thoại của người dùng hiện tại lọc theo userId và role.
     */
    @GetMapping({"/conversations", "/customer/conversations", "/partner/conversations", "/admin/conversations"})
    public ResponseEntity<List<ConversationEntity>> listConversations(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole
    ) {
        return ResponseEntity.ok(conversationService.listConversationsByUserAndRole(headerUserId, headerUserRole));
    }

    /**
     * Lấy lịch sử tin nhắn chi tiết của một cuộc hội thoại sau khi kiểm tra quyền sở hữu theo userId và role.
     */
    @GetMapping({
            "/conversations/{conversationId}/messages",
            "/customer/conversations/{conversationId}/messages",
            "/partner/conversations/{conversationId}/messages",
            "/admin/conversations/{conversationId}/messages"
    })
    public ResponseEntity<List<ChatHistoryItemDto>> getConversationMessages(
            @PathVariable String conversationId,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole
    ) {
        ConversationEntity conv = conversationService
                .findConversationByIdForUserAndRole(conversationId, headerUserId, headerUserRole)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy hội thoại hoặc bạn không có quyền truy cập hội thoại của role khác"
                ));
        return ResponseEntity.ok(memoryService.getRecentMessages(conv.getRole(), headerUserId, conv.getId()));
    }

    /**
     * Kiểm tra trạng thái hoạt động (health check) và cấu hình model hiện tại của ai-service.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "ai-service",
                "vectorStore", "PostgreSQL pgvector (768d)",
                "embeddingModel", "gemini-embedding-001",
                "chatModel", "gemini-2.5-flash",
                "timestamp", Instant.now().toString()
        ));
    }

    /**
     * Thực hiện đặt phòng nhanh trực tiếp từ khung chat dựa trên thông tin phòng khách đã chọn.
     */
    @PostMapping("/book")
    public ResponseEntity<ChatBookingResponseDto> bookFromChat(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @Valid @RequestBody ChatBookingRequestDto request
    ) {
        return ResponseEntity.ok(aiChatService.bookFromChat(request, headerUserId));
    }
}
