package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminReviewDto;
import com.mego.backend.admin.internal.dto.ReviewModerationActionRequest;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.review.ReviewRepository;
import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.review.internal.entity.Review;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Kiểm duyệt đánh giá bị đối tác báo cáo vi phạm.
 *
 * <p>Đọc / ghi trực tiếp bảng {@code review_reviews}: đối tác báo cáo → {@code status = REPORTED}, {@code reported_at}
 * được ghi; admin ẩn → {@code HIDDEN}, bác bỏ → {@code VISIBLE}. Trước đây danh sách nằm trong bộ nhớ (2 mẫu cố định)
 * nên báo cáo thật của đối tác không bao giờ tới admin và mất khi khởi động lại.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminReviewService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Khớp REPORT_REASONS ở frontend đối tác (components/reviews/ReviewCard.tsx). */
    private static final Map<String, String> REASON_LABELS = Map.of(
            "NOT_A_GUEST", "Người viết không phải khách lưu trú",
            "OFFENSIVE", "Ngôn từ xúc phạm, thù ghét",
            "SPAM", "Quảng cáo / spam",
            "WRONG_HOTEL", "Đánh giá nhầm khách sạn",
            "OTHER", "Thông tin sai sự thật / lý do khác");

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final HotelRepository hotelRepository;
    private final AdminAuditLogService auditLogService;

    @Transactional(readOnly = true)
    public List<AdminReviewDto> getAllFlaggedReviews() {
        List<AdminReviewDto> result = new ArrayList<>();
        for (Review r : reviewRepository.findByReportedAtIsNotNullOrderByReportedAtDesc()) {
            result.add(toDto(r));
        }
        return result;
    }

    /**
     * @param id id đánh giá (chấp nhận dạng "rev-12" hoặc "12")
     */
    @Transactional
    public AdminReviewDto moderateReview(String id, ReviewModerationActionRequest request, String adminEmail) {
        Long reviewId = parseId(id);
        Review r = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá: " + id));
        if (r.getReportedAt() == null) {
            throw new BadRequestException("Đánh giá này không bị báo cáo vi phạm.");
        }
        if (request == null || request.getAction() == null || request.getAction().isBlank()) {
            throw new BadRequestException("Thiếu thao tác kiểm duyệt (hide / dismiss / user_warned).");
        }

        String action = request.getAction().trim().toLowerCase();
        String actionTitle;
        switch (action) {
            case "hide" -> {
                r.setStatus(ReviewStatus.HIDDEN);
                actionTitle = "Ẩn đánh giá vi phạm";
            }
            case "user_warned", "warn_user" -> {
                r.setStatus(ReviewStatus.HIDDEN);
                actionTitle = "Cảnh cáo người dùng vi phạm";
            }
            case "dismiss", "approve" -> {
                r.setStatus(ReviewStatus.VISIBLE);
                actionTitle = "Bác bỏ khiếu nại đánh giá";
            }
            default -> throw new BadRequestException("Thao tác kiểm duyệt không hợp lệ: " + request.getAction());
        }
        reviewRepository.save(r);

        AdminReviewDto dto = toDto(r);
        if ("user_warned".equals(action) || "warn_user".equals(action)) dto.setStatus("user_warned");
        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin",
                actionTitle,
                "REVIEW",
                dto.getCode(),
                "Kiểm duyệt đánh giá " + dto.getCode() + ": " + dto.getStatus()
                        + (request.getNote() != null && !request.getNote().isBlank() ? ". Ghi chú: " + request.getNote() : "")
        );
        return dto;
    }

    // ── Nội bộ ───────────────────────────────────────────────────────────────

    private static Long parseId(String id) {
        try {
            return Long.parseLong(id.trim().replace("rev-", ""));
        } catch (Exception e) {
            throw new BadRequestException("Mã đánh giá không hợp lệ: " + id);
        }
    }

    private AdminReviewDto toDto(Review r) {
        Hotel hotel = r.getHotelId() != null ? hotelRepository.findById(r.getHotelId()).orElse(null) : null;
        Booking booking = r.getBookingId() != null ? bookingRepository.findById(r.getBookingId()).orElse(null) : null;

        String status = switch (r.getStatus()) {
            case REPORTED -> "pending";
            case HIDDEN -> "hidden";
            case VISIBLE -> "dismissed";
        };
        long hoursSinceReport = r.getReportedAt() != null ? Duration.between(r.getReportedAt(), LocalDateTime.now()).toHours() : 0;

        String reason = r.getReportReason() != null ? REASON_LABELS.getOrDefault(r.getReportReason().toUpperCase(), r.getReportReason()) : "Không rõ";
        List<String> violations = new ArrayList<>();
        violations.add("Lý do đối tác báo cáo: " + reason);
        if (r.getReportNote() != null && !r.getReportNote().isBlank()) violations.add("Ghi chú: " + r.getReportNote());

        return AdminReviewDto.builder()
                .id(String.valueOf(r.getId()))
                .code("#REV-" + r.getId())
                .bookingCode(r.getBookingCode() != null ? r.getBookingCode() : "—")
                .hotelId(r.getHotelId())
                .hotelName(hotel != null ? hotel.getName() : "—")
                .hotelAddress(hotel != null && hotel.getAddress() != null ? hotel.getAddress() : "")
                .customerName(r.getGuestName() != null ? r.getGuestName() : "Khách hàng")
                .customerEmail(booking != null && booking.getContactEmail() != null ? booking.getContactEmail() : "")
                .customerBookingsCount(booking != null && booking.getUserId() != null
                        ? (int) bookingRepository.countByUserIdAndStatus(booking.getUserId(), BookingStatus.COMPLETED) : 0)
                .hotelComplaintRate("—")
                .stayDates(r.getStayFrom() != null && r.getStayTo() != null
                        ? r.getStayFrom().format(DAY) + " - " + r.getStayTo().format(DAY) : "—")
                .roomType(r.getRoomTypeName() != null ? r.getRoomTypeName() : "—")
                .stayPrice(booking != null && booking.getTotal() != null ? formatVnd(booking.getTotal()) : "—")
                .rating(r.getRating())
                .subRatings(new AdminReviewDto.SubRatings(r.getLocation(), r.getCleanliness(), r.getService(), r.getValue()))
                .comment(r.getContent())
                .violationsDetected(violations)
                .customerPhotos(r.getPhotoUrls() != null ? new ArrayList<>(r.getPhotoUrls()) : List.of())
                .hotelResponseManager("Đối tác " + (hotel != null ? hotel.getName() : ""))
                .hotelExplanation(r.getReportNote() != null ? r.getReportNote() : "")
                .hotelEvidence(List.of())
                // Chưa có hệ thống AI chấm điểm: để 0 và ghi rõ, không hiển thị số giả
                .aiAnalysisConfidence(0)
                .aiRecommendation("Chưa có phân tích tự động – admin xem nội dung và quyết định.")
                .status(status)
                .urgencyBadge("pending".equals(status) ? (hoursSinceReport >= 48 ? "Quá hạn" : "Cần xử lý") : "Đã xử lý")
                .timeAgo(timeAgo(r.getReportedAt()))
                .reportReason(r.getReportReason())
                .reportCategory(r.getReportReason())
                .slaLeftHours(Math.max(0, 48 - hoursSinceReport))
                .partnerReply(r.getReplyContent() != null
                        ? AdminReviewDto.PartnerReply.builder()
                                .content(r.getReplyContent())
                                .repliedAt(r.getRepliedAt() != null ? r.getRepliedAt().toString() : "")
                                .repliedBy(r.getRepliedBy() != null ? r.getRepliedBy() : "")
                                .build()
                        : null)
                .build();
    }

    private static String formatVnd(BigDecimal v) {
        return String.format("%,d đ", v.longValue()).replace(',', '.');
    }

    private static String timeAgo(LocalDateTime t) {
        if (t == null) return "";
        long minutes = Duration.between(t, LocalDateTime.now()).toMinutes();
        if (minutes < 1) return "Vừa xong";
        if (minutes < 60) return minutes + " phút trước";
        if (minutes < 60 * 24) return (minutes / 60) + " giờ trước";
        return (minutes / (60 * 24)) + " ngày trước";
    }
}
