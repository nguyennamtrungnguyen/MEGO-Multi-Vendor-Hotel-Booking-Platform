package com.mego.ai.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRequestDto {

    @NotBlank(message = "Nội dung câu hỏi không được để trống.")
    private String message;

    private String conversationId;
    private String sessionId;

    @Builder.Default
    private List<ChatHistoryItemDto> history = new ArrayList<>();

    /**
     * Trường này bị bỏ qua ở backend (backend chỉ nhận role từ header {@code X-User-Role} của API Gateway).
     * Giữ lại field trên DTO để không lỗi Jackson khi Frontend cũ gửi payload có chứa {@code role}.
     */
    @Builder.Default
    private String role = "CUSTOMER";

    @Builder.Default
    private String language = "vi";
}

