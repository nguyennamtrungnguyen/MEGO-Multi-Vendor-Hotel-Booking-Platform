package com.mego.ai.context;

import com.mego.ai.dto.ChatRequestDto;
import com.mego.ai.dto.ChatRoomCardDto;

import java.util.List;

/**
 * Strategy Interface cung cấp ngữ cảnh đã xác thực (Verified Context) và System Prompt theo từng {@link Role}.
 */
public interface ChatContextProvider {

    /**
     * Role mà provider này phụ trách ({@code CUSTOMER}, {@code PARTNER}, hoặc {@code ADMIN}).
     */
    Role supports();

    /**
     * Xây dựng khối ngữ cảnh đã xác thực ({@code VERIFIED_CONTEXT}) cho câu hỏi hiện tại.
     */
    String buildVerifiedContext(ChatRequestDto req, UserContext user);

    /**
     * System Prompt mặc định (Tiếng Việt) quy định vai trò và quy tắc chống ảo giác cho Role này.
     */
    String systemPrompt();

    /**
     * System Prompt theo ngôn ngữ yêu cầu ({@code vi} hoặc {@code en}).
     */
    default String systemPrompt(String language) {
        return systemPrompt();
    }

    /**
     * Xây dựng câu trả lời dự phòng (Safe Fallback) khi chưa cấu hình Gemini API Key hoặc Gemini lỗi/timeout.
     */
    default String buildFallbackReply(ChatRequestDto req, UserContext user, String verifiedContext) {
        return verifiedContext != null ? verifiedContext : "";
    }

    /**
     * Danh sách thẻ phòng đính kèm câu trả lời (chỉ dùng cho Customer, các role khác mặc định danh sách rỗng).
     */
    default List<ChatRoomCardDto> buildCards(ChatRequestDto req, UserContext user) {
        return List.of();
    }

    /**
     * Cờ kích hoạt Booking Wizard trên giao diện (chỉ dùng cho Customer, các role khác mặc định {@code false}).
     */
    default boolean shouldTriggerBookingWizard(ChatRequestDto req, UserContext user) {
        return false;
    }

    /**
     * Dọn dẹp trạng thái tạm trên ThreadLocal sau khi kết thúc request.
     */
    default void clearThreadContext() {
    }
}
