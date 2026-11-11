package com.mego.backend.partner.internal.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Quyền của nhân viên đối tác (bảng {@code partner_staff_permissions}). Chủ cơ sở luôn có mọi quyền.
 * Khớp {@code PartnerPermission} ở {@code frontend/src/modules/partner/types/backend.types.ts}.
 */
public enum PartnerPermission {
    BOOKING_VIEW("Xem danh sách đặt phòng"),
    BOOKING_CHECKIN_CHECKOUT("Nhận phòng / Trả phòng"),
    BOOKING_GUEST_NOTES("Ghi chú yêu cầu của khách"),
    BOOKING_SURCHARGE("Thêm phụ thu dịch vụ"),
    BOOKING_CANCEL_NOSHOW("Hủy đơn & đánh dấu No-show", "DUTY_MANAGER"),
    RATE_VIEW("Xem lịch giá & tồn kho"),
    RATE_EDIT("Chỉnh giá phòng"),
    INVENTORY_STOP_SELL("Đóng/mở bán & tồn kho"),
    PROMOTION_MANAGE("Quản lý khuyến mãi"),
    FINANCE_REPORT_VIEW("Xem báo cáo doanh thu", "ACCOUNTANT", "DUTY_MANAGER"),
    /** Chỉ chủ cơ sở – không cấp cho nhân viên. */
    FINANCE_PAYOUT("Yêu cầu rút tiền", new String[0]),
    FINANCE_INVOICE("Xuất hóa đơn VAT", "ACCOUNTANT"),
    REVIEW_VIEW("Xem đánh giá của khách"),
    REVIEW_REPLY("Phản hồi đánh giá"),
    REVIEW_REPORT("Báo cáo đánh giá vi phạm"),
    HOTEL_INFO_EDIT("Sửa thông tin khách sạn");

    private final String label;
    /**
     * Tên vai trò được nhận quyền: null = mọi vai trò; rỗng = không vai trò nào (chỉ chủ cơ sở).
     * Lưu dạng chuỗi để tránh vòng khởi tạo enum với {@link StaffPosition}.
     */
    private final String[] allowedPositions;

    PartnerPermission(String label) {
        this.label = label;
        this.allowedPositions = null;
    }

    PartnerPermission(String label, String... allowedPositions) {
        this.label = label;
        this.allowedPositions = allowedPositions;
    }

    public String label() {
        return label;
    }

    public boolean allowedFor(StaffPosition position) {
        if (allowedPositions == null) return true;
        for (String p : allowedPositions) {
            if (position != null && p.equals(position.name())) return true;
        }
        return false;
    }

    public static PartnerPermission parse(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static Set<PartnerPermission> none() {
        return EnumSet.noneOf(PartnerPermission.class);
    }
}
