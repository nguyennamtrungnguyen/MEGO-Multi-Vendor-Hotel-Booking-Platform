package com.mego.ai.controller;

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
 * - `POST /api/chat`, `POST /api/chat/customer`, `POST /api/chat/partner`, `POST /api/chat/admin`:
 *   Nhận `role` từ header `X-User-Role` (tuyệt đối không lấy từ body), tách biệt hội thoại theo `(userId, role)`.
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

    /** Giữ tương thích cho các lời gọi trực tiếp trong test 4 tham số. */
    public ResponseEntity<ChatResponseDto> chat(
            Long headerUserId,
            String headerUserRole,
            String headerSessionId,
            ChatRequestDto request
    ) {
        return chat(headerUserId, headerUserRole, null, headerSessionId, request);
    }

    @PostMapping({"", "/customer", "/partner", "/admin"})
    public ResponseEntity<ChatResponseDto> chat(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            @RequestHeader(value = "X-Partner-Id", required = false) Long headerPartnerId,
            @RequestHeader(value = "X-Session-Id", required = false) String headerSessionId,
            @Valid @RequestBody ChatRequestDto request
    ) {
        return ResponseEntity.ok(
                aiChatService.processChat(request, headerUserId, headerUserRole, headerPartnerId, headerSessionId)
        );
    }

    @GetMapping({"/conversations", "/customer/conversations", "/partner/conversations", "/admin/conversations"})
    public ResponseEntity<List<ConversationEntity>> listConversations(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole
    ) {
        return ResponseEntity.ok(conversationService.listConversationsByUserAndRole(headerUserId, headerUserRole));
    }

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

    @PostMapping("/book")
    public ResponseEntity<ChatBookingResponseDto> bookFromChat(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @Valid @RequestBody ChatBookingRequestDto request
    ) {
        return ResponseEntity.ok(aiChatService.bookFromChat(request, headerUserId));
    }
}

