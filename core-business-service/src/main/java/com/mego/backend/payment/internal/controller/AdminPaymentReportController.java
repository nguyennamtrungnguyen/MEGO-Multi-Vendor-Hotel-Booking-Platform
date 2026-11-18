package com.mego.backend.payment.internal.controller;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.domain.PaymentReportStatus;
import com.mego.backend.payment.internal.dto.*;
import com.mego.backend.payment.internal.service.AdminPaymentReportService;
import com.mego.backend.payment.internal.service.BookingPaymentFlowService;
import com.mego.backend.payment.internal.service.UnifiedNotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminPaymentReportController {

    private final AdminPaymentReportService adminPaymentReportService;
    private final UnifiedNotificationService notificationService;
    private final BookingPaymentFlowService bookingPaymentFlowService;

    @GetMapping("/payment-reports")
    public ResponseEntity<List<PaymentReportDto>> listReports(
            @RequestParam(required = false) PaymentReportStatus status,
            @RequestParam(required = false) Long hotelId) {
        return ResponseEntity.ok(adminPaymentReportService.listReports(status, hotelId));
    }

    @GetMapping("/payment-reports/{id}")
    public ResponseEntity<PaymentReportDto> getReportDetail(@PathVariable Long id) {
        return ResponseEntity.ok(adminPaymentReportService.getReportDetail(id));
    }

    @PostMapping("/payment-reports/{id}/notes")
    public ResponseEntity<PaymentReportNoteDto> addNote(
            @PathVariable Long id,
            @Valid @RequestBody AddReportNoteRequest request) {
        return ResponseEntity.ok(adminPaymentReportService.addNote(id, request.getNote()));
    }

    @PostMapping("/payment-reports/{id}/in-progress")
    public ResponseEntity<PaymentReportDto> markInProgress(@PathVariable Long id) {
        return ResponseEntity.ok(adminPaymentReportService.markInProgress(id));
    }

    @PostMapping("/payment-reports/{id}/resolve")
    public ResponseEntity<PaymentReportDto> resolveReport(
            @PathVariable Long id,
            @Valid @RequestBody ResolvePaymentReportRequest request) {
        return ResponseEntity.ok(adminPaymentReportService.resolveReport(id, request.getResolution(), request.getConclusion()));
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<NotificationDto>> getNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        User admin = bookingPaymentFlowService.getCurrentUser();
        return ResponseEntity.ok(notificationService.list(NotificationRole.ADMIN, admin.getId(), unreadOnly));
    }

    @GetMapping("/notifications/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount() {
        User admin = bookingPaymentFlowService.getCurrentUser();
        return ResponseEntity.ok(Map.of("unreadCount", notificationService.unreadCount(NotificationRole.ADMIN, admin.getId())));
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<NotificationDto> markRead(@PathVariable Long id) {
        User admin = bookingPaymentFlowService.getCurrentUser();
        return ResponseEntity.ok(notificationService.markRead(id, NotificationRole.ADMIN, admin.getId()));
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<Map<String, Integer>> markAllRead() {
        User admin = bookingPaymentFlowService.getCurrentUser();
        int updated = notificationService.markAllRead(NotificationRole.ADMIN, admin.getId());
        return ResponseEntity.ok(Map.of("updated", updated));
    }
}
