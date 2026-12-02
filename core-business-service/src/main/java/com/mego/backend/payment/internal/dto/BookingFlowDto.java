package com.mego.backend.payment.internal.dto;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingFlowDto {
    private Long id;
    private String bookingCode;
    private String status;
    private String paymentStatus;
    private String paymentMethod;
    private String hotelId;
    private String hotelName;
    private String hotelAddress;
    private String hotelImageUrl;
    private String roomTypeId;
    private String roomName;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private int nights;
    private int rooms;
    private int adults;
    private int children;
    private Long roomPrice;
    private Long discountedSubtotal;
    private Long serviceFee;
    private Long taxAmount;
    private Long discountAmount;
    private Long totalAmount;
    private java.math.BigDecimal serviceFeeRate;
    private java.math.BigDecimal taxRate;
    private Long giaPhong;
    private Long tienGiam;
    private Long giaSauGiam;
    private Long phiDichVu;
    private Long thueVAT;
    private Long tongThanhToan;
    private String promoCode;
    private String cancellationPolicy;
    private LocalDateTime holdExpiresAt;
    private LocalDateTime claimedAt;
    private LocalDateTime partnerRespondBy;
    private LocalDateTime confirmedAt;
    private String rejectedReason;
    private String cancelReason;
    private Long refundAmount;
    private LocalDateTime createdAt;
}
