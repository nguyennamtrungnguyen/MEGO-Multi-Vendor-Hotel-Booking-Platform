package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SettlementPartnerDto {
    private String id;
    private String code;
    private String name;
    private String hotelCode;
    private String location;
    private int orderCount;
    private double totalGmv;
    private double commissionRate;
    private double commissionAmount;
    private double netPayout;
    private String status; // paid, pending_w4, reconciling
    private String statusLabel;
}

