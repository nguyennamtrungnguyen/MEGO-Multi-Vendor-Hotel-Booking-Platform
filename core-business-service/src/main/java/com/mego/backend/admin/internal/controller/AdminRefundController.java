package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminRefundDto;
import com.mego.backend.admin.internal.dto.RefundCompleteRequest;
import com.mego.backend.admin.internal.service.AdminRefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Hàng đợi hoàn tiền cho khách (MeGo giữ tiền nên MeGo hoàn). */
@RestController
@RequestMapping("/api/admin/refunds")
@RequiredArgsConstructor
public class AdminRefundController {

    private final AdminRefundService refundService;

    /** status = PENDING (mặc định) | DONE | ALL. */
    @GetMapping
    public ResponseEntity<List<AdminRefundDto>> list(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(refundService.list(status));
    }

    /** Đánh dấu MeGo đã hoàn tiền cho khách; body { referenceCode } bắt buộc. */
    @PostMapping("/{bookingId}/complete")
    public ResponseEntity<AdminRefundDto> complete(@PathVariable Long bookingId,
                                                   @RequestBody(required = false) RefundCompleteRequest request,
                                                   @AuthenticationPrincipal Object principal) {
        String admin = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(refundService.complete(bookingId, request != null ? request.getReferenceCode() : null, admin));
    }
}
