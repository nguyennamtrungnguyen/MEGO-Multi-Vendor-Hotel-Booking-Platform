package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoyaltyDto {
    private int points;
    private String tier;
    private int nextTierPoints;
    private List<TierBenefitDto> tierBenefits;
    private List<PointHistoryDto> pointHistory;
    private List<RewardVoucherDto> vouchers;
    private List<MyVoucherDto> myVouchers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TierBenefitDto {
        private String tier;
        private String name;
        private int minPoints;
        private List<String> benefits;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PointHistoryDto {
        private String id;
        private String date;
        private String reason;
        private int points;
        private String bookingCode;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RewardVoucherDto {
        private String id;
        private String name;
        private String condition;
        private int points;
        private String expiresAt;
        private BigDecimal discount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MyVoucherDto {
        private String code;
        private String name;
        private String expiresAt;
        private String status;
    }
}

