package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminHotelStatusRequest {
    private String status; // live, pending_review, suspended
    private String reason;
}

