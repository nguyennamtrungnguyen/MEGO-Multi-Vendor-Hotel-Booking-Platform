package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportContactDto {
    private String hotline;
    private String email;
    private AccountManagerInfo accountManager;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AccountManagerInfo {
        private String name;
        private String phone;
        private String workingHours;
        private boolean online;
    }
}

