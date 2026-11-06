package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayoutAccountDto {
    private String bankName;
    private String bankAccountNumber;
    private String bankAccountHolder;
    private BigDecimal commissionRate;
}

