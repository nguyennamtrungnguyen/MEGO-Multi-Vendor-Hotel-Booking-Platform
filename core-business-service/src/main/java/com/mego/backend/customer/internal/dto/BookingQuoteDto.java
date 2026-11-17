package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingQuoteDto {
    private BigDecimal subtotal;
    private BigDecimal taxes;
    private BigDecimal promotionDiscount;
    private BigDecimal pointsDiscount;
    private BigDecimal discount;
    private BigDecimal total;
}
