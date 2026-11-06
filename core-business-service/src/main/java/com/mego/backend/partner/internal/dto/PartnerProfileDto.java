package com.mego.backend.partner.internal.dto;

import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerProfileDto {
    private Long id;
    private Long userId;
    private String businessName;
    private String taxCode;
    private String address;
    private String contactPhone;
    private String bankName;
    private String bankAccountNumber;
    private String bankAccountHolder;
    private BigDecimal commissionRate;
    private PartnerApprovalStatus approvalStatus;
    private String rejectReason;
    private List<String> legalDocumentUrls;
}

