package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerVerificationActionRequest {
    private String action; // approve, reject, request_docs, start_verifying
    private String reason;
    private String note;
}

