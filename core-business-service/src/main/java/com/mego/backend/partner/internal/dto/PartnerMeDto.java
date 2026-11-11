package com.mego.backend.partner.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** {@code GET /api/partner/me}: vai trò và quyền của người đang đăng nhập (để frontend ẩn menu theo quyền). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerMeDto {
    private Long userId;
    private String email;
    private String fullName;
    /** PARTNER | PARTNER_STAFF */
    private String role;
    /** true = chủ cơ sở (có mọi quyền) */
    private boolean owner;
    private Long partnerProfileId;
    private String businessName;
    private String approvalStatus;
    /** Nhân viên được gán một khách sạn; null = mọi khách sạn của đối tác */
    private Long hotelId;
    private String position;
    private List<String> permissions;
}
