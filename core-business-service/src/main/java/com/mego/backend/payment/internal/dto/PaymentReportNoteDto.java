package com.mego.backend.payment.internal.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentReportNoteDto {
    private Long id;
    private Long reportId;
    private Long adminId;
    private String adminName;
    private String note;
    private LocalDateTime createdAt;
}
