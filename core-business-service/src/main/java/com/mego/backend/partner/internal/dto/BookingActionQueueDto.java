package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingActionQueueDto {
    private List<BookingDto> pendingCancellations;
    private List<BookingDto> awaitingPayments;
    private List<BookingDto> overdueArrivals;
    private List<BookingDto> resolved;
}

