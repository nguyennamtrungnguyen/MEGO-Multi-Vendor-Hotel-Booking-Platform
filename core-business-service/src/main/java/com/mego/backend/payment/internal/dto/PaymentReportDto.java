package com.mego.backend.payment.internal.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentReportDto {
    private Long id;
    private Long bookingId;
    private String bookingCode;
    private Long hotelId;
    private String hotelName;
    private Long customerId;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String bookingStatus;
    private String paymentStatus;
    private Long amount;
    private String description;
    private String evidenceUrl;
    private String status;
    private String resolution;
    private String conclusion;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
    private Long resolvedBy;
    private List<PaymentReportNoteDto> notes;
}
