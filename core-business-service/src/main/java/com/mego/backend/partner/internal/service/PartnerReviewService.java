package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.review.internal.entity.Review;
import com.mego.backend.review.ReviewRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerReviewService {

    private final ReviewRepository reviewRepository;
    private final PartnerAuthHelper authHelper;

    /** Số liệu tổng hợp tính trên đánh giá trong {@value #WINDOW_DAYS} ngày gần đây (giống mock frontend). */
    static final int WINDOW_DAYS = 90;
    /** Đánh giá chưa phản hồi quá {@value #SLA_HOURS} giờ bị tính là quá hạn. */
    static final int SLA_HOURS = 48;
    private static final List<String> FILTERS = List.of("ALL", "UNREPLIED", "REPLIED", "WITH_PHOTOS", "NEGATIVE");

    @Transactional(readOnly = true)
    public ReviewPageDto listReviews(Long hotelId, String filter, Integer rating, Long roomTypeId, String q, String sort) {
        authHelper.requirePermission(PartnerPermission.REVIEW_VIEW);
        Hotel hotel = authHelper.requireOwnedHotel(hotelId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowStart = now.minusDays(WINDOW_DAYS);
        List<Review> recent = reviewRepository.findByHotelIdOrderByCreatedAtDesc(hotelId).stream()
                .filter(r -> r.getCreatedAt() != null && !r.getCreatedAt().isBefore(windowStart))
                .toList();

        String keyword = q == null ? "" : q.trim().toLowerCase().replaceFirst("^#", "");
        String activeFilter = filter == null || filter.isBlank() ? "ALL" : filter.trim().toUpperCase();
        List<Review> filtered = recent.stream()
                .filter(r -> matchesFilter(r, activeFilter))
                .filter(r -> rating == null || r.getRating() == rating)
                .filter(r -> roomTypeId == null || roomTypeId.equals(r.getRoomTypeId()))
                .filter(r -> keyword.isEmpty() || (nz(r.getGuestName()) + " " + nz(r.getBookingCode()) + " " + nz(r.getTitle()) + " " + nz(r.getContent()))
                        .toLowerCase().contains(keyword))
                .sorted(comparator(sort))
                .toList();

        return ReviewPageDto.builder()
                .summary(summarize(hotel, recent, now))
                .content(filtered.stream().map(this::toDto).collect(Collectors.toList()))
                .build();
    }

    static ReviewSummaryDto summarize(Hotel hotel, List<Review> reviews, LocalDateTime now) {
        int count = reviews.size();
        Map<Integer, Integer> distribution = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) distribution.put(i, 0);
        reviews.forEach(r -> distribution.merge(r.getRating(), 1, Integer::sum));

        List<Review> replied = reviews.stream().filter(r -> r.getReplyContent() != null).toList();
        Double avgResponseHours = replied.isEmpty() ? null : round1(replied.stream()
                .mapToDouble(r -> Duration.between(r.getCreatedAt(), r.getRepliedAt() != null ? r.getRepliedAt() : r.getCreatedAt()).toMinutes() / 60.0)
                .average().orElse(0));
        Map<String, Integer> counts = new LinkedHashMap<>();
        FILTERS.forEach(f -> counts.put(f, (int) reviews.stream().filter(r -> matchesFilter(r, f)).count()));

        return ReviewSummaryDto.builder()
                .hotelAvgRating(hotel != null ? hotel.getAvgRating() : null)
                .hotelReviewCount(hotel != null ? hotel.getReviewCount() : count)
                .windowDays(WINDOW_DAYS)
                .count(count)
                .average(avg(reviews, Review::getRating))
                .distribution(distribution)
                .criteria(ReviewCriteriaDto.builder()
                        .cleanliness(avg(reviews, Review::getCleanliness))
                        .service(avg(reviews, Review::getService))
                        .amenities(avg(reviews, Review::getAmenities))
                        .location(avg(reviews, Review::getLocation))
                        .value(avg(reviews, Review::getValue))
                        .build())
                .replied(replied.size())
                .unreplied(count - replied.size())
                .overdue((int) reviews.stream()
                        .filter(r -> r.getReplyContent() == null && r.getStatus() != ReviewStatus.REPORTED)
                        .filter(r -> Duration.between(r.getCreatedAt(), now).toMinutes() > SLA_HOURS * 60L)
                        .count())
                .negative(counts.get("NEGATIVE"))
                .withPhotos(counts.get("WITH_PHOTOS"))
                .avgResponseHours(avgResponseHours)
                .counts(counts)
                .build();
    }

    private static boolean matchesFilter(Review r, String filter) {
        return switch (filter) {
            case "UNREPLIED" -> r.getReplyContent() == null;
            case "REPLIED" -> r.getReplyContent() != null;
            case "WITH_PHOTOS" -> r.getPhotoUrls() != null && !r.getPhotoUrls().isEmpty();
            case "NEGATIVE" -> r.getRating() < 3;
            default -> true;
        };
    }

    private static Comparator<Review> comparator(String sort) {
        Comparator<Review> newest = Comparator.comparing(Review::getCreatedAt).reversed();
        if ("OLDEST".equalsIgnoreCase(sort)) return Comparator.comparing(Review::getCreatedAt);
        if ("LOWEST".equalsIgnoreCase(sort)) return Comparator.comparingInt(Review::getRating).thenComparing(newest);
        if ("HIGHEST".equalsIgnoreCase(sort)) return Comparator.comparingInt(Review::getRating).reversed().thenComparing(newest);
        return newest;
    }

    private static double avg(List<Review> reviews, java.util.function.ToIntFunction<Review> pick) {
        return reviews.isEmpty() ? 0.0 : round1(reviews.stream().mapToInt(pick).average().orElse(0));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    @Transactional
    public ReviewDto replyReview(Long id, String replyContent) {
        authHelper.requirePermission(PartnerPermission.REVIEW_REPLY);
        Review r = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá."));
        authHelper.assertOwnsHotel(r.getHotelId());

        String text = replyContent == null ? "" : replyContent.trim();
        if (text.length() < 10) throw new BadRequestException("Phản hồi tối thiểu 10 ký tự.");
        if (text.length() > 1000) throw new BadRequestException("Phản hồi tối đa 1.000 ký tự.");

        r.setReplyContent(text);
        r.setRepliedAt(LocalDateTime.now());
        r.setRepliedBy("Ban quản lý khách sạn");
        reviewRepository.save(r);
        return toDto(r);
    }

    @Transactional
    public ReviewDto reportReview(Long id, String reason, String note) {
        authHelper.requirePermission(PartnerPermission.REVIEW_REPORT);
        Review r = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá."));
        authHelper.assertOwnsHotel(r.getHotelId());

        if (r.getStatus() == ReviewStatus.REPORTED) {
            throw new BadRequestException("Đánh giá này đã được báo cáo, đang chờ MeGo kiểm duyệt.");
        }
        if (reason == null || reason.isBlank()) throw new BadRequestException("Vui lòng chọn lý do báo cáo.");
        String text = note == null ? "" : note.trim();
        if (text.length() < 10) throw new BadRequestException("Mô tả lý do báo cáo tối thiểu 10 ký tự.");
        if (text.length() > 1000) throw new BadRequestException("Mô tả lý do báo cáo tối đa 1.000 ký tự.");

        r.setStatus(ReviewStatus.REPORTED);
        r.setReportReason(reason.trim());
        r.setReportNote(text);
        r.setReportedAt(LocalDateTime.now());
        reviewRepository.save(r);
        return toDto(r);
    }

    private ReviewDto toDto(Review r) {
        ReviewDto.ReplyInfo reply = null;
        if (r.getReplyContent() != null) {
            reply = ReviewDto.ReplyInfo.builder()
                    .content(r.getReplyContent())
                    .repliedAt(r.getRepliedAt() != null ? r.getRepliedAt().toString() : "")
                    .repliedBy(r.getRepliedBy() != null ? r.getRepliedBy() : "")
                    .build();
        }

        ReviewDto.ReportInfo report = null;
        if (r.getReportReason() != null) {
            report = ReviewDto.ReportInfo.builder()
                    .reason(r.getReportReason())
                    .note(r.getReportNote())
                    .reportedAt(r.getReportedAt() != null ? r.getReportedAt().toString() : "")
                    .build();
        }

        ReviewCriteriaDto crit = ReviewCriteriaDto.builder()
                .cleanliness(r.getCleanliness())
                .service(r.getService())
                .amenities(r.getAmenities())
                .location(r.getLocation())
                .value(r.getValue())
                .build();

        return ReviewDto.builder()
                .id(r.getId())
                .hotelId(r.getHotelId())
                .bookingId(r.getBookingId())
                .bookingCode(r.getBookingCode())
                .roomTypeId(r.getRoomTypeId())
                .roomTypeName(r.getRoomTypeName())
                .guestName(r.getGuestName())
                .memberTier(r.getMemberTier())
                .travelType(r.getTravelType())
                .stayFrom(r.getStayFrom() != null ? r.getStayFrom().toString() : "")
                .stayTo(r.getStayTo() != null ? r.getStayTo().toString() : "")
                .rating(r.getRating())
                .criteria(crit)
                .title(r.getTitle())
                .content(r.getContent())
                .language(r.getLanguage())
                .photoUrls(r.getPhotoUrls() != null ? new ArrayList<>(r.getPhotoUrls()) : List.of())
                .createdAt(r.getCreatedAt() != null ? r.getCreatedAt().toString() : LocalDateTime.now().toString())
                .status(r.getStatus())
                .reply(reply)
                .report(report)
                .build();
    }
}

