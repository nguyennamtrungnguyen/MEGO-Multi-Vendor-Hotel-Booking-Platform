package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerReviewService {

    private final ReviewRepository reviewRepository;
    private final HotelRepository hotelRepository;
    private final PartnerAuthHelper authHelper;

    @Transactional(readOnly = true)
    public ReviewPageDto listReviews(Long hotelId, String filter, Integer rating, Long roomTypeId, String q, String sort) {
        authHelper.requirePermission(PartnerPermission.REVIEW_VIEW);
        authHelper.assertOwnsHotel(hotelId);
        Hotel hotel = hotelRepository.findById(hotelId).orElse(null);
        List<Review> all = reviewRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);

        // Filter
        List<Review> filtered = all.stream().filter(r -> {
            if (rating != null && r.getRating() != rating) return false;
            if (roomTypeId != null && (r.getRoomTypeId() == null || !r.getRoomTypeId().equals(roomTypeId))) return false;

            if (filter != null) {
                switch (filter) {
                    case "UNREPLIED":
                        if (r.getReplyContent() != null) return false;
                        break;
                    case "REPLIED":
                        if (r.getReplyContent() == null) return false;
                        break;
                    case "WITH_PHOTOS":
                        if (r.getPhotoUrls() == null || r.getPhotoUrls().isEmpty()) return false;
                        break;
                    case "NEGATIVE":
                        if (r.getRating() >= 3) return false;
                        break;
                }
            }

            if (q != null && !q.trim().isEmpty()) {
                String kw = q.trim().toLowerCase();
                boolean matchTitle = r.getTitle() != null && r.getTitle().toLowerCase().contains(kw);
                boolean matchContent = r.getContent() != null && r.getContent().toLowerCase().contains(kw);
                boolean matchGuest = r.getGuestName() != null && r.getGuestName().toLowerCase().contains(kw);
                if (!matchTitle && !matchContent && !matchGuest) return false;
            }

            return true;
        }).collect(Collectors.toList());

        // Sort
        if ("OLDEST".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(Review::getCreatedAt));
        } else if ("LOWEST".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparingInt(Review::getRating));
        } else if ("HIGHEST".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparingInt(Review::getRating).reversed());
        } else {
            // NEWEST
            filtered.sort(Comparator.comparing(Review::getCreatedAt).reversed());
        }

        // Summary
        int count = all.size();
        double avg = count > 0 ? all.stream().mapToInt(Review::getRating).average().orElse(0.0) : 0.0;

        Map<Integer, Integer> distribution = new HashMap<>();
        for (int i = 1; i <= 5; i++) distribution.put(i, 0);
        for (Review r : all) {
            distribution.put(r.getRating(), distribution.getOrDefault(r.getRating(), 0) + 1);
        }

        int replied = (int) all.stream().filter(r -> r.getReplyContent() != null).count();
        int unreplied = count - replied;
        int negative = (int) all.stream().filter(r -> r.getRating() < 3).count();
        int withPhotos = (int) all.stream().filter(r -> r.getPhotoUrls() != null && !r.getPhotoUrls().isEmpty()).count();

        Map<String, Integer> counts = Map.of(
                "ALL", count,
                "UNREPLIED", unreplied,
                "REPLIED", replied,
                "WITH_PHOTOS", withPhotos,
                "NEGATIVE", negative
        );

        ReviewCriteriaDto criteria = ReviewCriteriaDto.builder()
                .cleanliness(4.8)
                .service(4.7)
                .amenities(4.6)
                .location(4.9)
                .value(4.7)
                .build();

        ReviewSummaryDto summary = ReviewSummaryDto.builder()
                .hotelAvgRating(hotel != null ? hotel.getAvgRating() : new BigDecimal("4.8"))
                .hotelReviewCount(hotel != null ? hotel.getReviewCount() : count)
                .windowDays(90)
                .count(count)
                .average(Math.round(avg * 10.0) / 10.0)
                .distribution(distribution)
                .criteria(criteria)
                .replied(replied)
                .unreplied(unreplied)
                .overdue(0)
                .negative(negative)
                .withPhotos(withPhotos)
                .avgResponseHours(2.5)
                .counts(counts)
                .build();

        List<ReviewDto> content = filtered.stream().map(this::toDto).collect(Collectors.toList());

        return ReviewPageDto.builder()
                .summary(summary)
                .content(content)
                .build();
    }

    @Transactional
    public ReviewDto replyReview(Long id, String replyContent) {
        authHelper.requirePermission(PartnerPermission.REVIEW_REPLY);
        Review r = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review", "id", id));
        authHelper.assertOwnsHotel(r.getHotelId());

        r.setReplyContent(replyContent);
        r.setRepliedAt(LocalDateTime.now());
        r.setRepliedBy("Quản lý khách sạn");
        reviewRepository.save(r);
        return toDto(r);
    }

    @Transactional
    public ReviewDto reportReview(Long id, String reason, String note) {
        authHelper.requirePermission(PartnerPermission.REVIEW_REPORT);
        Review r = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review", "id", id));
        authHelper.assertOwnsHotel(r.getHotelId());

        if (r.getStatus() == ReviewStatus.REPORTED) {
            throw new BadRequestException("Đánh giá này đã được gửi báo cáo trước đó.");
        }

        r.setStatus(ReviewStatus.REPORTED);
        r.setReportReason(reason);
        r.setReportNote(note);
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

