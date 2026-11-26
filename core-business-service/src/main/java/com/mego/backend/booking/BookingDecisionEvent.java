package com.mego.backend.booking;

import java.math.BigDecimal;

/**
 * Quyết định về yêu cầu hủy của một đơn: khách sạn duyệt (kèm số tiền hoàn) / từ chối; admin xác nhận MeGo đã hoàn tiền.
 * Phát đồng bộ trong giao dịch của phía đối tác; phía khách hàng nghe để thông báo và hoàn điểm,
 * nhờ vậy module partner không phải phụ thuộc module customer.
 */
public record BookingDecisionEvent(Long bookingId, String bookingCode, Long userId, Type type, BigDecimal amount, String note) {

    public enum Type {
        CANCELLATION_APPROVED, CANCELLATION_REJECTED, REFUND_COMPLETED,
        /** Khách sạn nhận phòng cho khách (note = số phòng). */
        CHECKED_IN,
        /** Khách sạn xác nhận khách đã trả phòng. */
        CHECKED_OUT
    }
}
