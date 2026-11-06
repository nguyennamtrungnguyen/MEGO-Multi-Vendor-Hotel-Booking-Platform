package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewCriteriaDto {
    private double cleanliness;
    private double service;
    private double amenities;
    private double location;
    private double value;
}

