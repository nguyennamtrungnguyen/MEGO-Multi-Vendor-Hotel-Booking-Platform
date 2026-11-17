package com.mego.backend.payment.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromoValidateResponse {
    private boolean valid;
    private String code;
    private String name;
    private Long originalAmount;
    private Long discountAmount;
    private Long finalAmount;
    private String message;
}
