package com.mego.backend.payment.internal.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentInfoDto {
    private Long bookingId;
    private String bookingCode;
    private String status;
    private String paymentStatus;
    private Long amount;
    private String transferContent;
    private LocalDateTime holdExpiresAt;
    private String bankCode;
    private String bankName;
    private String accountNo;
    private String accountName;
    private String qrImageUrl;
    private String qrUrl;
}
