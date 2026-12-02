package com.mego.backend.shared.service;

import com.mego.backend.promotion.internal.domain.VoucherType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BookingPricingCalculatorTest {

    private static final BigDecimal FEE_RATE = new BigDecimal("0.05");
    private static final BigDecimal TAX_RATE = new BigDecimal("0.08");

    @Test
    void case1_oneMillionNoVoucher_returns1134000() {
        BookingPricingCalculator.PricingBreakdown result = BookingPricingCalculator.calculate(
                new BigDecimal("1000000"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                FEE_RATE,
                TAX_RATE
        );

        assertThat(result.giaPhong()).isEqualByComparingTo("1000000");
        assertThat(result.tienGiam()).isEqualByComparingTo("0");
        assertThat(result.giaSauGiam()).isEqualByComparingTo("1000000");
        assertThat(result.phiDichVu()).isEqualByComparingTo("50000");
        assertThat(result.thueVAT()).isEqualByComparingTo("84000");
        assertThat(result.tongThanhToan()).isEqualByComparingTo("1134000");
    }

    @Test
    void case2_oneMillionVoucher10Percent_returns1020600() {
        BigDecimal giaPhong = new BigDecimal("1000000");
        BigDecimal tienGiam = BookingPricingCalculator.calculateVoucherDiscount(
                VoucherType.PERCENT,
                new BigDecimal("10"),
                null,
                giaPhong
        );
        assertThat(tienGiam).isEqualByComparingTo("100000");

        BookingPricingCalculator.PricingBreakdown result = BookingPricingCalculator.calculate(
                giaPhong,
                tienGiam,
                BigDecimal.ZERO,
                FEE_RATE,
                TAX_RATE
        );

        assertThat(result.giaSauGiam()).isEqualByComparingTo("900000");
        assertThat(result.phiDichVu()).isEqualByComparingTo("45000");
        assertThat(result.thueVAT()).isEqualByComparingTo("75600");
        assertThat(result.tongThanhToan()).isEqualByComparingTo("1020600");
    }

    @Test
    void case3_oneMillionVoucher20PercentMax150k_returns963900() {
        BigDecimal giaPhong = new BigDecimal("1000000");
        BigDecimal tienGiam = BookingPricingCalculator.calculateVoucherDiscount(
                VoucherType.PERCENT,
                new BigDecimal("20"),
                new BigDecimal("150000"),
                giaPhong
        );
        assertThat(tienGiam).isEqualByComparingTo("150000");

        BookingPricingCalculator.PricingBreakdown result = BookingPricingCalculator.calculate(
                giaPhong,
                tienGiam,
                BigDecimal.ZERO,
                FEE_RATE,
                TAX_RATE
        );

        // giaSauGiam = 850,000; phiDichVu = 42,500; VAT = 8% * 892,500 = 71,400; total = 963,900
        assertThat(result.giaSauGiam()).isEqualByComparingTo("850000");
        assertThat(result.phiDichVu()).isEqualByComparingTo("42500");
        assertThat(result.thueVAT()).isEqualByComparingTo("71400");
        assertThat(result.tongThanhToan()).isEqualByComparingTo("963900");
    }

    @Test
    void case4_twoNightsTwoRoomsOneMillionNoVoucher_returns4536000() {
        BigDecimal giaPhong = new BigDecimal("4000000");
        BookingPricingCalculator.PricingBreakdown result = BookingPricingCalculator.calculate(
                giaPhong,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                FEE_RATE,
                TAX_RATE
        );

        // giaSauGiam = 4,000,000; phiDichVu = 200,000; VAT = 8% * 4,200,000 = 336,000; total = 4,536,000
        assertThat(result.giaSauGiam()).isEqualByComparingTo("4000000");
        assertThat(result.phiDichVu()).isEqualByComparingTo("200000");
        assertThat(result.thueVAT()).isEqualByComparingTo("336000");
        assertThat(result.tongThanhToan()).isEqualByComparingTo("4536000");
    }

    @Test
    void case5_fixedVoucherGreaterThanRoomPrice_returnsZero() {
        BigDecimal giaPhong = new BigDecimal("1000000");
        BigDecimal tienGiam = BookingPricingCalculator.calculateVoucherDiscount(
                VoucherType.FIXED_AMOUNT,
                new BigDecimal("1500000"),
                null,
                giaPhong
        );
        assertThat(tienGiam).isEqualByComparingTo("1000000");

        BookingPricingCalculator.PricingBreakdown result = BookingPricingCalculator.calculate(
                giaPhong,
                tienGiam,
                BigDecimal.ZERO,
                FEE_RATE,
                TAX_RATE
        );

        assertThat(result.tienGiam()).isEqualByComparingTo("1000000");
        assertThat(result.giaSauGiam()).isEqualByComparingTo("0");
        assertThat(result.phiDichVu()).isEqualByComparingTo("0");
        assertThat(result.thueVAT()).isEqualByComparingTo("0");
        assertThat(result.tongThanhToan()).isEqualByComparingTo("0");
    }
}
