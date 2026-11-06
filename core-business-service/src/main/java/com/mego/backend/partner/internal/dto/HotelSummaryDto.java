package com.mego.backend.partner.internal.dto;

import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelSummaryDto {
    private Long id;
    private String name;
    private String slug;
    private int starRating;
    private String destinationName;
    private PartnerApprovalStatus approvalStatus;
    private boolean active;
}

