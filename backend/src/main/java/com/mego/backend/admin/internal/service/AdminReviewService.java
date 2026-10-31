package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminReviewDto;
import com.mego.backend.admin.internal.dto.ReviewModerationActionRequest;
import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.review.internal.entity.Review;
import com.mego.backend.review.internal.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminReviewService {

    private final ReviewRepository reviewRepository;
    private final AdminAuditLogService auditLogService;

    // Bộ nhớ cache cho các review đang trong quy trình xử lý vi phạm
    private final ConcurrentHashMap<String, AdminReviewDto> flaggedReviewsCache = new ConcurrentHashMap<>();

    private void initDefaultReviewsIfEmpty() {
        if (!flaggedReviewsCache.isEmpty()) return;

        AdminReviewDto r1 = AdminReviewDto.builder()
                .id("rev-01")
                .code("#REV-2026-10492")
                .bookingCode("#BK-89420")
                .hotelName("Grand Sunrise Boutique Hotel Da Nang")
                .hotelAddress("Sơn Trà, Đà Nẵng")
                .customerName("Hoàng Nguyễn")
                .customerEmail("hoang.nguyen92@gmail.com")
                .customerBookingsCount(2)
                .hotelComplaintRate("0.12%")
                .stayDates("14/10 - 21/10/2026")
                .roomType("Deluxe Ocean View (King Bed)")
                .stayPrice("3.420.000 đ")
                .rating(1.0)
                .subRatings(new AdminReviewDto.SubRatings(2.0, 1.0, 1.0, 1.0))
                .comment("lừa đảo , đồ ăn sáng như cho người ăn . Ai đi du lịch Đà Nẵng hãy sang khách sạn XYZ đối diện tốt hơn gấp vạn lần , nhân viên lịch thiệp và không bao giờ chặt chém khách như bọn này!")
                .violationsDetected(List.of(
                        "1. Sử dụng từ ngữ miệt thị xúc phạm (\"như cho người ăn\", \"chặt chém\").",
                        "2. Quảng cáo định hướng khách sang cơ sở đối thủ trực tiếp (\"khách sạn XYZ đối diện\")."
                ))
                .customerPhotos(List.of(
                        "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?w=300&auto=format&fit=crop&q=60",
                        "https://images.unsplash.com/photo-1566073771259-6a8506099945?w=300&auto=format&fit=crop&q=60"
                ))
                .hotelResponseManager("Mai Phương (Quản lý Điều hành)")
                .hotelExplanation("Khách quy định trả phòng lúc 12:00 nhưng yêu cầu lưu trú tại phòng Deluxe tới 16:00 hoàn toàn miễn phí. Khách sạn đã linh hoạt hỗ trợ giảm 50% tiền phụ thu nhưng khách không đồng ý, đe dọa viết đánh giá xấu bôi nhọ trên mạng xã hội. Đối tác có camera ghi lại hình ảnh nhân viên giải thích ôn hòa.")
                .hotelEvidence(List.of(
                        new AdminReviewDto.HotelEvidence("CCTV_SanhLetan_14h30.mp4", "48.2 MB", "Bằng chứng camera sảnh"),
                        new AdminReviewDto.HotelEvidence("Bien_ban_bao_cao_su_viec.pdf", "2.1 MB", "Có chữ ký đối chất")
                ))
                .aiAnalysisConfidence(94.8)
                .aiRecommendation("Đánh giá có dấu hiệu trả đũa (Retaliatory Reviews) do tranh chấp phụ thu check-out theo đúng quy định niêm yết. Vi phạm trực tiếp điều 8.3 Quy chế Sàn MeGo. Đề xuất: ẨN ĐÁNH GIÁ & BẢO VỆ CHỈ SỐ KHÁCH SẠN.")
                .status("pending")
                .urgencyBadge("Khẩn cấp")
                .timeAgo("12 phút trước")
                .build();

        AdminReviewDto r2 = AdminReviewDto.builder()
                .id("rev-02")
                .code("#REV-2026-10448")
                .bookingCode("#BK-77129")
                .hotelName("Sapa Misty Valley Homestay")
                .hotelAddress("Sa Pa, Lào Cai")
                .customerName("Trần Minh")
                .customerEmail("minhtran.vn@outlook.com")
                .customerBookingsCount(5)
                .hotelComplaintRate("0.25%")
                .stayDates("10/10 - 12/10/2026")
                .roomType("Mộc Châu Bungalow")
                .stayPrice("1.250.000 đ")
                .rating(2.0)
                .subRatings(new AdminReviewDto.SubRatings(4.0, 2.0, 1.0, 2.0))
                .comment("Quảng cáo dịch vụ tour bên ngoài, lôi kéo khách giao dịch riêng qua Zalo cá nhân không thông qua sàn MeGo...")
                .violationsDetected(List.of(
                        "1. Chứa thông tin số điện thoại / lôi kéo giao dịch ngoài nền tảng."
                ))
                .customerPhotos(Collections.emptyList())
                .hotelResponseManager("Hoàng Thị Mai (Chủ cơ sở)")
                .hotelExplanation("Nhân viên lễ tân giới thiệu dịch vụ xe ôm bản địa giúp khách, không cố ý lách sàn.")
                .hotelEvidence(List.of(
                        new AdminReviewDto.HotelEvidence("Tinnhan_Zalo_Tour.png", "1.4 MB", "Ảnh chụp tin nhắn")
                ))
                .aiAnalysisConfidence(89.2)
                .aiRecommendation("Yêu cầu chỉnh sửa lược bỏ thông tin liên hệ riêng.")
                .status("pending")
                .urgencyBadge("Cần xử lý")
                .timeAgo("1 giờ trước")
                .build();

        flaggedReviewsCache.put(r1.getId(), r1);
        flaggedReviewsCache.put(r2.getId(), r2);
    }

    public List<AdminReviewDto> getAllFlaggedReviews() {
        initDefaultReviewsIfEmpty();
        return new ArrayList<>(flaggedReviewsCache.values());
    }

    @Transactional
    public AdminReviewDto moderateReview(String id, ReviewModerationActionRequest request, String adminEmail) {
        initDefaultReviewsIfEmpty();
        AdminReviewDto item = flaggedReviewsCache.get(id);
        if (item == null) {
            throw new IllegalArgumentException("Không tìm thấy đánh giá khiếu nại ID: " + id);
        }

        String action = request.getAction() != null ? request.getAction().toLowerCase() : "dismiss";
        String newStatus;
        String actionTitle;

        switch (action) {
            case "hide":
                newStatus = "hidden";
                actionTitle = "Ẩn đánh giá vi phạm";
                break;
            case "user_warned":
                newStatus = "user_warned";
                actionTitle = "Cảnh cáo người dùng vi phạm";
                break;
            case "approve":
            case "dismiss":
            default:
                newStatus = "dismissed";
                actionTitle = "Bác bỏ khiếu nại đánh giá";
                break;
        }

        item.setStatus(newStatus);
        flaggedReviewsCache.put(id, item);

        // Nếu có review trong database với ID tương ứng thì update status
        try {
            Long revDbId = Long.parseLong(id.replace("rev-", ""));
            Optional<Review> dbReview = reviewRepository.findById(revDbId);
            if (dbReview.isPresent()) {
                Review r = dbReview.get();
                if ("hidden".equals(newStatus) || "user_warned".equals(newStatus)) {
                    r.setStatus(ReviewStatus.HIDDEN);
                } else {
                    r.setStatus(ReviewStatus.VISIBLE);
                }
                reviewRepository.save(r);
            }
        } catch (Exception ignored) {}

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                actionTitle,
                "REVIEW",
                item.getCode(),
                "Kiểm duyệt đánh giá " + item.getCode() + ": chuyển trạng thái thành " + newStatus + ". Ghi chú: " + request.getNote()
        );

        return item;
    }
}

