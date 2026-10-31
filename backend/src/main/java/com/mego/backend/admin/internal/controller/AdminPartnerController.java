package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminPartnerDto;
import com.mego.backend.admin.internal.dto.PartnerVerificationActionRequest;
import com.mego.backend.admin.internal.service.AdminPartnerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/partners")
@RequiredArgsConstructor
public class AdminPartnerController {

    private final AdminPartnerService partnerService;

    @GetMapping
    public ResponseEntity<List<AdminPartnerDto>> getVerificationPartners() {
        return ResponseEntity.ok(partnerService.getVerificationPartners());
    }

    @PostMapping("/{id}/verify")
    public ResponseEntity<AdminPartnerDto> verifyPartner(
            @PathVariable String id,
            @RequestBody PartnerVerificationActionRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(partnerService.verifyPartner(id, request, adminEmail));
    }
}

