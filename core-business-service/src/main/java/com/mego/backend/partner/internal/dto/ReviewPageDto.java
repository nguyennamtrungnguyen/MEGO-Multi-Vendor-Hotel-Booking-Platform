package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewPageDto {
    private ReviewSummaryDto summary;
    private List<ReviewDto> content;
}

