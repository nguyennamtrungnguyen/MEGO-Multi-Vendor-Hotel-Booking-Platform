package com.mego.backend.partner.internal.dto;

import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerApplicationDto {
    private String code;
    private String representativeName;
    private String email;
    private String propertyName;
    private String hotelCategory;
    private int totalRooms;
    private List<ApplicationDocumentDto> documents;
    private String submittedAt;
    private String slaDueAt;
    private PartnerApprovalStatus status;
    private String rejectReason;
    private Map<String, Object> formSnapshot;
}

