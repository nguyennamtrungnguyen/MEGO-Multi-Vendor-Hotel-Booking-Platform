package com.mego.backend.partner.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Part "application" của POST /api/partner/applications (multipart).
 * Khớp {@code OnboardingForm} ở frontend ({@code frontend/src/modules/partner/types/partner.types.ts}).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingRequest {
    private String representativeName;
    private String phone;
    private String email;
    private String password;
    private String propertyName;
    private String starRating;
    private String hotelCategory;
    private String address;
    /** Frontend gửi chuỗi số */
    private String totalRooms;
    private String bankCode;
    private String accountNumber;
    private String accountHolder;
    private String bankBranch;
    private String payoutCycle;
    private boolean acceptedTerms;
}
