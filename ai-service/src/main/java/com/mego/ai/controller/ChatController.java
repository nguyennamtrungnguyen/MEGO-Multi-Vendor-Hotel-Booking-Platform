package com.mego.ai.controller;


import com.mego.ai.service.*;
import com.mego.ai.dto.*;
import com.mego.ai.entity.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

/**
 * REST Controller cho `ai-service` (`/api/chat/**`):
 * - `POST /api/chat`: Hỏi đáp RAG chống ảo giác + gợi ý Card phòng.
 * - `GET /api/chat/health`: Kiểm tra trạng thái hoạt động của `ai-service`.
 * - `POST /api/chat/book`: Đặt phòng trực tiếp từ Chatbox, lấy `userId` từ header `X-User-Id` của Gateway (KHÔNG lấy từ body).
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final AiChatService aiChatService;

    @PostMapping
    public ResponseEntity<ChatResponseDto> chat(
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            @RequestHeader(value = "X-Session-Id", required = false) String headerSessionId,
            @Valid @RequestBody ChatRequestDto request
    ) {
        return ResponseEntity.ok(aiChatService.processChat(request, headerUserId, headerUserRole, headerSessionId));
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

