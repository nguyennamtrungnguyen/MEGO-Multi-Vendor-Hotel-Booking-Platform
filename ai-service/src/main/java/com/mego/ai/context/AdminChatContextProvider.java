package com.mego.ai.context;

import com.mego.ai.dto.ChatRequestDto;
import org.springframework.stereotype.Component;

/**
 * Provider phục vụ {@link Role#ADMIN} (Placeholder ở Bước 3/6, sẽ được triển khai chi tiết ở Bước 5/6).
 */
@Component
public class AdminChatContextProvider implements ChatContextProvider {

    @Override
    public Role supports() {
        return Role.ADMIN;
    }

    @Override
    public String buildVerifiedContext(ChatRequestDto req, UserContext user) {
        throw new UnsupportedOperationException(
                "AdminChatContextProvider chưa được triển khai ở bước 3/6 (sẽ hoàn thiện ở bước tiếp theo)."
        );
    }

    @Override
    public String systemPrompt() {
        throw new UnsupportedOperationException(
                "AdminChatContextProvider.systemPrompt() chưa được triển khai ở bước 3/6."
        );
    }
}
