package com.mego.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.ai.client.CoreBusinessClient;
import com.mego.ai.context.ChatContextProvider;
import com.mego.ai.context.CustomerChatContextProvider;
import com.mego.ai.context.Role;
import com.mego.ai.context.UserContext;
import com.mego.ai.dto.ChatBookingRequestDto;
import com.mego.ai.dto.ChatBookingResponseDto;
import com.mego.ai.dto.ChatHistoryItemDto;
import com.mego.ai.dto.ChatRequestDto;
import com.mego.ai.dto.ChatResponseDto;
import com.mego.ai.dto.ChatRoomCardDto;
import com.mego.ai.entity.ConversationEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dịch vụ Trợ lý AI Nghiệp vụ Khách sạn MeGo (`ai-service`):
 * - Chọn {@link ChatContextProvider} tự động theo {@link Role} trong {@link UserContext} (Strategy Pattern, không dùng if/else theo role).
 * - Giữ phần xử lý dùng chung tại đây: quản lý hội thoại PostgreSQL, bộ nhớ Redis 2 tầng, gọi Gemini 2.5 Flash và cơ chế fallback.
 * - Xử lý đặt phòng `/api/chat/book` lấy `userId` từ header `X-User-Id` của Gateway rồi ủy quyền sang Core.
 */
@Service
@Slf4j
public class AiChatService {

