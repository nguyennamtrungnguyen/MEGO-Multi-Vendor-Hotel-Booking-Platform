package com.mego.backend.payment.internal.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentStateDto {
    private Long bookingId;
    private String bookingCode;
    private String status;
    private String paymentStatus;
    private LocalDateTime holdExpiresAt;
    private LocalDateTime claimedAt;
    private LocalDateTime partnerRespondBy;
    private LocalDateTime confirmedAt;
    private String rejectedReason;
    private String cancelReason;
    private boolean canReport;
    private boolean hasOpenReport;
    private Long latestReportId;
}
