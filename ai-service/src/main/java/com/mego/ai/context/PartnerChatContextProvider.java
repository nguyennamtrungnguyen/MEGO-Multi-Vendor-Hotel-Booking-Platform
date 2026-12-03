package com.mego.ai.context;

import com.mego.ai.client.CoreBusinessClient;
import com.mego.ai.dto.ChatRequestDto;
import com.mego.ai.dto.CoreChatContextFilterRequest;
import com.mego.ai.dto.CorePartnerChatContextResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Provider phục vụ {@link Role#PARTNER}:
 * - Gọi {@link CoreBusinessClient#fetchPartnerChatContext(Long, CoreChatContextFilterRequest)} để lấy dữ liệu thật
 *   của ĐÚNG các khách sạn thuộc {@code partnerId} (từ header {@code X-Partner-Id}).
 * - KHÔNG dùng {@code pgvector}, KHÔNG trả về {@code ChatRoomCardDto} hay {@code triggerBookingWizard}.
 * - Chỉ HỎI ĐÁP (READ-ONLY), từ chối thực hiện hành động ghi và từ chối câu hỏi ngoài phạm vi của Partner.
 * - Tuyệt đối không log {@code VERIFIED_CONTEXT} ra console để bảo mật dữ liệu kinh doanh.
 */
@Component
@RequiredArgsConstructor
public class PartnerChatContextProvider implements ChatContextProvider {

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");

    private static final String SYSTEM_PROMPT_VI =
            "Bạn là Trợ lý Quản lý Khách sạn dành cho Đối tác (Partner Operations Assistant) của nền tảng MEGO. " +
            "QUY TẮC BẮT BUỘC: " +
            "1. Chỉ trả lời về cơ sở lưu trú, đơn đặt phòng, tồn kho phòng, doanh thu và báo cáo của CHÍNH đối tác đang đăng nhập dựa trên khối VERIFIED_CONTEXT bên dưới. Tuyệt đối không tự bịa số liệu, mã đơn hoặc doanh thu. " +
            "2. Bạn CHỈ HỎI ĐÁP (chỉ đọc), KHÔNG có quyền thực hiện hành động ghi (như xác nhận thanh toán, từ chối đơn, hủy đơn, đóng/mở phòng, sửa giá). Nếu đối tác yêu cầu thực hiện hành động, hãy giải thích rõ bạn chỉ hỗ trợ tra cứu và hướng dẫn họ thao tác tại mục tương ứng trên Partner Dashboard (Quản lý đơn đặt phòng, Lịch & Tồn kho phòng, hoặc Doanh thu & Đối soát). " +
            "3. Từ chối lịch sự mọi câu hỏi ngoài phạm vi (như hỏi dữ liệu khách sạn của đối tác khác, doanh thu toàn sàn hoặc dữ liệu quản trị của Admin). " +
            "4. Viết bằng văn bản thuần túy, chuyên nghiệp, súc tích, KHÔNG dùng các ký tự đánh dấu Markdown như **, *, #, `.";

    private static final String SYSTEM_PROMPT_EN =
            "You are the Partner Operations Assistant for hotel partners on the MEGO platform. " +
            "MANDATORY RULES: " +
            "1. Answer ONLY about the logged-in partner's own properties, bookings, room inventory, revenue, and customer reports using the VERIFIED_CONTEXT below. Never invent numbers, booking codes, or revenue figures. " +
            "2. You are READ-ONLY and cannot perform write actions (such as confirming payments, rejecting bookings, or updating room rates/inventory). If the partner asks you to perform an action, politely explain that you are a read-only assistant and guide them to the corresponding section on the Partner Dashboard (Bookings Management, Room Inventory Calendar, or Finance & Payouts). " +
            "3. Politely refuse out-of-scope requests (such as data belonging to other partners or platform-wide Admin data). " +
            "4. Use clean plain text only without Markdown symbols (**, *, #, `).";

    private final CoreBusinessClient coreBusinessClient;
    private final ThreadLocal<CorePartnerChatContextResponse> currentPartnerContext = new ThreadLocal<>();

    /**
     * Xác định provider này phục vụ vai trò Đối tác khách sạn (PARTNER).
     */
    @Override
    public Role supports() {
        return Role.PARTNER;
    }

    /**
     * Truy xuất số liệu vận hành thực tế của riêng đối tác đang đăng nhập từ core-business-service để dựng VERIFIED_CONTEXT.
     */
    @Override
    public String buildVerifiedContext(ChatRequestDto req, UserContext user) {
        CorePartnerChatContextResponse resp = getOrFetchPartnerContext(req, user);
        if (resp.isFallback()) {
            return "=== [VERIFIED_CONTEXT - DỮ LIỆU ĐỐI TÁC ĐANG TẠM ĐỒNG BỘ] ===\n" +
                   "LƯU Ý: Dịch vụ dữ liệu vận hành đang phản hồi chậm. Tuyệt đối không tự bịa số liệu doanh thu hoặc mã đơn đặt phòng.";
        }
        if (resp.getVerifiedContext() != null && !resp.getVerifiedContext().isBlank()) {
            return resp.getVerifiedContext();
        }
        return formatVerifiedContextFromDto(resp);
    }

    /**
     * Trả về System Prompt mặc định bằng tiếng Việt dành cho Partner.
     */
    @Override
    public String systemPrompt() {
        return SYSTEM_PROMPT_VI;
    }

    /**
     * Trả về System Prompt dành cho Partner theo ngôn ngữ yêu cầu.
     */
    @Override
    public String systemPrompt(String language) {
        return "en".equalsIgnoreCase(language) ? SYSTEM_PROMPT_EN : SYSTEM_PROMPT_VI;
    }

    /**
     * Tạo câu trả lời dự phòng cho Partner (kiểm tra câu hỏi ngoài phạm vi, thao tác ghi hoặc tóm tắt doanh thu/đơn chờ duyệt).
     */
    @Override
    public String buildFallbackReply(ChatRequestDto req, UserContext user, String verifiedContext) {
        String userMessage = (req != null && req.getMessage() != null) ? req.getMessage().trim() : "";
        String normalized = normalizeText(userMessage);

        // 1. Kiểm tra câu hỏi ngoài phạm vi (hỏi khách sạn của đối tác khác hoặc dữ liệu của Admin)
        if (isOutOfScopePartnerQuery(normalized)) {
            return "Vì lý do bảo mật dữ liệu kinh doanh giữa các đối tác trên nền tảng MeGo, Trợ lý Đối tác chỉ có thể cung cấp số liệu của các cơ sở lưu trú thuộc quyền quản lý của quý đối tác. Tôi không thể truy cập dữ liệu của đối tác khác hoặc dữ liệu điều hành toàn sàn của Admin.";
        }

        CorePartnerChatContextResponse resp = getOrFetchPartnerContext(req, user);

        // 2. Kiểm tra yêu cầu thực hiện hành động ghi (xác nhận đơn, duyệt đơn, đóng phòng, sửa giá...)
        if (isWriteActionIntent(normalized)) {
            String pendingHint = (resp.getPendingConfirmBookings() != null && !resp.getPendingConfirmBookings().isEmpty())
                    ? String.format(" Hiện có %d đơn đang chờ xác nhận thanh toán (đơn sớm nhất: %s).",
                            resp.getPendingConfirmBookings().size(),
                            resp.getPendingConfirmBookings().getFirst().getBookingCode())
                    : "";
            return "Trợ lý AI Đối tác chỉ hỗ trợ tra cứu số liệu (chỉ đọc) và không thể trực tiếp thực hiện thao tác thay đổi dữ liệu." +
                   pendingHint +
                   " Quý đối tác vui lòng thực hiện trực tiếp trên Partner Dashboard tại mục Quản lý đơn đặt phòng (để xác nhận hoặc từ chối thanh toán) hoặc mục Lịch & Tồn kho phòng (để cập nhật giá và đóng/mở phòng).";
        }

        if (resp.isFallback()) {
            return "Hệ thống dữ liệu vận hành đối tác hiện đang đồng bộ tạm thời. Quý đối tác vui lòng kiểm tra trực tiếp tại bảng điều khiển Partner Dashboard hoặc thử lại sau ít giây.";
        }

        // 3. Tóm tắt dữ liệu thật từ VERIFIED_CONTEXT theo nội dung câu hỏi
        StringBuilder sb = new StringBuilder();
        String partnerTitle = (resp.getBusinessName() != null && !resp.getBusinessName().isBlank())
                ? resp.getBusinessName()
                : "Đối tác #" + (resp.getPartnerId() != null ? resp.getPartnerId() : "");

        sb.append(String.format("Tổng hợp dữ liệu vận hành thực tế của %s (từ %s đến %s):\n\n",
                partnerTitle,
                resp.getFromDate() != null ? resp.getFromDate() : "30 ngày qua",
                resp.getToDate() != null ? resp.getToDate() : "hôm nay"));

        sb.append(String.format("• Tổng doanh thu đã xác nhận: %s VNĐ (%d đơn đã xác nhận/hoàn tất).\n",
                formatVnd(resp.getTotalRevenue()),
                resp.getConfirmedBookingCountInRange()));

        var pending = resp.getPendingConfirmBookings() != null ? resp.getPendingConfirmBookings() : List.<CorePartnerChatContextResponse.PendingBookingItem>of();
        sb.append(String.format("• Đơn đang chờ xác nhận thanh toán: %d đơn", pending.size()));
        if (!pending.isEmpty()) {
            var first = pending.getFirst();
            sb.append(String.format(" (Ưu tiên xử lý sớm nhất: mã %s của khách %s, hạng phòng %s, tổng %s VNĐ, gửi lúc %s).\n",
                    first.getBookingCode(), first.getGuestName(), first.getRoomName(),
                    formatVnd(first.getTotalAmount()), first.getSubmittedAt()));
        } else {
            sb.append(".\n");
        }

        var confirmed = resp.getRecentConfirmedBookings() != null ? resp.getRecentConfirmedBookings() : List.<CorePartnerChatContextResponse.ConfirmedBookingItem>of();
        sb.append(String.format("• Đơn đã xác nhận gần đây: %d đơn", confirmed.size()));
        if (!confirmed.isEmpty()) {
            var latest = confirmed.getFirst();
            sb.append(String.format(" (Gần nhất: mã %s - %s, tổng %s VNĐ).\n",
                    latest.getBookingCode(), latest.getRoomName(), formatVnd(latest.getTotalAmount())));
        } else {
            sb.append(".\n");
        }

        var inventories = resp.getRoomInventories() != null ? resp.getRoomInventories() : List.<CorePartnerChatContextResponse.DailyRoomInventoryItem>of();
        if (!inventories.isEmpty()) {
            var inv = inventories.getFirst();
            sb.append(String.format("• Tồn kho phòng (%s - %s): Còn trống %d/%d phòng, đang giữ chỗ %d phòng, giá %s VNĐ/đêm.\n",
                    inv.getDate(), inv.getRoomName(), inv.getAvailableRooms(), inv.getTotalRooms(),
                    inv.getHeldRooms(), formatVnd(inv.getEffectivePrice())));
        }

        var reports = resp.getCustomerReports() != null ? resp.getCustomerReports() : List.<CorePartnerChatContextResponse.CustomerReportItem>of();
        sb.append(String.format("• Báo cáo khiếu nại từ khách hàng: %d báo cáo.", reports.size()));
        if (!reports.isEmpty()) {
            var r = reports.getFirst();
            sb.append(String.format(" (Mới nhất: đơn %s - trạng thái %s: %s).",
                    r.getBookingCode(), r.getStatus(), r.getDescription()));
        }

        return sb.toString();
    }

    /**
     * Xóa dữ liệu ngữ cảnh Partner tạm thời trên ThreadLocal sau khi hoàn tất request.
     */
    @Override
    public void clearThreadContext() {
        currentPartnerContext.remove();
    }

    /**
     * Lấy ngữ cảnh Partner từ bộ đệm ThreadLocal hoặc gọi mới sang core-business-service theo partnerId.
     */
    private CorePartnerChatContextResponse getOrFetchPartnerContext(ChatRequestDto req, UserContext user) {
        CorePartnerChatContextResponse cached = currentPartnerContext.get();
        if (cached != null) {
            return cached;
        }
        Long partnerId = (user != null && user.getPartnerId() != null)
                ? user.getPartnerId()
                : (user != null ? user.getUserId() : null);
        CoreChatContextFilterRequest filter = extractDateFilter(req != null ? req.getMessage() : null);
        CorePartnerChatContextResponse fresh = coreBusinessClient.fetchPartnerChatContext(partnerId, filter);
        currentPartnerContext.set(fresh);
        return fresh;
    }

    /**
     * Trích xuất khoảng ngày (YYYY-MM-DD) từ câu hỏi của Partner, mặc định lấy 30 ngày gần nhất nếu không nêu rõ.
     */
    private CoreChatContextFilterRequest extractDateFilter(String message) {
        LocalDate today = LocalDate.now();
        String from = today.minusDays(30).toString();
        String to = today.toString();

        if (message != null && !message.isBlank()) {
            Matcher matcher = ISO_DATE_PATTERN.matcher(message);
            String firstDate = null;
            String secondDate = null;
            if (matcher.find()) {
                firstDate = matcher.group(1);
            }
            if (matcher.find()) {
                secondDate = matcher.group(1);
            }
            if (firstDate != null && secondDate != null) {
                from = firstDate;
                to = secondDate;
            } else if (firstDate != null) {
                from = firstDate;
            }
        }
        return CoreChatContextFilterRequest.builder()
                .from(from)
                .to(to)
                .limit(20)
                .build();
    }

    /**
     * Định dạng DTO phản hồi của Partner thành khối văn bản VERIFIED_CONTEXT để nạp vào prompt cho Gemini.
     */
    private String formatVerifiedContextFromDto(CorePartnerChatContextResponse resp) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== [VERIFIED_CONTEXT - DỮ LIỆU VẬN HÀNH ĐỐI TÁC MEGO] ===\n");
        sb.append(String.format("Đối tác #%s: %s (Trạng thái: %s)\n",
                resp.getPartnerId(),
                resp.getBusinessName() != null ? resp.getBusinessName() : "Đối tác MeGo",
                resp.getApprovalStatus() != null ? resp.getApprovalStatus() : "APPROVED"));
        sb.append(String.format("Doanh thu từ %s đến %s: %s VNĐ (%d đơn đã xác nhận).\n",
                resp.getFromDate(), resp.getToDate(), formatVnd(resp.getTotalRevenue()), resp.getConfirmedBookingCountInRange()));
        if (resp.getPendingConfirmBookings() != null && !resp.getPendingConfirmBookings().isEmpty()) {
            sb.append("Danh sách đơn đang chờ xác nhận thanh toán:\n");
            for (var b : resp.getPendingConfirmBookings()) {
                sb.append(String.format("- Mã đơn %s: khách %s, phòng %s, tổng %s VNĐ, gửi lúc %s.\n",
                        b.getBookingCode(), b.getGuestName(), b.getRoomName(), formatVnd(b.getTotalAmount()), b.getSubmittedAt()));
            }
        }
        return sb.toString();
    }

    /**
     * Nhận diện câu hỏi vượt quá quyền hạn của Partner (như hỏi số liệu đối tác khác hoặc toàn sàn).
     */
    private boolean isOutOfScopePartnerQuery(String normalized) {
        return containsAny(normalized,
                "doi tac khac", "khach san khac", "cua doi tac", "doanh thu toan san",
                "du lieu admin", "tat ca doi tac", "other partner", "competitor");
    }

    /**
     * Nhận diện câu lệnh yêu cầu trợ lý thực hiện thao tác ghi (duyệt đơn, hủy đơn, đóng phòng, sửa giá).
     */
    private boolean isWriteActionIntent(String normalized) {
        if ( normalized.contains("cho xac nhan") && !containsAny(normalized, "giup toi", "hay xac nhan", "xac nhan ngay") ) {
            return false;
        }
        return containsAny(normalized,
                "xac nhan don", "hay xac nhan", "xac nhan thanh toan don", "xac nhan giup",
                "duyet don", "tu choi don", "huy don giup", "dong phong", "mo phong",
                "cap nhat gia", "doi gia", "confirm booking", "approve booking", "reject booking");
    }

    /**
     * Kiểm tra chuỗi văn bản có chứa ít nhất một từ khóa chỉ định hay không.
     */
    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    /**
     * Chuẩn hóa văn bản tiếng Việt sang không dấu, chữ thường để phục vụ phân tích ý định câu hỏi.
     */
    private String normalizeText(String input) {
        if (input == null) return "";
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    /**
     * Định dạng giá trị tiền tệ sang chuỗi VNĐ có phân tách hàng nghìn.
     */
    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0";
        return NumberFormat.getInstance(Locale.of("vi", "VN")).format(amount.longValue());
    }
}
