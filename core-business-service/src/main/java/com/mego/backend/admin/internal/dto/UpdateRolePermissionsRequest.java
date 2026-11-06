package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateRolePermissionsRequest {
    private List<String> permissions;
    private List<RolePermissionModuleDto> modules;
}
