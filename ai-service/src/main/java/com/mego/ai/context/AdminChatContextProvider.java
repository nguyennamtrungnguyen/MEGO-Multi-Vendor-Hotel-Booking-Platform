package com.mego.ai.context;

import com.mego.ai.client.CoreBusinessClient;
import com.mego.ai.dto.ChatRequestDto;
import com.mego.ai.dto.CoreAdminChatContextResponse;
import com.mego.ai.dto.CoreChatContextFilterRequest;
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
 * Provider phục vụ {@link Role#ADMIN}:
 * - Gọi {@link CoreBusinessClient#fetchAdminChatContext(CoreChatContextFilterRequest)} để lấy dữ liệu điều hành toàn sàn:
 *   danh sách Partner chờ duyệt kèm trạng thái giấy tờ, báo cáo khiếu nại quá hạn 10 phút xác nhận thanh toán, và thống kê tổng quan.
 * - KHÔNG dùng {@code pgvector}, KHÔNG trả về {@code ChatRoomCardDto} hay {@code triggerBookingWizard}.
 * - Chỉ HỎI ĐÁP (READ-ONLY), nếu Admin yêu cầu thực hiện hành động (duyệt đối tác, xử lý khiếu nại, hoàn tiền...)
 *   thì hướng dẫn thao tác trên Admin Dashboard.
 * - Tuyệt đối không log {@code VERIFIED_CONTEXT} ra console.
 */
@Component
@RequiredArgsConstructor
public class AdminChatContextProvider implements ChatContextProvider {

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");

    private static final String SYSTEM_PROMPT_VI =
            "Bạn là Trợ lý Vận hành & Quản trị Hệ thống (Platform Operations Assistant) dành cho Admin của nền tảng MEGO. " +
            "QUY TẮC BẮT BUỘC: " +
            "1. Hỗ trợ Admin tra cứu danh sách đối tác chờ duyệt (kèm trạng thái giấy tờ pháp lý), các báo cáo khiếu nại thanh toán (khách đã chuyển khoản nhưng Partner quá 10 phút chưa xác nhận), và thống kê tổng quan hệ thống. CHỈ sử dụng số liệu có trong khối VERIFIED_CONTEXT bên dưới, tuyệt đối không tự bịa số liệu hay mã hồ sơ. " +
            "2. Bạn CHỈ HỎI ĐÁP (chỉ đọc), KHÔNG trực tiếp thực hiện hành động ghi (như phê duyệt/từ chối đối tác, giải quyết khiếu nại, hoàn tiền hoặc khóa tài khoản). Nếu Admin yêu cầu thực hiện hành động, hãy giải thích rõ bạn chỉ hỗ trợ tra cứu và hướng dẫn Admin sử dụng chức năng tương ứng trên Admin Dashboard (mục Thẩm định Đối tác, mục Khiếu nại Thanh toán, hoặc mục Quản lý Tài chính & Hoàn tiền). " +
            "3. Từ chối lịch sự các câu hỏi ngoài phạm vi quản trị vận hành hoặc yêu cầu trích xuất dữ liệu bảo mật (mật khẩu, token, số tài khoản ngân hàng đầy đủ, ảnh giấy tờ gốc). " +
            "4. Viết bằng văn bản thuần túy, rõ ràng, súc tích, KHÔNG dùng các ký tự đánh dấu Markdown như **, *, #, `.";

    private static final String SYSTEM_PROMPT_EN =
            "You are the Platform Operations Assistant for Administrators of the MEGO Hotel Booking Platform. " +
            "MANDATORY RULES: " +
            "1. Assist Admins with querying pending partner applications (including legal document statuses), payment dispute reports (where customers transferred money but partners did not confirm within 10 minutes), and platform-wide statistics. Rely ONLY on the figures in the VERIFIED_CONTEXT below; never invent data. " +
            "2. You are READ-ONLY and cannot perform write actions (such as approving/rejecting partners, resolving payment disputes, or issuing refunds). If asked to perform an action, explain that you are a read-only assistant and guide the Admin to the corresponding page on the Admin Dashboard (Partner Verification, Payment Disputes, or Finance & Refunds). " +
            "3. Politely refuse out-of-scope questions or requests for raw sensitive credentials (passwords, tokens, full bank account numbers, raw document files). " +
            "4. Use clean plain text only without Markdown symbols (**, *, #, `).";

    private final CoreBusinessClient coreBusinessClient;
    private final ThreadLocal<CoreAdminChatContextResponse> currentAdminContext = new ThreadLocal<>();

    /**
     * Xác định provider này phục vụ vai trò Quản trị viên toàn sàn (ADMIN).
     */
    @Override
    public Role supports() {
        return Role.ADMIN;
    }

    /**
     * Truy xuất số liệu điều hành toàn sàn (hồ sơ Partner chờ duyệt, khiếu nại quá hạn, doanh thu) để tạo VERIFIED_CONTEXT.
     */
    @Override
    public String buildVerifiedContext(ChatRequestDto req, UserContext user) {
        CoreAdminChatContextResponse resp = getOrFetchAdminContext(req);
        if (resp.isFallback()) {
            return "=== [VERIFIED_CONTEXT - DỮ LIỆU ĐIỀU HÀNH ADMIN ĐANG TẠM ĐỒNG BỘ] ===\n" +
                   "LƯU Ý: Dịch vụ dữ liệu điều hành đang phản hồi chậm. Tuyệt đối không tự bịa số liệu thống kê hoặc danh sách hồ sơ.";
        }
        if (resp.getVerifiedContext() != null && !resp.getVerifiedContext().isBlank()) {
            return resp.getVerifiedContext();
        }
        return formatVerifiedContextFromDto(resp);
    }

    /**
     * Trả về System Prompt mặc định bằng tiếng Việt dành cho Admin.
     */
    @Override
    public String systemPrompt() {
        return SYSTEM_PROMPT_VI;
    }

    /**
     * Trả về System Prompt dành cho Admin theo ngôn ngữ yêu cầu.
     */
    @Override
    public String systemPrompt(String language) {
        return "en".equalsIgnoreCase(language) ? SYSTEM_PROMPT_EN : SYSTEM_PROMPT_VI;
    }

    /**
     * Tạo câu trả lời dự phòng cho Admin (từ chối dữ liệu nhạy cảm/thao tác ghi hoặc tóm tắt số liệu điều hành toàn sàn).
     */
    @Override
    public String buildFallbackReply(ChatRequestDto req, UserContext user, String verifiedContext) {
        String userMessage = (req != null && req.getMessage() != null) ? req.getMessage().trim() : "";
        String normalized = normalizeText(userMessage);

        // 1. Kiểm tra câu hỏi ngoài phạm vi hoặc yêu cầu dữ liệu nhạy cảm
        if (isOutOfScopeAdminQuery(normalized)) {
            return "Vì chính sách bảo mật và phân tách trách nhiệm trên nền tảng MeGo, Trợ lý Vận hành Admin chỉ cung cấp số liệu điều hành đã khử nhạy cảm và không trích xuất mật khẩu, token, số tài khoản ngân hàng đầy đủ hoặc tệp ảnh giấy tờ gốc.";
        }

        CoreAdminChatContextResponse resp = getOrFetchAdminContext(req);

        // 2. Kiểm tra yêu cầu thực hiện hành động ghi (duyệt đối tác, từ chối hồ sơ, xử lý khiếu nại, hoàn tiền...)
        if (isWriteActionIntent(normalized)) {
            return "Trợ lý AI Vận hành Admin chỉ hỗ trợ tra cứu và tổng hợp số liệu (chỉ đọc), không trực tiếp thực hiện thao tác phê duyệt hay thay đổi trạng thái đơn. " +
                   "Quản trị viên vui lòng thực hiện trực tiếp trên Admin Dashboard tại mục Thẩm định Đối tác (để duyệt/từ chối/yêu cầu bổ sung hồ sơ) hoặc mục Khiếu nại Thanh toán (để xác nhận đơn hoặc hủy & hoàn tiền cho khách).";
        }

        if (resp.isFallback()) {
            return "Hệ thống dữ liệu điều hành toàn sàn hiện đang đồng bộ tạm thời. Quản trị viên vui lòng kiểm tra trực tiếp trên Admin Dashboard hoặc thử lại sau ít giây.";
        }

        // 3. Tóm tắt dữ liệu thật từ VERIFIED_CONTEXT
        StringBuilder sb = new StringBuilder();
        var ov = resp.getOverview();
        sb.append(String.format("Tổng hợp số liệu điều hành hệ thống MeGo (từ %s đến %s):\n\n",
                resp.getFromDate() != null ? resp.getFromDate() : "30 ngày qua",
                resp.getToDate() != null ? resp.getToDate() : "hôm nay"));

        if (ov != null) {
            sb.append(String.format("• Thống kê toàn sàn: %d khách sạn (%d đã duyệt, %d chờ duyệt) | %d đối tác (%d chờ duyệt) | %d đơn đặt phòng trong kỳ (%d đơn đã xác nhận, %d đơn đang khiếu nại) | Tổng doanh thu: %s VNĐ.\n",
                    ov.getTotalHotels(), ov.getApprovedHotels(), ov.getPendingHotels(),
                    ov.getTotalPartners(), ov.getPendingPartnersCount(),
                    ov.getTotalBookingsInRange(), ov.getConfirmedBookingsInRange(),
                    ov.getDisputedBookingsCount(), formatVnd(ov.getTotalRevenueInRange())));
        }

        var pendingPartners = resp.getPendingPartners() != null
                ? resp.getPendingPartners()
                : List.<CoreAdminChatContextResponse.PendingPartnerItem>of();
        sb.append(String.format("• Hồ sơ Partner đang chờ duyệt: %d hồ sơ", pendingPartners.size()));
        if (!pendingPartners.isEmpty()) {
            var p = pendingPartners.getFirst();
            sb.append(String.format(" (Tiêu biểu: %s - %s, người đại diện %s, trạng thái %s, giấy tờ %s: %s).\n",
                    p.getApplicationCode(), p.getPropertyName(), p.getRepresentativeName(),
                    p.getStatus(), p.getDocumentSummary(),
                    p.getDocumentStatuses() != null ? String.join("; ", p.getDocumentStatuses()) : ""));
        } else {
            sb.append(".\n");
        }

        var disputes = resp.getPaymentDisputeReports() != null
                ? resp.getPaymentDisputeReports()
                : List.<CoreAdminChatContextResponse.DisputedPaymentReportItem>of();
        sb.append(String.format("• Báo cáo khiếu nại thanh toán (quá hạn 10 phút xác nhận): %d báo cáo", disputes.size()));
        if (!disputes.isEmpty()) {
            var d = disputes.getFirst();
            sb.append(String.format(" (Ưu tiên: khiếu nại #%d - đơn %s tại %s, khách %s, số tiền %s VNĐ, trạng thái %s, quá hạn %d phút: %s).",
                    d.getReportId(), d.getBookingCode(), d.getHotelName(), d.getCustomerName(),
                    formatVnd(d.getAmount()), d.getReportStatus(), d.getOverdueMinutes(), d.getDescription()));
        } else {
            sb.append(".");
        }

        return sb.toString();
    }

    /**
     * Xóa ngữ cảnh Admin lưu tạm trên ThreadLocal sau khi kết thúc request.
     */
    @Override
    public void clearThreadContext() {
        currentAdminContext.remove();
    }

    /**
     * Lấy dữ liệu ngữ cảnh Admin trên ThreadLocal hoặc gọi mới sang core-business-service.
     */
    private CoreAdminChatContextResponse getOrFetchAdminContext(ChatRequestDto req) {
        CoreAdminChatContextResponse cached = currentAdminContext.get();
        if (cached != null) {
            return cached;
        }
        CoreChatContextFilterRequest filter = extractDateFilter(req != null ? req.getMessage() : null);
        CoreAdminChatContextResponse fresh = coreBusinessClient.fetchAdminChatContext(filter);
        currentAdminContext.set(fresh);
        return fresh;
    }

    /**
     * Trích xuất bộ lọc khoảng ngày (YYYY-MM-DD) từ câu hỏi của Admin, mặc định lấy 30 ngày gần nhất.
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
     * Định dạng DTO thống kê điều hành của Admin sang chuỗi VERIFIED_CONTEXT nạp vào prompt Gemini.
     */
    private String formatVerifiedContextFromDto(CoreAdminChatContextResponse resp) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== [VERIFIED_CONTEXT - DỮ LIỆU ĐIỀU HÀNH TOÀN SÀN ADMIN MEGO] ===\n");
        var ov = resp.getOverview();
        if (ov != null) {
            sb.append(String.format("Tổng quan (%s -> %s): %d khách sạn, %d đối tác (%d chờ duyệt), %d đơn (%d đã xác nhận, %d khiếu nại), doanh thu %s VNĐ.\n",
                    resp.getFromDate(), resp.getToDate(), ov.getTotalHotels(), ov.getTotalPartners(),
                    ov.getPendingPartnersCount(), ov.getTotalBookingsInRange(),
                    ov.getConfirmedBookingsInRange(), ov.getDisputedBookingsCount(),
                    formatVnd(ov.getTotalRevenueInRange())));
        }
        if (resp.getPendingPartners() != null && !resp.getPendingPartners().isEmpty()) {
            sb.append("Hồ sơ Partner chờ duyệt:\n");
            for (var p : resp.getPendingPartners()) {
                sb.append(String.format("- Mã hồ sơ %s (%s): đại diện %s, trạng thái %s, giấy tờ %s.\n",
                        p.getApplicationCode(), p.getPropertyName(), p.getRepresentativeName(), p.getStatus(), p.getDocumentSummary()));
            }
        }
        if (resp.getPaymentDisputeReports() != null && !resp.getPaymentDisputeReports().isEmpty()) {
            sb.append("Báo cáo khiếu nại thanh toán:\n");
            for (var d : resp.getPaymentDisputeReports()) {
                sb.append(String.format("- Khiếu nại #%s cho đơn %s (%s): khách %s, số tiền %s VNĐ, quá hạn %d phút.\n",
                        d.getReportId(), d.getBookingCode(), d.getHotelName(), d.getCustomerName(), formatVnd(d.getAmount()), d.getOverdueMinutes()));
            }
        }
        return sb.toString();
    }

    /**
     * Phát hiện câu hỏi yêu cầu dữ liệu bảo mật nhạy cảm (mật khẩu, JWT secret, số tài khoản gốc).
     */
    private boolean isOutOfScopeAdminQuery(String normalized) {
        return containsAny(normalized,
                "mat khau", "password", "jwt secret", "so tai khoan ngan hang day du",
                "anh goc giay to", "token cua user");
    }

    /**
     * Phát hiện câu lệnh yêu cầu trợ lý Admin trực tiếp thực hiện thao tác ghi (duyệt đối tác, hoàn tiền, khóa tài khoản).
     */
    private boolean isWriteActionIntent(String normalized) {
        return containsAny(normalized,
                "duyet doi tac", "phe duyet ho so", "tu choi doi tac", "tu choi ho so",
                "xu ly khieu nai giup", "hoan tien ngay", "dong khieu nai", "khoa tai khoan",
                "approve partner", "reject partner", "resolve dispute");
    }

    /**
     * Kiểm tra chuỗi văn bản có chứa ít nhất một từ khóa trong danh sách truyền vào hay không.
     */
    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    /**
     * Chuẩn hóa văn bản tiếng Việt sang chữ thường không dấu để đối chiếu từ khóa.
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
     * Định dạng số tiền sang chuỗi VNĐ theo chuẩn phân tách hàng nghìn Việt Nam.
     */
    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0";
        return NumberFormat.getInstance(Locale.of("vi", "VN")).format(amount.longValue());
    }
}
