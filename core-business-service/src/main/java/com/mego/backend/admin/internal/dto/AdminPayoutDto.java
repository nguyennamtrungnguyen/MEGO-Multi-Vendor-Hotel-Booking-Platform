package com.mego.backend.admin.internal.dto;

import com.mego.backend.payment.internal.domain.PayoutStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Lệnh rút tiền của đối tác trong màn đối soát của admin. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPayoutDto {
    private Long id;
    private String code;
    private Long partnerProfileId;
    private String partnerName;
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
    /** Số dư khả dụng hiện tại của đối tác (đã trừ các lệnh chưa bị từ chối, gồm cả lệnh này). */
    private BigDecimal partnerAvailableBalance;
}
