package com.mego.backend.partner.internal.dto;

import com.mego.backend.review.internal.domain.ReviewStatus;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewDto {
    private Long id;
    private Long hotelId;
    private Long bookingId;
    private String bookingCode;
    private Long roomTypeId;
    private String roomTypeName;
    private String guestName;
    private String memberTier;
    private String travelType;
    private String stayFrom;
    private String stayTo;
    private int rating;
    private ReviewCriteriaDto criteria;
    private String title;
    private String content;
    private String language;
    private List<String> photoUrls;
    private String createdAt;
    private ReviewStatus status;
    private ReplyInfo reply;
    private ReportInfo report;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReplyInfo {
        private String content;
        private String repliedAt;
        private String repliedBy;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReportInfo {
        private String reason;
        private String note;
        private String reportedAt;
    }
}