    private final ConversationService conversationService;
    private final RedisConversationMemoryService memoryService;
    private final CoreBusinessClient coreBusinessClient;
    private final Map<Role, ChatContextProvider> providersByRole = new EnumMap<>(Role.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${ai.gemini.api-key:}")
    private String configuredGeminiKey;

    @Value("${ai.gemini.chat-model:gemini-flash-lite-latest}")
    private String geminiChatModel = "gemini-flash-lite-latest";

    /**
     * Khởi tạo AiChatService và tự động đăng ký các ChatContextProvider theo từng Role vào EnumMap.
     */
    public AiChatService(
            ConversationService conversationService,
            RedisConversationMemoryService memoryService,
            CoreBusinessClient coreBusinessClient,
            List<ChatContextProvider> contextProviders
    ) {
        this.conversationService = conversationService;
        this.memoryService = memoryService;
        this.coreBusinessClient = coreBusinessClient;
        if (contextProviders != null) {
            for (ChatContextProvider provider : contextProviders) {
                if (provider != null && provider.supports() != null) {
                    this.providersByRole.put(provider.supports(), provider);
                }
            }
        }
    }

    /**
     * Lấy bộ cung cấp ngữ cảnh (ChatContextProvider) tương ứng với Role đang gọi chat.
     */
    public ChatContextProvider getProvider(Role role) {
        Role targetRole = (role != null) ? role : Role.CUSTOMER;
        ChatContextProvider provider = providersByRole.get(targetRole);
        if (provider == null) {
            throw new UnsupportedOperationException("Chưa đăng ký ChatContextProvider cho role: " + targetRole);
        }
        return provider;
    }

    /**
     * Hàm nạp chồng xử lý chat khi không có headerPartnerId (chuyển đổi header sang UserContext).
     */
    public ChatResponseDto processChat(
            ChatRequestDto request,
            Long headerUserId,
            String headerUserRole,
            String headerSessionId
    ) {
        return processChat(
                request,
                UserContext.fromHeaders(headerUserId, headerUserRole, null, headerSessionId)
        );
    }

    /**
     * Hàm nạp chồng xử lý chat từ đầy đủ bộ header định danh người dùng của Gateway.
     */
    public ChatResponseDto processChat(
            ChatRequestDto request,
            Long headerUserId,
            String headerUserRole,
            Long headerPartnerId,
            String headerSessionId
    ) {
        return processChat(
                request,
                UserContext.fromHeaders(headerUserId, headerUserRole, headerPartnerId, headerSessionId)
        );
    }

    /**
     * Điều phối luồng chat chính: lấy VERIFIED_CONTEXT theo Role, đọc lịch sử Redis, gọi Gemini LLM và lưu hội thoại.
     */
    public ChatResponseDto processChat(ChatRequestDto request, UserContext userContext) {
        UserContext effectiveUser = (userContext != null)
                ? userContext
                : UserContext.fromHeaders(null, Role.CUSTOMER.name(), null, null);
        Role role = (effectiveUser.getRole() != null) ? effectiveUser.getRole() : Role.CUSTOMER;
        String roleName = role.name();
        String userMessage = (request.getMessage() != null) ? request.getMessage().trim() : "";
        String language = "en".equalsIgnoreCase(request.getLanguage()) ? "en" : "vi";
        String sessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId()
                : effectiveUser.getSessionId();

        // 1. Chọn ChatContextProvider tương ứng với Role (không dùng if/else theo role)
        ChatContextProvider provider = getProvider(role);

        try {
            // 2. Xây dựng VERIFIED_CONTEXT và System Prompt từ Provider của Role tương ứng
            String verifiedContextBlock = provider.buildVerifiedContext(request, effectiveUser);
            String baseSystemPrompt = provider.systemPrompt(language);

            // 3. Khởi tạo hoặc lấy Conversation trong PostgreSQL (lọc chặt theo userId và role)
            ConversationEntity conversation = conversationService.resolveOrCreateConversation(
                    request.getConversationId(),
                    effectiveUser.getUserId(),
                    effectiveUser.getPartnerId(),
                    sessionId,
                    roleName,
                    language,
                    userMessage
            );

            // 4. Lấy N tin nhắn gần nhất từ Redis key chat:{role}:{userId}:{conversationId}
            List<ChatHistoryItemDto> recentHistory = memoryService.getRecentMessages(
                    roleName,
                    effectiveUser.getUserId(),
                    conversation.getId()
            );
            if (recentHistory.isEmpty() && request.getHistory() != null && !request.getHistory().isEmpty()) {
                recentHistory = request.getHistory();
            }

            // 5. Trích xuất danh sách Card và cờ Booking Wizard từ Provider
            boolean triggerWizard = provider.shouldTriggerBookingWizard(request, effectiveUser);
            List<ChatRoomCardDto> matchingCards = provider.buildCards(request, effectiveUser);

            // 6. Gọi Gemini 2.5 Flash (hoặc fallback an toàn từ Provider)
            String replyText = null;
            String apiKey = resolveGeminiApiKey();
            if (apiKey != null && !apiKey.isBlank()) {
                try {
                    replyText = callGeminiChatApi(
                            apiKey,
                            userMessage,
                            recentHistory,
                            baseSystemPrompt,
                            verifiedContextBlock
                    );
                } catch (Exception ex) {
                    log.warn("[AiChatService] Gọi Gemini {} thất bại cho role={} ({}), chuyển sang bộ trả lời RAG xác thực.",
                            geminiChatModel, roleName, ex.getMessage());
                }
            }

            if (replyText == null || replyText.isBlank()) {
                replyText = provider.buildFallbackReply(request, effectiveUser, verifiedContextBlock);
            }

            String cleanedReply = cleanAiText(replyText);

            // 7. Lưu tin nhắn user & assistant vào PostgreSQL + Redis (chat:{role}:{userId}:{conversationId})
            memoryService.appendMessage(roleName, effectiveUser.getUserId(), conversation.getId(), "user", userMessage);
            memoryService.appendMessage(roleName, effectiveUser.getUserId(), conversation.getId(), "assistant", cleanedReply);

            return ChatResponseDto.builder()
                    .reply(cleanedReply)
                    .conversationId(conversation.getId())
                    .cards(matchingCards)
                    .triggerBookingWizard(triggerWizard)
                    .build();
        } finally {
            provider.clearThreadContext();
        }
    }

    /**
     * Đặt phòng từ khung Chat (`POST /api/chat/book`):
     * Lấy `userId` từ header `X-User-Id` do API Gateway gắn (KHÔNG lấy từ body),
     * rồi gọi `POST /internal/api/bookings/chat-book` trên `core-business-service`.
     */
    public ChatBookingResponseDto bookFromChat(ChatBookingRequestDto request, Long headerUserId) {
        return coreBusinessClient.createChatBooking(request, headerUserId);
    }

    /**
     * Gửi HTTP POST tới Google Gemini API kèm system_instruction, VERIFIED_CONTEXT và lịch sử chat gần nhất (có thử model dự phòng).
     */
    private String callGeminiChatApi(
            String apiKey,
            String userMessage,
            List<ChatHistoryItemDto> history,
            String baseSystemPrompt,
            String verifiedContextBlock
    ) throws Exception {
        String primaryModel = (geminiChatModel != null && !geminiChatModel.isBlank())
                ? geminiChatModel.trim()
                : "gemini-flash-lite-latest";

        String systemInstruction = baseSystemPrompt + "\n\n" + (verifiedContextBlock != null ? verifiedContextBlock : "");

        List<Map<String, Object>> contents = new ArrayList<>();
        if (history != null) {
            int start = Math.max(0, history.size() - 8);
            for (int i = start; i < history.size(); i++) {
                ChatHistoryItemDto item = history.get(i);
                if (item.getContent() == null || item.getContent().isBlank()) continue;
                String geminiRole = "assistant".equalsIgnoreCase(item.getRole()) ? "model" : "user";
                contents.add(Map.of(
                        "role", geminiRole,
                        "parts", List.of(Map.of("text", item.getContent()))
                ));
            }
        }
        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userMessage))
        ));

        Map<String, Object> payload = new HashMap<>();
        payload.put("system_instruction", Map.of(
                "parts", List.of(Map.of("text", systemInstruction))
        ));
        payload.put("contents", contents);
        payload.put("generationConfig", Map.of(
                "temperature", 0.2,
                "maxOutputTokens", 650
        ));

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4000);
        factory.setReadTimeout(15000);
        RestTemplate geminiRest = new RestTemplate(factory);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(payload), headers);

        List<String> candidateModels = new ArrayList<>();
        candidateModels.add(primaryModel);
        if (!"gemini-flash-lite-latest".equalsIgnoreCase(primaryModel)) {
            candidateModels.add("gemini-flash-lite-latest");
        }
        if (!"gemini-3.5-flash-lite".equalsIgnoreCase(primaryModel)) {
            candidateModels.add("gemini-3.5-flash-lite");
        }

        Exception lastError = null;
        for (String model : candidateModels) {
            try {
                String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey;
                ResponseEntity<String> response = geminiRest.postForEntity(url, entity, String.class);
                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    JsonNode root = objectMapper.readTree(response.getBody());
                    JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
                    if (!textNode.isMissingNode() && !textNode.asText().isBlank()) {
                        return textNode.asText();
                    }
                }
            } catch (Exception ex) {
                lastError = ex;
                log.warn("[AiChatService] Thử model Gemini '{}' thất bại ({}), chuyển sang model dự phòng tiếp theo nếu có.",
                        model, ex.getMessage());
            }
        }
        if (lastError != null) {
            throw lastError;
        }
        return null;
    }

    /**
     * Làm sạch các ký tự định dạng Markdown dư thừa (**, __, #, `) để tin nhắn hiển thị gọn đẹp trên giao diện chat.
     */
    private String cleanAiText(String raw) {
        if (raw == null) return "";
        return raw
                .replaceAll("\\*\\*(.*?)\\*\\*", "$1")
                .replaceAll("__(.*?)__", "$1")
                .replaceAll("`([^`]*)`", "$1")
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*\\*\\s+", "• ")
                .replaceAll("\\*", "")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    /**
     * Đọc khóa GEMINI_API_KEY từ cấu hình Spring, biến môi trường hệ thống hoặc tệp .env cục bộ.
     */
    private String resolveGeminiApiKey() {
        if ("DISABLED_IN_UNIT_TEST".equalsIgnoreCase(configuredGeminiKey)) {
            return null;
        }
        if (configuredGeminiKey != null && !configuredGeminiKey.isBlank()) {
            return configuredGeminiKey.trim();
        }
        String envKey = System.getenv("GEMINI_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return envKey.trim();
        }
        for (String candidate : List.of(".env", "../.env", "backend/.env", "../backend/.env")) {
            try {
                Path path = Path.of(candidate);
                if (Files.exists(path)) {
                    for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                        String trimmed = line.trim();
                        if (trimmed.startsWith("GEMINI_API_KEY=")) {
                            return trimmed.substring("GEMINI_API_KEY=".length()).trim();
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
