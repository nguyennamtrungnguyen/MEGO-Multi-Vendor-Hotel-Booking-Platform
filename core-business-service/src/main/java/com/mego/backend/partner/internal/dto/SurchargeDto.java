package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurchargeDto {
    private Long id;
    private String type;
    private String description;
    private BigDecimal amount;
    private String createdAt;
}

