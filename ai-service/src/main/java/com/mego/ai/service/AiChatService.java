package com.mego.ai.service;



import com.mego.ai.consumer.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.client.*;
import com.mego.ai.config.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.*;

/**
 * Dịch vụ Trợ lý AI Nghiệp vụ Khách sạn MeGo (`ai-service`):
 * - Kết hợp tìm kiếm ngữ nghĩa `pgvector` + dữ liệu tồn kho/giá thực tế từ `core-business-service` (`VERIFIED_CONTEXT`).
 * - Lưu N tin nhắn gần nhất vào Redis làm ngữ cảnh nhanh và lưu lịch sử lâu dài vào PostgreSQL.
 * - Gọi `gemini-2.5-flash` với quy tắc chống ảo giác (Anti-Hallucination) và fallback an toàn khi Core chậm/lỗi.
 * - Xử lý đặt phòng `/api/chat/book` lấy `userId` từ header `X-User-Id` của Gateway rồi uỷ quyền sang Core.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiChatService {

    private final ConversationService conversationService;
    private final RedisConversationMemoryService memoryService;
    private final RagContextService ragContextService;
    private final CoreBusinessClient coreBusinessClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${ai.gemini.api-key:}")
    private String configuredGeminiKey;

    @Value("${ai.gemini.chat-model:gemini-2.5-flash}")
    private String geminiChatModel = "gemini-2.5-flash";

    public ChatResponseDto processChat(
            ChatRequestDto request,
            Long headerUserId,
            String headerUserRole,
            String headerSessionId
    ) {
        return processChat(request, headerUserId, headerUserRole, null, headerSessionId);
    }

    public ChatResponseDto processChat(
            ChatRequestDto request,
            Long headerUserId,
            String headerUserRole,
            Long headerPartnerId,
            String headerSessionId
    ) {
        String userMessage = request.getMessage() != null ? request.getMessage().trim() : "";
        // BẮT BUỘC lấy role từ header X-User-Role do API Gateway gắn (tuyệt đối không đọc từ request body)
        String effectiveRole = ConversationService.normalizeRole(headerUserRole);
        String language = "en".equalsIgnoreCase(request.getLanguage()) ? "en" : "vi";
        String sessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId()
                : headerSessionId;

        // 1. Khởi tạo hoặc lấy Conversation trong PostgreSQL (lọc chặt theo userId và role)
        ConversationEntity conversation = conversationService.resolveOrCreateConversation(
                request.getConversationId(),
                headerUserId,
                headerPartnerId,
                sessionId,
                effectiveRole,
                language,
                userMessage
        );

        // 2. Lấy N tin nhắn gần nhất từ Redis key chat:{role}:{userId}:{conversationId} (hoặc fallback từ PostgreSQL)
        List<ChatHistoryItemDto> recentHistory = memoryService.getRecentMessages(
                effectiveRole,
                headerUserId,
                conversation.getId()
        );
        if (recentHistory.isEmpty() && request.getHistory() != null && !request.getHistory().isEmpty()) {
            recentHistory = request.getHistory();
        }

        // 3. Truy xuất ngữ cảnh RAG chống ảo giác (pgvector + Core realtime-context có timeout & fallback)
        RagContextService.RagRetrievalResult ragResult =
                ragContextService.retrieveVerifiedRagContext(userMessage, effectiveRole, 8);

        // 4. Chọn lọc các Card phòng liên quan để hiển thị trên khung Chat
        String normalized = normalizeText(userMessage);
        boolean triggerWizard = isBookingIntent(normalized);
        List<ChatRoomCardDto> matchingCards = selectRelevantRoomCards(
                normalized,
                effectiveRole,
                ragResult.realtimeHotels()
        );

        // 5. Gọi Gemini 2.5 Flash (hoặc fallback sang bộ trả lời thông minh chống ảo giác)
        String replyText = null;
        String apiKey = resolveGeminiApiKey();
        if (apiKey != null && !apiKey.isBlank()) {
            try {
                replyText = callGeminiChatApi(
                        apiKey,
                        userMessage,
                        recentHistory,
                        language,
                        ragResult.verifiedContextBlock()
                );
            } catch (Exception ex) {
                log.warn("[AiChatService] Gọi Gemini {} thất bại ({}), chuyển sang bộ trả lời RAG xác thực.",
                        geminiChatModel, ex.getMessage());
            }
        }

        if (replyText == null || replyText.isBlank()) {
            replyText = buildVerifiedFallbackReply(
                    userMessage,
                    effectiveRole,
                    ragResult.realtimeHotels(),
                    ragResult.coreDegradedFallback(),
                    triggerWizard
            );
        }

        String cleanedReply = cleanAiText(replyText);

        // 6. Lưu tin nhắn user & assistant vào PostgreSQL + Redis (chat:{role}:{userId}:{conversationId})
        memoryService.appendMessage(effectiveRole, headerUserId, conversation.getId(), "user", userMessage);
        memoryService.appendMessage(effectiveRole, headerUserId, conversation.getId(), "assistant", cleanedReply);

        return ChatResponseDto.builder()
                .reply(cleanedReply)
                .conversationId(conversation.getId())
                .cards(matchingCards)
                .triggerBookingWizard(triggerWizard)
                .build();
    }

    /**
     * Đặt phòng từ khung Chat (`POST /api/chat/book`):
     * Lấy `userId` từ header `X-User-Id` do API Gateway gắn (KHÔNG lấy từ body),
     * rồi gọi `POST /internal/api/bookings/chat-book` trên `core-business-service`.
     */
    public ChatBookingResponseDto bookFromChat(ChatBookingRequestDto request, Long headerUserId) {
        return coreBusinessClient.createChatBooking(request, headerUserId);
    }

    private String callGeminiChatApi(
            String apiKey,
            String userMessage,
            List<ChatHistoryItemDto> history,
            String language,
            String verifiedContextBlock
    ) throws Exception {
        String model = (geminiChatModel != null && !geminiChatModel.isBlank())
                ? geminiChatModel
                : "gemini-2.5-flash";
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey;

        String systemInstruction = "en".equals(language)
                ? "You are the luxury 5-star Concierge of MEGO Hotel Booking Platform. " +
                  "Write in a refined, warm, concise, and natural tone (2 to 4 sentences). " +
                  "STRICT ANTI-HALLUCINATION RULE: Rely ONLY on the VERIFIED_CONTEXT below. Never invent prices or room availability counts. " +
                  "Do NOT use Markdown symbols like **, *, #, `, or excessive emojis. Use clean plain text only.\n\n" + verifiedContextBlock
                : "Bạn là Chuyên viên Tư vấn Lưu trú Cao cấp (Luxury Concierge) của nền tảng đặt phòng khách sạn MEGO. " +
                  "QUY TẮC CHỐNG ẢO GIÁC BẮT BUỘC: " +
                  "1. Tuyệt đối KHÔNG dùng các ký tự đánh dấu Markdown như dấu sao (** hoặc *), dấu thăng (#), dấu backtick (`). " +
                  "2. Viết bằng văn bản thuần túy, lịch thiệp, sang trọng, súc tích (2 đến 4 câu ngắn gọn). " +
                  "3. CHỈ sử dụng số liệu tồn kho và giá thực tế trong khối VERIFIED_CONTEXT bên dưới. Tuyệt đối không tự bịa giá hoặc số lượng phòng trống.\n\n" + verifiedContextBlock;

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
                "maxOutputTokens", 450
        ));

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(8000);
        RestTemplate geminiRest = new RestTemplate(factory);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(payload), headers);
        ResponseEntity<String> response = geminiRest.postForEntity(url, entity, String.class);

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (!textNode.isMissingNode()) {
                return textNode.asText();
            }
        }
        return null;
    }

    private String buildVerifiedFallbackReply(
            String userMessage,
            String role,
            List<CoreHotelDto> hotels,
            boolean coreDegradedFallback,
            boolean triggerWizard
    ) {
        if (coreDegradedFallback) {
            StringBuilder sb = new StringBuilder();
            sb.append("Hệ thống tồn kho thời gian thực hiện đang đồng bộ nhanh. Dựa trên cơ sở dữ liệu ngữ nghĩa của MeGo, chúng tôi xin gợi ý các khu nghỉ dưỡng phù hợp:\n\n");
            int count = 0;
            for (CoreHotelDto h : hotels) {
                if (count++ >= 3) break;
                sb.append(String.format("• %s (%d sao, %s)\n",
                        h.getName(),
                        h.getStarRating() > 0 ? h.getStarRating() : 5,
                        h.getDestinationName() != null ? h.getDestinationName() : "Việt Nam"));
            }
            sb.append("\nQuý khách vui lòng chọn thẻ khách sạn bên dưới để kiểm tra tình trạng phòng trống mới nhất.");
            return sb.toString();
        }

        if (triggerWizard) {
            return "MeGo xin gửi tới quý khách các hạng phòng đang còn chỗ trống thực tế phù hợp nhất hiện nay.\n\n" +
                   "Quý khách có thể chạm vào từng thẻ phòng bên dưới để xem không gian chi tiết, hoặc chọn Đặt trên Chat để hoàn tất giữ phòng nhanh trong 3 bước.";
        }

        if (hotels == null || hotels.isEmpty()) {
            return "Hiện tại MeGo chưa ghi nhận cơ sở lưu trú nào khớp với tiêu chí tìm kiếm này. Quý khách có thể tham khảo các khu nghỉ dưỡng tại Đà Nẵng, Phú Quốc, Nha Trang, Đà Lạt, Vũng Tàu hoặc TP. Hồ Chí Minh.";
        }

        String normalized = normalizeText(userMessage);
        List<CoreHotelDto> matched = hotels.stream()
                .filter(h -> matchesHotelOrDestination(normalized, h))
                .toList();
        List<CoreHotelDto> targetHotels = matched.isEmpty() ? hotels : matched;

        if (containsAny(normalized, "huy", "chinh sach", "check in", "check-in", "check out", "check-out", "nhan phong", "tra phong", "thu cung", "tre em")) {
            StringBuilder sb = new StringBuilder("MeGo xin thông tin chi tiết quy định lưu trú tại các khách sạn:\n\n");
            int count = 0;
            for (CoreHotelDto h : targetHotels) {
                if (count++ >= 3) break;
                sb.append(String.format("• %s (%s): Giờ nhận phòng từ %s, trả phòng trước %s. Hỗ trợ hủy miễn phí trước %d giờ.\n",
                        h.getName(),
                        h.getDestinationName() != null ? h.getDestinationName() : "Việt Nam",
                        h.getCheckInTime() != null ? h.getCheckInTime() : "14:00",
                        h.getCheckOutTime() != null ? h.getCheckOutTime() : "12:00",
                        h.getFreeCancelHours() != null ? h.getFreeCancelHours() : 24));
            }
            sb.append("\nQuý khách có thể nhấn vào thẻ phòng bên dưới để xem chi tiết từng hạng phòng.");
            return sb.toString();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Dựa trên yêu cầu của quý khách, MeGo xin gợi ý các khu nghỉ dưỡng và hạng phòng đang có sẵn dưới đây:\n\n");
        int count = 0;
        for (CoreHotelDto h : targetHotels) {
            if (count++ >= 3) break;
            List<CoreHotelDto.CoreRoomDto> rooms = h.getRooms() != null ? h.getRooms() : List.of();
            String priceText = rooms.isEmpty() ? "Liên hệ" : "từ " + formatVnd(rooms.getFirst().getBasePrice()) + " VNĐ/đêm";
            sb.append(String.format("• %s (%d sao, %s) — Giá %s.\n",
                    h.getName(), h.getStarRating(), h.getDestinationName(), priceText));
        }
        sb.append("\nQuý khách có thể chọn trực tiếp vào thẻ phòng bên dưới để xem chi tiết hoặc đặt giữ phòng ngay trên cuộc trò chuyện.");
        return sb.toString();
    }

    private List<ChatRoomCardDto> selectRelevantRoomCards(
            String normalized,
            String role,
            List<CoreHotelDto> hotels
    ) {
        if (hotels == null || hotels.isEmpty()) return List.of();

        List<CoreHotelDto> matchedHotels = hotels.stream()
                .filter(h -> matchesHotelOrDestination(normalized, h))
                .toList();
        List<CoreHotelDto> targetHotels = matchedHotels.isEmpty() ? hotels : matchedHotels;

        List<ChatRoomCardDto> cards = new ArrayList<>();
        for (CoreHotelDto h : targetHotels) {
            List<CoreHotelDto.CoreRoomDto> rooms = h.getRooms() != null ? h.getRooms() : List.of();
            if (!rooms.isEmpty()) {
                cards.add(toCardDto(h, rooms.getFirst()));
            }
            if (cards.size() >= 4) break;
        }
        return cards;
    }

    private ChatRoomCardDto toCardDto(CoreHotelDto h, CoreHotelDto.CoreRoomDto r) {
        return ChatRoomCardDto.builder()
                .roomDbId(r.getId())
                .hotelId(h.getSlug() != null ? h.getSlug() : String.valueOf(h.getId()))
                .hotelName(h.getName())
                .city(h.getDestinationName() != null ? h.getDestinationName() : "")
                .address(h.getAddress())
                .stars(h.getStarRating() > 0 ? h.getStarRating() : 5)
                .rating(h.getAvgRating() != null ? h.getAvgRating() : BigDecimal.valueOf(9.2))
                .roomId(r.frontendRoomId())
                .roomName(r.getName())
                .bedType(r.getBedType())
                .areaM2(r.getAreaM2())
                .maxAdults(r.getMaxAdults())
                .maxChildren(r.getMaxChildren())
                .pricePerNight(r.getBasePrice())
                .availableRooms(r.getAvailableRooms())
                .imageUrl(r.imageUrl())
                .freeCancellation(Boolean.TRUE.equals(h.getRefundable()))
                .payAtHotel(Boolean.TRUE.equals(h.getAllowPayAtHotel()))
                .build();
    }

    private boolean isBookingIntent(String normalized) {
        return containsAny(normalized,
                "dat phong", "muon dat", "book phong", "dat ngay", "giu phong", "dat tung buoc", "ho tro dat");
    }

    private boolean matchesHotelOrDestination(String normalizedQuery, CoreHotelDto h) {
        String dest = normalizeText(h.getDestinationName());
        String prov = normalizeText(h.getProvince());
        String name = normalizeText(h.getName());

        if (!dest.isBlank() && normalizedQuery.contains(dest)) return true;
        if (!prov.isBlank() && normalizedQuery.contains(prov)) return true;
        if (!name.isBlank() && normalizedQuery.contains(name)) return true;

        for (String keyword : List.of(
                "danang", "da nang", "phu quoc", "nha trang", "vinpearl",
                "da lat", "dalat", "edensee", "vung tau", "imperial",
                "sai gon", "saigon", "ho chi minh", "furama", "sunrise",
                "intercontinental", "marriott", "emerald")) {
            if (normalizedQuery.contains(keyword)
                    && (name.contains(keyword.replace(" ", "")) || name.contains(keyword) || dest.contains(keyword))) {
                return true;
            }
        }
        return false;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    private String normalizeText(String input) {
        if (input == null) return "";
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .trim();
    }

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

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0";
        return NumberFormat.getInstance(Locale.of("vi", "VN")).format(amount.longValue());
    }

    private String resolveGeminiApiKey() {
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

