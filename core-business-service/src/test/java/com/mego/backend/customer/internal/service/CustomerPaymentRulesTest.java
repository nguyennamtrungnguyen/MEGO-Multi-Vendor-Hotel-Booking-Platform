package com.mego.backend.customer.internal.service;

import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.shared.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Khi nào khách hủy phải qua khách sạn, và ảnh giao dịch hợp lệ. */
class CustomerPaymentRulesTest {

    private static Booking withPayment(String paymentStatus) {
        return Booking.builder().paymentStatus(paymentStatus).build();
    }

    @Test
    void paidOrAwaitingOrdersNeedHotelApprovalToCancel() {
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("PAID"))).isTrue();
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("AWAITING_CONFIRMATION"))).isTrue();
    }

    @Test
    void unpaidOrPayAtHotelOrdersCancelImmediately() {
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("UNPAID"))).isFalse();
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("PENDING"))).isFalse();   // trả tại khách sạn
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment("REJECTED"))).isFalse();  // khách sạn từ chối, chưa có tiền
        assertThat(CustomerService.needsHotelApprovalToCancel(withPayment(null))).isFalse();
    }

    @Test
    void proofUrlMustBeUploadedPathOrHttp() {
        assertThat(CustomerService.validateProofUrl(" /uploads/abc.png ")).isEqualTo("/uploads/abc.png");
        assertThat(CustomerService.validateProofUrl("https://cdn.example.com/a.jpg")).isEqualTo("https://cdn.example.com/a.jpg");
        assertThatThrownBy(() -> CustomerService.validateProofUrl("")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> CustomerService.validateProofUrl(null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> CustomerService.validateProofUrl("javascript:alert(1)")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> CustomerService.validateProofUrl("/etc/passwd")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> CustomerService.validateProofUrl("/uploads/" + "a".repeat(1000))).isInstanceOf(BadRequestException.class);
    }
}
