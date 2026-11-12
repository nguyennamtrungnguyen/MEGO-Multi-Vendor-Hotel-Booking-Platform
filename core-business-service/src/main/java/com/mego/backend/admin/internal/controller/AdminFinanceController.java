package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminPayoutDto;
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

    /** Đối soát theo đối tác: period = today | 7days | month | quarter | all. */
    @GetMapping("/settlements")
    public ResponseEntity<List<SettlementPartnerDto>> getSettlements(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(financeService.getSettlementPartners(period, location, search));
    }

    /** Chi trả mọi lệnh rút đang chờ của đối tác {@code p-{partnerProfileId}} (nút "Duyệt chi"). */
    @PostMapping("/settlements/{id}/approve")
    public ResponseEntity<SettlementPartnerDto> approvePayout(
            @PathVariable String id,
            @RequestBody(required = false) PayoutApprovalRequest request,
            @AuthenticationPrincipal Object principal) {
        return ResponseEntity.ok(financeService.approvePayout(id, request, adminOf(principal)));
    }

    /** Lệnh rút tiền của mọi đối tác; status = PENDING | APPROVED | PAID | REJECTED | ALL. */
    @GetMapping("/payouts")
    public ResponseEntity<List<AdminPayoutDto>> listPayouts(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(financeService.listPayouts(status));
    }

    @PostMapping("/payouts/{id}/approve")
    public ResponseEntity<AdminPayoutDto> approve(@PathVariable Long id, @AuthenticationPrincipal Object principal) {
        return ResponseEntity.ok(financeService.approve(id, adminOf(principal)));
    }

    /** body: { referenceCode } – mã tham chiếu chuyển khoản, bắt buộc. */
    @PostMapping("/payouts/{id}/pay")
    public ResponseEntity<AdminPayoutDto> pay(@PathVariable Long id,
                                              @RequestBody(required = false) PayoutApprovalRequest request,
                                              @AuthenticationPrincipal Object principal) {
        return ResponseEntity.ok(financeService.markPaid(id, request, adminOf(principal)));
    }

    /** body: { reason } – bắt buộc; tiền trả lại số dư khả dụng của đối tác. */
    @PostMapping("/payouts/{id}/reject")
    public ResponseEntity<AdminPayoutDto> reject(@PathVariable Long id,
                                                 @RequestBody(required = false) PayoutApprovalRequest request,
                                                 @AuthenticationPrincipal Object principal) {
        return ResponseEntity.ok(financeService.reject(id, request, adminOf(principal)));
    }

    private static String adminOf(Object principal) {
        return principal != null ? principal.toString() : "admin@mego.vn";
    }
}
