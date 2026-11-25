package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Một khoản MeGo phải hoàn cho khách sau khi khách sạn duyệt hủy đơn đã thanh toán. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminRefundDto {
    private Long bookingId;
    private String bookingCode;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String hotelName;
    private String paymentMethod;
    /** Khách đã thanh toán cho MeGo. */
    private BigDecimal paidAmount;
    /** Số tiền MeGo phải hoàn cho khách (khách sạn nhập khi duyệt hủy). */
    private BigDecimal refundAmount;
    /** Phần khách sạn giữ lại (phí hủy) = đã trả − hoàn. */
    private BigDecimal retainedAmount;
    /** PENDING = chờ MeGo hoàn; DONE = đã hoàn. */
    private String status;
    private String cancellationReason;
    private String hotelNote;
    /** Thông tin nhận hoàn tiền (nếu khách/đơn cung cấp). */
    private String bankName;
    private String accountNo;
    private String accountName;
    /** Ngày khách sạn duyệt hủy (bắt đầu cần hoàn). */
    private LocalDateTime approvedAt;
    private LocalDateTime completedAt;
    private String referenceCode;
}
