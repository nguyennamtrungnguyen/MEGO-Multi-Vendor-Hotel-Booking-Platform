package com.mego.backend.partner.internal.dto;

import lombok.*;

/** Tài khoản ngân hàng nhận tiền do chủ cơ sở nhập (PUT /api/partner/payout-account). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayoutAccountRequest {
    private String bankName;
    private String bankAccountNumber;
    private String bankAccountHolder;
}
