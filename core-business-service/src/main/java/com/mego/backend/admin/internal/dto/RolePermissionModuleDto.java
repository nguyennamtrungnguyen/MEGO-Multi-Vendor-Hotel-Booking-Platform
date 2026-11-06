package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RolePermissionModuleDto {
    private String id;
    private String moduleCode;
    private String moduleName;
    private String subtitle;
    private String badgeText;
    private String badgeType; // info, warning, danger
    private List<PermissionItemDto> permissions;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PermissionItemDto {
        private String id;
        private String code;
        private String name;
        private String description;
        private boolean checked;
        private boolean isHighPrivilege;
    }
}

