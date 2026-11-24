package com.mego.backend.payment.internal.controller;

import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.service.PartnerAuthHelper;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.dto.*;
import com.mego.backend.payment.internal.service.UnifiedNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
public class PartnerPaymentController {

    private final UnifiedNotificationService notificationService;
    private final PartnerAuthHelper partnerAuthHelper;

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
