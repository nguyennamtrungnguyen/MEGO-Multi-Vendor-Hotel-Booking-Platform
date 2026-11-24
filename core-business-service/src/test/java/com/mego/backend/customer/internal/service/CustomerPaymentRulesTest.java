package com.mego.backend.customer.internal.service;

import com.mego.backend.booking.internal.entity.Booking;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Khi nào khách hủy phải qua khách sạn; thanh toán tại khách sạn không còn được hỗ trợ. */
class CustomerPaymentRulesTest {

    private static Booking withPayment(String paymentStatus) {
        return Booking.builder().paymentStatus(paymentStatus).build();
    }

    @Test
    void paidOrdersNeedHotelApprovalToCancel() {
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("PAID"))).isTrue();
    }

    @Test
    void unpaidOrdersCancelImmediately() {
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("UNPAID"))).isFalse();
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("PENDING"))).isFalse();
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment(null))).isFalse();
    }

    @Test
    void payAtHotelIsRecognizedSoItCanBeRefused() {
        assertThat(CustomerService.isPayAtHotelMethod("thanh toán tại khách sạn")).isTrue();
        assertThat(CustomerService.isPayAtHotelMethod("pay_at_hotel")).isTrue();
        // "chuyển khoản" chứa "kh": không được nhầm thành trả tại khách sạn
        assertThat(CustomerService.isPayAtHotelMethod("chuyển khoản ngân hàng")).isFalse();
        assertThat(CustomerService.isPayAtHotelMethod("thẻ quốc tế")).isFalse();
        assertThat(CustomerService.isPayAtHotelMethod(null)).isFalse();
    }
}
