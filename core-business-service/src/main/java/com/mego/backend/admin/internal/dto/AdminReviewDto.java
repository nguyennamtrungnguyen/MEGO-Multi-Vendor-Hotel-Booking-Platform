package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminReviewDto {
    private String id;
    private String code;
    private String bookingCode;
    private Long hotelId;
    private String hotelName;
    private String hotelAddress;
    private String customerName;
    private String customerEmail;
    private int customerBookingsCount;
    private String hotelComplaintRate;
    private String stayDates;
    private String roomType;
    private String stayPrice;
    private double rating;
    private SubRatings subRatings;
    private String comment;
    private List<String> violationsDetected;
    private List<String> customerPhotos;
    private String hotelResponseManager;
    private String hotelExplanation;
    private List<HotelEvidence> hotelEvidence;
    private double aiAnalysisConfidence;
    private String aiRecommendation;
    private String status; // pending, hidden, dismissed, user_warned
    private String urgencyBadge;
    private String timeAgo;
    private String reportReason;
    private String reportCategory;
    private long slaLeftHours;
    private PartnerReply partnerReply;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SubRatings {
        private double location;
        private double clean;
        private double service;
        private double price;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class HotelEvidence {
        private String filename;
        private String size;
        private String note;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PartnerReply {
        private String content;
        private String repliedAt;
        private String repliedBy;
    }
}

