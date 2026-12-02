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
    private BigDecimal discountedSubtotal;
    private BigDecimal serviceFee;
    private BigDecimal taxes;
    private BigDecimal promotionDiscount;
    private BigDecimal pointsDiscount;
    private BigDecimal discount;
    private BigDecimal total;
    private BigDecimal serviceFeeRate;
    private BigDecimal taxRate;

    private BigDecimal giaPhong;
    private BigDecimal tienGiam;
    private BigDecimal giaSauGiam;
    private BigDecimal phiDichVu;
    private BigDecimal thueVAT;
    private BigDecimal tongThanhToan;
}
