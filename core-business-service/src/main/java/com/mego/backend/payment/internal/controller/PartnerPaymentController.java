package com.mego.backend.payment.internal.controller;

import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.service.PartnerAuthHelper;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.payment.internal.dto.*;
import com.mego.backend.payment.internal.service.PartnerPaymentRequestService;
import com.mego.backend.payment.internal.service.PaymentAccountService;
import com.mego.backend.payment.internal.service.UnifiedNotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
public class PartnerPaymentController {

    private final PaymentAccountService paymentAccountService;
    private final PartnerPaymentRequestService partnerPaymentRequestService;
    private final UnifiedNotificationService notificationService;
    private final PartnerAuthHelper partnerAuthHelper;

    @GetMapping("/hotels/{hotelId}/payment-account")
    public ResponseEntity<HotelPaymentAccountDto> getHotelPaymentAccount(@PathVariable Long hotelId) {
        return ResponseEntity.ok(paymentAccountService.getPartnerAccount(hotelId));
    }

    @PutMapping("/hotels/{hotelId}/payment-account")
    public ResponseEntity<HotelPaymentAccountDto> upsertHotelPaymentAccount(
            @PathVariable Long hotelId,
            @Valid @RequestBody HotelPaymentAccountDto request) {
        return ResponseEntity.ok(paymentAccountService.upsertPartnerAccount(hotelId, request));
    }

    @GetMapping("/payment-requests")
    public ResponseEntity<List<PaymentRequestDto>> listPaymentRequests(
            @RequestParam(required = false) PaymentRequestStatus status) {
        return ResponseEntity.ok(partnerPaymentRequestService.listPaymentRequests(status));
    }

    @PostMapping("/payment-requests/{id}/confirm")
    public ResponseEntity<PaymentRequestDto> confirmPaymentRequest(@PathVariable Long id) {
        return ResponseEntity.ok(partnerPaymentRequestService.confirmPaymentRequest(id));
    }

    @PostMapping("/payment-requests/{id}/reject")
    public ResponseEntity<PaymentRequestDto> rejectPaymentRequest(
            @PathVariable Long id,
            @Valid @RequestBody RejectPaymentRequestDto request) {
        return ResponseEntity.ok(partnerPaymentRequestService.rejectPaymentRequest(id, request.getReason()));
    }

    @GetMapping("/v2/notifications")
    public ResponseEntity<List<NotificationDto>> getNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        PartnerProfile profile = partnerAuthHelper.getCurrentPartnerProfile();
        return ResponseEntity.ok(notificationService.list(NotificationRole.PARTNER, profile.getUserId(), unreadOnly));
    }

    @GetMapping("/v2/notifications/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount() {
        PartnerProfile profile = partnerAuthHelper.getCurrentPartnerProfile();
        return ResponseEntity.ok(Map.of("unreadCount", notificationService.unreadCount(NotificationRole.PARTNER, profile.getUserId())));
    }

    @PostMapping("/v2/notifications/{id}/read")
    public ResponseEntity<NotificationDto> markRead(@PathVariable Long id) {
        PartnerProfile profile = partnerAuthHelper.getCurrentPartnerProfile();
        return ResponseEntity.ok(notificationService.markRead(id, NotificationRole.PARTNER, profile.getUserId()));
    }

    @PostMapping("/v2/notifications/read-all")
    public ResponseEntity<Map<String, Integer>> markAllRead() {
        PartnerProfile profile = partnerAuthHelper.getCurrentPartnerProfile();
        int updated = notificationService.markAllRead(NotificationRole.PARTNER, profile.getUserId());
        return ResponseEntity.ok(Map.of("updated", updated));
    }
}
