package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminHotelDto {
    private String id;
    private String code;
    private String name;
    private int starRating;
    private String category;
    private String address;
    private String partnerName;
    private String partnerPhone;
    private int roomTypesCount;
    private int totalKeys;
    private String status; // live, pending_review, suspended
    private String statusLabel;
    private String statusBadgeColor;
    private String description;
    private String heroImage;
    private String foyerImage;
    private String roomImage;
}

