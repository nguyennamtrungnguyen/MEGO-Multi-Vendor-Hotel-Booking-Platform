package com.mego.backend.partner.internal.domain;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.mego.backend.partner.internal.domain.PartnerPermission.*;

/**
 * Vai trò nhân viên đối tác. Khớp {@code StaffPosition} và {@code POSITION_TEMPLATES} ở frontend
 * ({@code frontend/src/modules/partner/components/staff/permissionCatalog.ts}).
 */
public enum StaffPosition {
    FRONT_DESK("Lễ tân",
            BOOKING_VIEW, BOOKING_CHECKIN_CHECKOUT, BOOKING_GUEST_NOTES, BOOKING_SURCHARGE, RATE_VIEW, REVIEW_VIEW),
    DUTY_MANAGER("Quản lý ca",
            BOOKING_VIEW, BOOKING_CHECKIN_CHECKOUT, BOOKING_GUEST_NOTES, BOOKING_SURCHARGE, BOOKING_CANCEL_NOSHOW,
            RATE_VIEW, RATE_EDIT, INVENTORY_STOP_SELL, FINANCE_REPORT_VIEW, REVIEW_VIEW, REVIEW_REPLY, REVIEW_REPORT),
    ACCOUNTANT("Kế toán",
            BOOKING_VIEW, RATE_VIEW, FINANCE_REPORT_VIEW, FINANCE_INVOICE),
    HOUSEKEEPING("Buồng phòng",
            BOOKING_VIEW, BOOKING_GUEST_NOTES);

    private final String label;
    private final List<PartnerPermission> template;

    StaffPosition(String label, PartnerPermission... template) {
        this.label = label;
        this.template = List.of(template);
    }

    public String label() {
        return label;
    }

    /** Bộ quyền mặc định khi tạo nhân viên mà không gửi danh sách quyền. */
    public List<PartnerPermission> template() {
        return template;
    }

    /** Các quyền vai trò này được phép nhận. */
    public Set<PartnerPermission> allowed() {
        Set<PartnerPermission> set = EnumSet.noneOf(PartnerPermission.class);
        for (PartnerPermission p : PartnerPermission.values()) {
            if (p.allowedFor(this)) set.add(p);
        }
        return set;
    }

    /** Chuỗi gửi lên → enum; null / rỗng / sai → null. */
    public static StaffPosition parse(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
