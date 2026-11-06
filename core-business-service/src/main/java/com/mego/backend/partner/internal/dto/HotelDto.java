package com.mego.backend.partner.internal.dto;

import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelDto {
    private Long id;
    private Long partnerProfileId;
    private Long destinationId;
    private String name;
    private String slug;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private int starRating;
    private String description;
    private String checkInTime;
    private String checkOutTime;
    private BigDecimal distanceToCenterKm;
    private PartnerApprovalStatus approvalStatus;
    private String rejectReason;
    private boolean active;
    private BigDecimal avgRating;
    private int reviewCount;
    private List<Long> amenityIds;
    private List<HotelImageDto> images;
}

