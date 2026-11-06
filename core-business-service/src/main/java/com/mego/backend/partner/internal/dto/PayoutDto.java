package com.mego.backend.partner.internal.dto;

import com.mego.backend.payment.internal.domain.PayoutStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayoutDto {
    private Long id;
    private String code;
    private BigDecimal amount;
    private PayoutStatus status;
    private LocalDateTime requestedAt;
    private LocalDateTime processedAt;
    private String bankName;
    private String bankAccountMasked;
    private String accountHolder;
    private String note;
    private String referenceCode;
    private String rejectReason;
}

