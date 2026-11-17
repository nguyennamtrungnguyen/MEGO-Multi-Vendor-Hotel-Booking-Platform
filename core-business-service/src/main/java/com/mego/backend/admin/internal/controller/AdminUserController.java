package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminUserDto;
import com.mego.backend.admin.internal.dto.CreateAdminStaffRequest;
import com.mego.backend.admin.internal.dto.SuspendUserRequest;
import com.mego.backend.admin.internal.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public ResponseEntity<List<AdminUserDto>> getAllUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(adminUserService.getAllUsers(role, status, search));
    }

    @PostMapping
    public ResponseEntity<AdminUserDto> createStaffUser(
            @RequestBody CreateAdminStaffRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(adminUserService.createStaffUser(request, adminEmail));
    }

    @PostMapping("/{id}/suspend")
    public ResponseEntity<AdminUserDto> suspendUser(
            @PathVariable Long id,
            @RequestBody SuspendUserRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(adminUserService.suspendUser(id, request, adminEmail));
    }

    @PostMapping("/{id}/unsuspend")
    public ResponseEntity<AdminUserDto> unsuspendUser(
            @PathVariable Long id,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(adminUserService.unsuspendUser(id, adminEmail));
    }
}

