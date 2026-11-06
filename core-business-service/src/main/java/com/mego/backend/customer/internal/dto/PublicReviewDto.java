package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicReviewDto {
    private String id;
    private String authorName;
    private String authorAvatar;
    private double rating;
    private String ratingText;
    private String stayDate;
    private String roomType;
    private String travelerType;
    private String comment;
    private int likes;
    private List<String> photoUrls;
    private String replyContent;
    private LocalDateTime repliedAt;
    private String repliedBy;
    private LocalDateTime createdAt;
}

