package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedPaymentMethodDto {
    private String id;
    private String brand;
    private String last4;
    private String holderName;
    private String expiry;
    private boolean isDefault;
    private String pendingBookingId;
}

