package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminDashboardDto {
    private List<KpiMetricDto> metrics;
    private List<GmvTrendDto> monthlyTrend;
    private List<RegionalDistributionDto> regionalDistribution;
    private List<SecurityAlertDto> securityAlerts;
    private List<PartnerVerificationDto> pendingVerifications;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class KpiMetricDto {
        private String id;
        private String title;
        private String value;
        private String subValue;
        private String change;
        private boolean isPositive;
        private String badgeText;
        private String badgeType;
        private String icon;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class GmvTrendDto {
        private String month;
        private double gmv;
        private double commission;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RegionalDistributionDto {
        private String city;
        private double revenue;
        private int percentage;
        private String color;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SecurityAlertDto {
        private String id;
        private String type;
        private String title;
        private String description;
        private String timeAgo;
        private String badgeText;
        private String badgeType;
        private String actionText;
        private String actionType;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PartnerVerificationDto {
        private String id;
        private String code;
        private String name;
        private String category;
        private String region;
        private String legalStatus;
        private String legalStatusLabel;
        private String submittedAt;
        private int roomCount;
        private String contactPerson;
        private String phone;
    }
}

