package com.mego.ai.context;

import com.mego.ai.dto.ChatRequestDto;
import org.springframework.stereotype.Component;

/**
 * Provider phục vụ {@link Role#PARTNER} (Placeholder ở Bước 3/6, sẽ được triển khai chi tiết ở Bước 4/6).
 */
@Component
public class PartnerChatContextProvider implements ChatContextProvider {

    @Override
    public Role supports() {
        return Role.PARTNER;
    }

    @Override
    public String buildVerifiedContext(ChatRequestDto req, UserContext user) {
        throw new UnsupportedOperationException(
                "PartnerChatContextProvider chưa được triển khai ở bước 3/6 (sẽ hoàn thiện ở bước tiếp theo)."
        );
    }

    @Override
    public String systemPrompt() {
        throw new UnsupportedOperationException(
                "PartnerChatContextProvider.systemPrompt() chưa được triển khai ở bước 3/6."
        );
    }
}
