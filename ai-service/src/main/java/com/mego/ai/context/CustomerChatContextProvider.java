package com.mego.ai.context;

import com.mego.ai.dto.ChatRequestDto;
import com.mego.ai.dto.ChatRoomCardDto;
import com.mego.ai.dto.CoreHotelDto;
import com.mego.ai.service.RagContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Provider phục vụ {@link Role#CUSTOMER}:
 * - Truy xuất ngữ cảnh từ PostgreSQL {@code pgvector} kết hợp tồn kho/giá thực tế từ {@code core-business-service} qua {@link RagContextService}.
 * - Cung cấp System Prompt Luxury Concierge chống ảo giác.
 * - Giữ nguyên 100% logic chọn thẻ phòng ({@link ChatRoomCardDto}), {@code triggerBookingWizard} và câu trả lời fallback của Customer.
 */
@Component
@RequiredArgsConstructor
public class CustomerChatContextProvider implements ChatContextProvider {

    private static final String SYSTEM_PROMPT_VI =
            "Bạn là Chuyên viên Tư vấn Lưu trú Cao cấp (Luxury Concierge) của nền tảng đặt phòng khách sạn MEGO. " +
            "QUY TẮC CHỐNG ẢO GIÁC BẮT BUỘC: " +
            "1. Tuyệt đối KHÔNG dùng các ký tự đánh dấu Markdown như dấu sao (** hoặc *), dấu thăng (#), dấu backtick (`). " +
            "2. Viết bằng văn bản thuần túy, lịch thiệp, sang trọng, súc tích (2 đến 4 câu ngắn gọn). " +
            "3. CHỈ sử dụng số liệu tồn kho và giá thực tế trong khối VERIFIED_CONTEXT bên dưới. Tuyệt đối không tự bịa giá hoặc số lượng phòng trống.";

    private static final String SYSTEM_PROMPT_EN =
            "You are the luxury 5-star Concierge of MEGO Hotel Booking Platform. " +
            "Write in a refined, warm, concise, and natural tone (2 to 4 sentences). " +
            "STRICT ANTI-HALLUCINATION RULE: Rely ONLY on the VERIFIED_CONTEXT below. Never invent prices or room availability counts. " +
            "Do NOT use Markdown symbols like **, *, #, `, or excessive emojis. Use clean plain text only.";

    private final RagContextService ragContextService;

    /** Lưu kết quả RAG của request hiện tại trên ThreadLocal để tái sử dụng cho cards và fallback mà không gọi Core 2 lần. */
    private final ThreadLocal<RagContextService.RagRetrievalResult> currentRagResult = new ThreadLocal<>();

    @Override
    public Role supports() {
        return Role.CUSTOMER;
    }

    @Override
    public String buildVerifiedContext(ChatRequestDto req, UserContext user) {
        String userMessage = (req != null && req.getMessage() != null) ? req.getMessage().trim() : "";
        String roleName = (user != null) ? user.roleName() : Role.CUSTOMER.name();
        RagContextService.RagRetrievalResult ragResult =
                ragContextService.retrieveVerifiedRagContext(userMessage, roleName, 8);
        currentRagResult.set(ragResult);
        return ragResult.verifiedContextBlock();
    }

    @Override
    public String systemPrompt() {
        return SYSTEM_PROMPT_VI;
    }

    @Override
    public String systemPrompt(String language) {
        return "en".equalsIgnoreCase(language) ? SYSTEM_PROMPT_EN : SYSTEM_PROMPT_VI;
    }

    @Override
    public List<ChatRoomCardDto> buildCards(ChatRequestDto req, UserContext user) {
        RagContextService.RagRetrievalResult ragResult = getOrRetrieveRagResult(req, user);
        String userMessage = (req != null && req.getMessage() != null) ? req.getMessage().trim() : "";
        String normalized = normalizeText(userMessage);
        return selectRelevantRoomCards(normalized, ragResult.realtimeHotels());
    }

    @Override
    public boolean shouldTriggerBookingWizard(ChatRequestDto req, UserContext user) {
        String userMessage = (req != null && req.getMessage() != null) ? req.getMessage().trim() : "";
        return isBookingIntent(normalizeText(userMessage));
    }

    @Override
    public String buildFallbackReply(ChatRequestDto req, UserContext user, String verifiedContext) {
        RagContextService.RagRetrievalResult ragResult = getOrRetrieveRagResult(req, user);
        String userMessage = (req != null && req.getMessage() != null) ? req.getMessage().trim() : "";
        boolean triggerWizard = shouldTriggerBookingWizard(req, user);
        return buildVerifiedFallbackReply(
                userMessage,
                ragResult.realtimeHotels(),
                ragResult.coreDegradedFallback(),
                triggerWizard
        );
    }

    @Override
    public void clearThreadContext() {
        currentRagResult.remove();
    }

    private RagContextService.RagRetrievalResult getOrRetrieveRagResult(ChatRequestDto req, UserContext user) {
        RagContextService.RagRetrievalResult cached = currentRagResult.get();
        if (cached != null) {
            return cached;
        }
        String userMessage = (req != null && req.getMessage() != null) ? req.getMessage().trim() : "";
        String roleName = (user != null) ? user.roleName() : Role.CUSTOMER.name();
        RagContextService.RagRetrievalResult fresh =
                ragContextService.retrieveVerifiedRagContext(userMessage, roleName, 8);
        currentRagResult.set(fresh);
        return fresh;
    }

    private String buildVerifiedFallbackReply(
            String userMessage,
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

    private List<ChatRoomCardDto> selectRelevantRoomCards(String normalized, List<CoreHotelDto> hotels) {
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
                "ha noi", "hanoi", "hoi an", "hoian",
                "sai gon", "saigon", "ho chi minh", "furama", "sunrise",
                "intercontinental", "marriott", "emerald", "bamboo", "ivory", "horizon")) {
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

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0";
        return NumberFormat.getInstance(Locale.of("vi", "VN")).format(amount.longValue());
    }
}
