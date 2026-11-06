package com.mego.ai.chat;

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

    @Builder.Default
    private String role = "GUEST";

    @Builder.Default
    private String language = "vi";
}

