package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.PayoutApprovalRequest;
import com.mego.backend.admin.internal.dto.SettlementPartnerDto;
import com.mego.backend.admin.internal.service.AdminFinanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/finance")
@RequiredArgsConstructor
public class AdminFinanceController {

    private final AdminFinanceService financeService;

    @GetMapping("/settlements")
    public ResponseEntity<List<SettlementPartnerDto>> getSettlements(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(financeService.getSettlementPartners(period, location, search));
    }

    @PostMapping("/settlements/{id}/approve")
    public ResponseEntity<SettlementPartnerDto> approvePayout(
            @PathVariable String id,
            @RequestBody PayoutApprovalRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(financeService.approvePayout(id, request, adminEmail));
    }
}

