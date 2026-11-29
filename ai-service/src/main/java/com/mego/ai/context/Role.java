package com.mego.ai.context;

import java.util.Locale;

/**
 * Định nghĩa 3 Role chuẩn cho hệ thống Trợ lý AI MeGo.
 */
public enum Role {
    CUSTOMER,
    PARTNER,
    ADMIN;

    public static Role fromHeader(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return CUSTOMER;
        }
        String cleaned = rawRole.trim().toUpperCase(Locale.ROOT);
        if (cleaned.startsWith("ROLE_")) {
            cleaned = cleaned.substring(5);
        }
        if ("PARTNER".equals(cleaned) || "PARTNER_STAFF".equals(cleaned)) {
            return PARTNER;
        }
        if ("ADMIN".equals(cleaned)) {
            return ADMIN;
        }
        return CUSTOMER;
    }
}
