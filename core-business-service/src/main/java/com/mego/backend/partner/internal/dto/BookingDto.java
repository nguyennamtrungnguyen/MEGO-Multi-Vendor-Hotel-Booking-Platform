package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingDto {
    private Long id;
    private String code;
    private Long hotelId;
    private Long roomTypeId;
    private String roomTypeName;
    private int roomCount;
    private String guestName;
    private String guestPhone;
    private String guestEmail;
    private String memberTier;
    private int adults;
    private int children;
    private String checkIn;
    private String checkOut;
    private int nights;
    private String channel;
    private String status;
    private String paymentMethod;
    private String paymentStatus;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private boolean hasPendingCancellation;
    private boolean overdueArrival;
    private String createdAt;

    // Detailed fields
    private Long roomId;
    private String roomNumber;
    private BigDecimal roomAmount;
    private BigDecimal discountAmount;
    private String voucherCode;
    private String specialRequest;
    private List<String> requestTags;
    private String requestReply;
    private List<SurchargeDto> surcharges;
    private CancellationDto cancellation;
    private String checkedInAt;
    private String checkedOutAt;
    private String noShowAt;
    private String expectedArrival;
    private List<BookingEventDto> history;
    /** Ảnh giao dịch khách tải lên (null nếu chưa có), thời điểm tải và lý do từ chối thanh toán. */
    private String paymentProofUrl;
    private String paymentProofAt;
    private String paymentNote;
}

