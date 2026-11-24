package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WalletSummaryDto {
    private BigDecimal availableBalance;
    private BigDecimal pendingBalance;
    /** Tiền MeGo đang giữ (đơn đã thanh toán, khách chưa trả phòng), sau khi trừ hoa hồng. */
    private BigDecimal heldBalance;
    private BigDecimal inProgressPayouts;
    private BigDecimal paidThisMonth;
    private BigDecimal minPayout;
    private BigDecimal dailyLimit;
    private BigDecimal requestedToday;
    private PayoutAccountDto account;
}

