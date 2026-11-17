package com.mego.backend.booking;

import java.math.BigDecimal;

/**
 * Quyết định của khách sạn về một đơn: xác nhận / từ chối thanh toán, duyệt / từ chối yêu cầu hủy.
 * Phát đồng bộ trong giao dịch của phía đối tác; phía khách hàng nghe để thông báo và hoàn điểm,
 * nhờ vậy module partner không phải phụ thuộc module customer.
 */
public record BookingDecisionEvent(Long bookingId, String bookingCode, Long userId, Type type, BigDecimal amount, String note) {

    public enum Type {
        PAYMENT_CONFIRMED, PAYMENT_REJECTED, CANCELLATION_APPROVED, CANCELLATION_REJECTED
    }
}
