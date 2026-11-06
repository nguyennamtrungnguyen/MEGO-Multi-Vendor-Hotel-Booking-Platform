package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewSummaryDto {
    private BigDecimal hotelAvgRating;
    private int hotelReviewCount;
    private int windowDays;
    private int count;
    private double average;
    private Map<Integer, Integer> distribution;
    private ReviewCriteriaDto criteria;
    private int replied;
    private int unreplied;
    private int overdue;
    private int negative;
    private int withPhotos;
    private Double avgResponseHours;
    private Map<String, Integer> counts;
}

