package com.mego.backend.booking.internal.domain;

/**
 * Trạng thái đơn đặt phòng trong MeGo.
 * Giữ các giá trị cũ và bổ sung luồng thanh toán chuyển khoản có đối tác xác nhận & khiếu nại.
 */
public enum BookingStatus {
    PENDING_PAYMENT,
    AWAITING_PARTNER_CONFIRM,
    CONFIRMED,
    REJECTED,
    PAYMENT_DISPUTED,
    CHECKED_IN,
    COMPLETED,
    CANCELLED,
    NO_SHOW
}
