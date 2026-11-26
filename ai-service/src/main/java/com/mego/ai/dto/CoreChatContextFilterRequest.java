package com.mego.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body tùy chọn gửi sang {@code POST /internal/api/partners/{partnerId}/chat-context}
 * và {@code POST /internal/api/admin/chat-context}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoreChatContextFilterRequest {
    private String from;
    private String to;
    @Builder.Default
    private Integer limit = 20;
}
