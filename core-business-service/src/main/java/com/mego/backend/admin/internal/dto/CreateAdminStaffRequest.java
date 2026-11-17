package com.mego.backend.admin.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateAdminStaffRequest {
    private String fullName;
    private String email;
    private String phone;
    private String password;
    /** ADMIN hoặc PARTNER_STAFF */
    private String systemRole;
    /** Mã vai trò RBAC (SUPER_ADMIN, CONTENT_MOD, FINANCE_ADMIN, CUSTOMER_SUPPORT, HOTEL_ONBOARDING, RISK_ANALYST) */
    private String rbacRoleCode;
    /** Phòng ban / Khu vực phụ trách */
    private String department;
}
