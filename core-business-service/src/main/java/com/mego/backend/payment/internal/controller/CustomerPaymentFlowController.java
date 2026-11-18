package com.mego.backend.payment.internal.controller;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.dto.*;
import com.mego.backend.payment.internal.service.BookingPaymentFlowService;
import com.mego.backend.payment.internal.service.UnifiedNotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer")
@RequiredArgsConstructor
public class CustomerPaymentFlowController {

    private final BookingPaymentFlowService bookingPaymentFlowService;
    private final UnifiedNotificationService notificationService;

    @PostMapping("/bookings/bank-transfer")
    public ResponseEntity<BookingFlowDto> createBankTransferBooking(
            @Valid @RequestBody CreateBankTransferBookingRequest request) {
        return ResponseEntity.ok(bookingPaymentFlowService.createBankTransferBooking(request));
    }

    @GetMapping("/bookings/{id}/payment-info")
    public ResponseEntity<PaymentInfoDto> getPaymentInfo(@PathVariable Long id) {
        return ResponseEntity.ok(bookingPaymentFlowService.getPaymentInfo(id));
    }

    @GetMapping("/bookings/{id}/payment-state")
    public ResponseEntity<PaymentStateDto> getPaymentState(@PathVariable Long id) {
        return ResponseEntity.ok(bookingPaymentFlowService.getPaymentState(id));
    }

    @PostMapping("/bookings/{id}/claim-transfer")
    public ResponseEntity<PaymentStateDto> claimTransfer(@PathVariable Long id) {
        return ResponseEntity.ok(bookingPaymentFlowService.claimTransfer(id));
    }

    @PostMapping(value = "/bookings/{id}/payment-report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PaymentReportDto> submitPaymentReport(
            @PathVariable Long id,
            @RequestParam("description") String description,
            @RequestParam(value = "receipt", required = false) MultipartFile receipt) {
        return ResponseEntity.ok(bookingPaymentFlowService.submitPaymentReport(id, description, receipt));
    }

    @PostMapping("/bookings/{id}/cancel-flow")
    public ResponseEntity<BookingFlowDto> cancelBookingFlow(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelBookingFlowRequest request) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(bookingPaymentFlowService.cancelBooking(id, reason));
    }

    @PostMapping("/promo/validate")
    public ResponseEntity<PromoValidateResponse> validatePromo(@Valid @RequestBody PromoValidateRequest request) {
        return ResponseEntity.ok(bookingPaymentFlowService.validatePromo(request));
    }

    @GetMapping("/v2/notifications")
    public ResponseEntity<List<NotificationDto>> getNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        User user = bookingPaymentFlowService.getCurrentUser();
        return ResponseEntity.ok(notificationService.list(NotificationRole.CUSTOMER, user.getId(), unreadOnly));
    }

    @GetMapping("/v2/notifications/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount() {
        User user = bookingPaymentFlowService.getCurrentUser();
        return ResponseEntity.ok(Map.of("unreadCount", notificationService.unreadCount(NotificationRole.CUSTOMER, user.getId())));
    }

    @PostMapping("/v2/notifications/{id}/read")
    public ResponseEntity<NotificationDto> markRead(@PathVariable Long id) {
        User user = bookingPaymentFlowService.getCurrentUser();
        return ResponseEntity.ok(notificationService.markRead(id, NotificationRole.CUSTOMER, user.getId()));
    }

    @PostMapping("/v2/notifications/read-all")
    public ResponseEntity<Map<String, Integer>> markAllRead() {
        User user = bookingPaymentFlowService.getCurrentUser();
        int updated = notificationService.markAllRead(NotificationRole.CUSTOMER, user.getId());
        return ResponseEntity.ok(Map.of("updated", updated));
    }
}
