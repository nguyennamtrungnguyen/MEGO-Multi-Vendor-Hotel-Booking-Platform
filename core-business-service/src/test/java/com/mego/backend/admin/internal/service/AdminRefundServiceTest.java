package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminRefundDto;
import com.mego.backend.booking.internal.entity.Booking;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Hàng đợi hoàn tiền của admin: số tiền, phần giữ lại, hoàn đủ hay một phần. */
class AdminRefundServiceTest {

    private static Booking booking(String paymentStatus, String total, String paid, String refund) {
        Booking b = Booking.builder()
                .bookingCode("MG1")
                .contactName("Nguyễn Văn A")
                .paymentStatus(paymentStatus)
                .total(new BigDecimal(total))
                .paidAmount(paid == null ? null : new BigDecimal(paid))
                .cancellationRefund(refund == null ? null : new BigDecimal(refund))
                .build();
        b.setId(7L);
        return b;
    }

    @Test
    void fullRefundMeansRefundCoversEverythingPaid() {
        assertThat(AdminRefundService.isFullRefund(new BigDecimal("3000000"), new BigDecimal("3000000"))).isTrue();
        assertThat(AdminRefundService.isFullRefund(new BigDecimal("1000000"), new BigDecimal("3000000"))).isFalse();
        // chưa có số đã trả thì không coi là hoàn đủ
        assertThat(AdminRefundService.isFullRefund(new BigDecimal("1"), BigDecimal.ZERO)).isFalse();
    }

    @Test
    void paidFallsBackToTotalWhenPaidAmountMissing() {
        assertThat(AdminRefundService.paidOf(booking("REFUNDING", "2500000", null, "1000000"))).isEqualByComparingTo("2500000");
        assertThat(AdminRefundService.paidOf(booking("REFUNDING", "2500000", "2400000", "1000000"))).isEqualByComparingTo("2400000");
    }

    @Test
    void pendingRowShowsRefundRetainedAndNoCompletion() {
        AdminRefundDto dto = AdminRefundService.toDto(booking("REFUNDING", "3000000", "3000000", "1000000"));

        assertThat(dto.getStatus()).isEqualTo("PENDING");
        assertThat(dto.getRefundAmount()).isEqualByComparingTo("1000000");
        assertThat(dto.getRetainedAmount()).isEqualByComparingTo("2000000"); // khách sạn giữ lại = đã trả − hoàn
        assertThat(dto.getCompletedAt()).isNull();
        assertThat(dto.getReferenceCode()).isNull();
    }

    @Test
    void doneRowCarriesReferenceAndCompletionTime() {
        Booking b = booking("PARTIALLY_REFUNDED", "3000000", "3000000", "1000000");
        b.setRefundReference("FT26112400123");
        b.setRefundCompletedAt(LocalDateTime.of(2026, 11, 24, 9, 30));

        AdminRefundDto dto = AdminRefundService.toDto(b);

        assertThat(dto.getStatus()).isEqualTo("DONE");
        assertThat(dto.getReferenceCode()).isEqualTo("FT26112400123");
        assertThat(dto.getCompletedAt()).isEqualTo(LocalDateTime.of(2026, 11, 24, 9, 30));
    }
}
