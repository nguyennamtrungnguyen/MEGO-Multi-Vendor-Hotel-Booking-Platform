package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerBookingDto {
    private String id;
    private String bookingCode;
    private String status;
    private String createdAt;
    private String checkIn;
    private String checkOut;
    private int numberOfNights;
    private int numberOfRooms;
    private int numberOfGuests;
    private String hotelId;
    private String hotelName;
    private String hotelAddress;
    private String hotelImageUrl;
    private String roomName;
    private BigDecimal pricePerNight;
    private BigDecimal subtotal;
    private BigDecimal discountedSubtotal;
    private BigDecimal serviceFee;
    private BigDecimal taxes;
    private BigDecimal discount;
    private BigDecimal promotionDiscount;
    private BigDecimal pointsDiscount;
    private BigDecimal total;
    private BigDecimal serviceFeeRate;
    private BigDecimal taxRate;
    private BigDecimal giaPhong;
    private BigDecimal tienGiam;
    private BigDecimal giaSauGiam;
    private BigDecimal phiDichVu;
    private BigDecimal thueVAT;
    private BigDecimal tongThanhToan;
    private String paymentMethod;
    private String paymentStatus;
    private String cancellationPolicy;
    private String holdUntil;
    private boolean reviewed;
    private String contactName;
    private String contactEmail;
    private String contactPhone;
    private String guestName;
    private String specialRequest;
    private boolean payAtHotel;
    /** Ảnh giao dịch khách đã tải (null nếu chưa có) và lý do khách sạn từ chối thanh toán. */
    private String paymentProofUrl;
    private String paymentProofAt;
    private String paymentNote;
    /** Yêu cầu hủy: PENDING (chờ khách sạn), APPROVED, REJECTED; null nếu chưa yêu cầu. */
    private String cancellationStatus;
    private String cancellationReason;
    private String cancellationRequestedAt;
    private java.math.BigDecimal cancellationRefund;
    private String cancellationNote;
    /** Mã tham chiếu + thời điểm MeGo đã hoàn tiền cho khách (null khi chưa hoàn xong). */
    private String refundReference;
    private String refundCompletedAt;
}

