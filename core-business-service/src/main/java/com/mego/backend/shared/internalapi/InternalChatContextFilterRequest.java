package com.mego.backend.shared.internalapi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Bộ lọc khoảng thời gian (from/to theo định dạng YYYY-MM-DD) và giới hạn số bản ghi (tối đa 20)
 * cho các endpoint {@code /internal/api/partners/{partnerId}/chat-context} và {@code /internal/api/admin/chat-context}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalChatContextFilterRequest {
    private String from;
    private String to;
    @Builder.Default
    private Integer limit = 20;
}
