package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.shared.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Quy tắc khách sạn xác nhận thanh toán và nhập số tiền hoàn khi duyệt hủy. */
class PartnerBookingRulesTest {

    private static Booking booking(BookingStatus status, String paymentStatus, String total, String paid) {
        return Booking.builder()
                .status(status)
                .paymentStatus(paymentStatus)
                .total(new BigDecimal(total))
                .paidAmount(paid == null ? null : new BigDecimal(paid))
                .build();
    }

    @Test
    void awaitingPaymentOnlyForPendingOrderWaitingForHotel() {
        assertThat(PartnerBookingService.isAwaitingPayment(booking(BookingStatus.PENDING_PAYMENT, "AWAITING_CONFIRMATION", "100", null))).isTrue();
        assertThat(PartnerBookingService.isAwaitingPayment(booking(BookingStatus.PENDING_PAYMENT, "REJECTED", "100", null))).isFalse();
        assertThat(PartnerBookingService.isAwaitingPayment(booking(BookingStatus.PENDING_PAYMENT, "UNPAID", "100", null))).isFalse();
        assertThat(PartnerBookingService.isAwaitingPayment(booking(BookingStatus.CONFIRMED, "PAID", "100", "100"))).isFalse();
        assertThat(PartnerBookingService.isAwaitingPayment(booking(BookingStatus.CANCELLED, "AWAITING_CONFIRMATION", "100", null))).isFalse();
    }

    @Test
    void amountPaidUsesRecordedMoneyOrTotalWhileAwaitingConfirmation() {
        assertThat(PartnerBookingService.amountPaid(booking(BookingStatus.CONFIRMED, "PAID", "3000000", "3000000"))).isEqualByComparingTo("3000000");
        // Chưa ghi nhận tiền nhưng khách báo đã thanh toán: mức trần hoàn là tổng tiền đơn
        assertThat(PartnerBookingService.amountPaid(booking(BookingStatus.PENDING_PAYMENT, "AWAITING_CONFIRMATION", "2000000", null))).isEqualByComparingTo("2000000");
        // Trả tại khách sạn, chưa trả gì
        assertThat(PartnerBookingService.amountPaid(booking(BookingStatus.CONFIRMED, "PENDING", "2000000", null))).isEqualByComparingTo("0");
    }

    @Test
    void refundMustBeWholeNumberWithinPaidAmount() {
        BigDecimal paid = new BigDecimal("3000000");
        assertThat(PartnerBookingService.validateRefund(new BigDecimal("0"), paid)).isEqualByComparingTo("0");
        assertThat(PartnerBookingService.validateRefund(new BigDecimal("1500000"), paid)).isEqualByComparingTo("1500000");
        assertThat(PartnerBookingService.validateRefund(new BigDecimal("3000000"), paid)).isEqualByComparingTo("3000000");

        assertThatThrownBy(() -> PartnerBookingService.validateRefund(null, paid)).isInstanceOf(BadRequestException.class).hasMessageContaining("nhập số tiền hoàn");
        assertThatThrownBy(() -> PartnerBookingService.validateRefund(new BigDecimal("-1"), paid)).hasMessageContaining("số nguyên");
        assertThatThrownBy(() -> PartnerBookingService.validateRefund(new BigDecimal("1000.5"), paid)).hasMessageContaining("số nguyên");
        assertThatThrownBy(() -> PartnerBookingService.validateRefund(new BigDecimal("3000001"), paid)).hasMessageContaining("không vượt quá");
        // Chưa có tiền nào để hoàn
        assertThatThrownBy(() -> PartnerBookingService.validateRefund(new BigDecimal("1"), BigDecimal.ZERO)).hasMessageContaining("không vượt quá");
    }
}
