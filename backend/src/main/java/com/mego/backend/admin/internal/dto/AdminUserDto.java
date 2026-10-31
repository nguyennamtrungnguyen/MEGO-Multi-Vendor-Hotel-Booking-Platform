package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminUserDto {
    private String id;
    private String userCode;
    private String fullName;
    private String email;
    private String phone;
    private String avatar;
    private String location;
    private String vipTier;
    private String role; // customer, partner, admin
    private String roleDetail;
    private String status; // active, suspended, pending_verification
    private SuspensionInfo suspensionInfo;
    private int totalBookings;
    private double totalSpent;
    private String joinedDate;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SuspensionInfo {
        private String reason;
        private String note;
        private String duration; // 7_days, 30_days, permanent
        private String suspendedAt;
        private String suspendedBy;
    }
}

