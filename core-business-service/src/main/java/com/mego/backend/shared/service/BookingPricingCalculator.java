package com.mego.backend.shared.service;

import com.mego.backend.promotion.internal.domain.VoucherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Hàm tính giá duy nhất của MeGo dùng chung cho Báo giá, Tạo đơn và Thanh toán:
 * 1. giaPhong = tổng giá từng đêm × số phòng
 * 2. tienGiam = min(promotionDiscount + pointsDiscount, giaPhong)
 * 3. giaSauGiam = giaPhong - tienGiam (nếu giảm trước thuế)
 * 4. phiDichVu = round(giaSauGiam × serviceFeeRate) [mặc định 5%]
 * 5. thueVAT = round((giaSauGiam + phiDichVu) × taxRate) [mặc định 8%]
 * 6. tongThanhToan = giaSauGiam + phiDichVu + thueVAT (trừ thêm postTaxDiscount nếu có)
 * Làm tròn đến đồng (0 chữ số thập phân) theo RoundingMode.HALF_UP.
 */
@Component
public class BookingPricingCalculator {

    public static final BigDecimal DEFAULT_SERVICE_FEE_RATE = new BigDecimal("0.05");
    public static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.08");

    private final BigDecimal serviceFeeRate;
    private final BigDecimal taxRate;
    private final int holdMinutes;

    public BookingPricingCalculator(
            @Value("${mego.pricing.service-fee-rate:0.05}") BigDecimal serviceFeeRate,
            @Value("${mego.pricing.tax-rate:0.08}") BigDecimal taxRate,
            @Value("${mego.payment.hold-minutes:10}") int holdMinutes
    ) {
        this.serviceFeeRate = serviceFeeRate != null && serviceFeeRate.compareTo(BigDecimal.ZERO) >= 0
                ? serviceFeeRate
                : DEFAULT_SERVICE_FEE_RATE;
        this.taxRate = taxRate != null && taxRate.compareTo(BigDecimal.ZERO) >= 0
                ? taxRate
                : DEFAULT_TAX_RATE;
        this.holdMinutes = holdMinutes > 0 ? holdMinutes : 10;
    }

    public BigDecimal getServiceFeeRate() {
        return serviceFeeRate;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public int getHoldMinutes() {
        return holdMinutes;
    }

    public PricingBreakdown calculate(
            BigDecimal giaPhong,
            BigDecimal promotionDiscount,
            BigDecimal pointsDiscount
    ) {
        return calculate(giaPhong, promotionDiscount, pointsDiscount, true, serviceFeeRate, taxRate);
    }

    public PricingBreakdown calculate(
            BigDecimal giaPhong,
            BigDecimal promotionDiscount,
            BigDecimal pointsDiscount,
            boolean preTaxEligible
    ) {
        return calculate(giaPhong, promotionDiscount, pointsDiscount, preTaxEligible, serviceFeeRate, taxRate);
    }

    public static PricingBreakdown calculate(
            BigDecimal giaPhong,
            BigDecimal promotionDiscount,
            BigDecimal pointsDiscount,
            BigDecimal serviceFeeRate,
            BigDecimal taxRate
    ) {
        return calculate(giaPhong, promotionDiscount, pointsDiscount, true, serviceFeeRate, taxRate);
    }

    public static PricingBreakdown calculate(
            BigDecimal giaPhong,
            BigDecimal promotionDiscount,
            BigDecimal pointsDiscount,
            boolean preTaxEligible,
            BigDecimal serviceFeeRate,
            BigDecimal taxRate
    ) {
        BigDecimal safeGiaPhong = nonNegativeRounded(giaPhong);
        BigDecimal rawPromo = nonNegativeRounded(promotionDiscount);
        BigDecimal rawPoints = nonNegativeRounded(pointsDiscount);

        BigDecimal cappedPromo = rawPromo.min(safeGiaPhong);
        BigDecimal remaining = safeGiaPhong.subtract(cappedPromo).max(BigDecimal.ZERO);
        BigDecimal cappedPoints = rawPoints.min(remaining);
        BigDecimal tienGiam = cappedPromo.add(cappedPoints);

        BigDecimal feeRate = serviceFeeRate != null && serviceFeeRate.compareTo(BigDecimal.ZERO) >= 0
                ? serviceFeeRate
                : DEFAULT_SERVICE_FEE_RATE;
        BigDecimal vatRate = taxRate != null && taxRate.compareTo(BigDecimal.ZERO) >= 0
                ? taxRate
                : DEFAULT_TAX_RATE;

        BigDecimal preTaxBase = preTaxEligible
                ? safeGiaPhong.subtract(tienGiam).max(BigDecimal.ZERO)
                : safeGiaPhong;
        BigDecimal phiDichVu = preTaxBase.multiply(feeRate).setScale(0, RoundingMode.HALF_UP);
        BigDecimal taxableAmount = preTaxBase.add(phiDichVu);
        BigDecimal thueVAT = taxableAmount.multiply(vatRate).setScale(0, RoundingMode.HALF_UP);
        BigDecimal giaSauGiam = safeGiaPhong.subtract(tienGiam).max(BigDecimal.ZERO);
        BigDecimal tongThanhToan = preTaxEligible
                ? taxableAmount.add(thueVAT).setScale(0, RoundingMode.HALF_UP)
                : taxableAmount.add(thueVAT).subtract(tienGiam).max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP);

        return new PricingBreakdown(
                safeGiaPhong,
                cappedPromo,
                cappedPoints,
                tienGiam,
                giaSauGiam,
                phiDichVu,
                taxableAmount,
                thueVAT,
                tongThanhToan,
                feeRate,
                vatRate
        );
    }

    public static BigDecimal calculateVoucherDiscount(
            VoucherType type,
            BigDecimal value,
            BigDecimal maxDiscount,
            BigDecimal giaPhong
    ) {
        BigDecimal safeGiaPhong = nonNegativeRounded(giaPhong);
        if (type == null || value == null || value.signum() <= 0 || safeGiaPhong.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal rawDiscount = type == VoucherType.PERCENT
                ? safeGiaPhong.multiply(value).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                : nonNegativeRounded(value);

        if (maxDiscount != null && maxDiscount.signum() > 0 && rawDiscount.compareTo(maxDiscount) > 0) {
            rawDiscount = nonNegativeRounded(maxDiscount);
        }
        return rawDiscount.min(safeGiaPhong).max(BigDecimal.ZERO);
    }

    private static BigDecimal nonNegativeRounded(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return amount.setScale(0, RoundingMode.HALF_UP);
    }

    public record PricingBreakdown(
            BigDecimal giaPhong,
            BigDecimal promotionDiscount,
            BigDecimal pointsDiscount,
            BigDecimal tienGiam,
            BigDecimal giaSauGiam,
            BigDecimal phiDichVu,
            BigDecimal taxableAmount,
            BigDecimal thueVAT,
            BigDecimal tongThanhToan,
            BigDecimal serviceFeeRate,
            BigDecimal taxRate
    ) {}
}
