package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminRoleDto;
import com.mego.backend.admin.internal.dto.RolePermissionModuleDto;
import com.mego.backend.admin.internal.dto.UpdateRolePermissionsRequest;
import com.mego.backend.admin.internal.service.AdminRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/roles")
@RequiredArgsConstructor
public class AdminRoleController {

    private final AdminRoleService roleService;

    @GetMapping
    public ResponseEntity<List<AdminRoleDto>> getAllRoles() {
        return ResponseEntity.ok(roleService.getAllRoles());
    }

    @GetMapping("/{roleId}/permissions")
    public ResponseEntity<List<RolePermissionModuleDto>> getPermissions(@PathVariable String roleId) {
        return ResponseEntity.ok(roleService.getPermissionsByRoleId(roleId));
    }

    @PutMapping("/{roleId}/permissions")
    public ResponseEntity<List<RolePermissionModuleDto>> updatePermissions(
            @PathVariable String roleId,
            @RequestBody UpdateRolePermissionsRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(roleService.updatePermissions(roleId, request, adminEmail));
    }
}

