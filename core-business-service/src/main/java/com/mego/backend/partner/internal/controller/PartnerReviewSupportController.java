package com.mego.backend.partner.internal.controller;

import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.service.PartnerDashboardService;
import com.mego.backend.partner.internal.service.PartnerOnboardingService;
import com.mego.backend.partner.internal.service.PartnerReviewService;
import com.mego.backend.partner.internal.service.PartnerSupportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
public class PartnerReviewSupportController {

    private final PartnerReviewService reviewService;
    private final PartnerSupportService supportService;
    private final PartnerDashboardService dashboardService;
    private final PartnerOnboardingService onboardingService;

    // ── Reviews ────────────────────────────────────────────────────────────

    @GetMapping("/hotels/{hotelId}/reviews")
    public ResponseEntity<ReviewPageDto> listReviews(
            @PathVariable Long hotelId,
            @RequestParam(defaultValue = "ALL") String filter,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) Long roomTypeId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "NEWEST") String sort
    ) {
        return ResponseEntity.ok(reviewService.listReviews(hotelId, filter, rating, roomTypeId, q, sort));
    }

    @PutMapping("/reviews/{id}/reply")
    public ResponseEntity<ReviewDto> replyReview(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String content = body.get("content");
        return ResponseEntity.ok(reviewService.replyReview(id, content));
    }

    @PostMapping("/reviews/{id}/report")
    public ResponseEntity<ReviewDto> reportReview(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String reason = body.get("reason");
        String note = body.get("note");
        return ResponseEntity.ok(reviewService.reportReview(id, reason, note));
    }

    // ── Support ────────────────────────────────────────────────────────────

    @GetMapping("/support/contact")
    public ResponseEntity<SupportContactDto> getContact() {
        return ResponseEntity.ok(supportService.getContact());
    }

    @GetMapping("/support/tickets")
    public ResponseEntity<List<SupportTicketDto>> listTickets() {
        return ResponseEntity.ok(supportService.listTickets());
    }

    @PostMapping("/support/tickets")
    public ResponseEntity<SupportTicketDto> createTicket(@RequestBody TicketRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supportService.createTicket(req));
    }

    @PostMapping("/support/tickets/{id}/messages")
    public ResponseEntity<SupportTicketDto> addMessage(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String content = body.get("content");
        return ResponseEntity.ok(supportService.addMessage(id, content, List.of()));
    }

    @PostMapping("/support/tickets/{id}/close")
    public ResponseEntity<SupportTicketDto> closeTicket(@PathVariable Long id) {
        return ResponseEntity.ok(supportService.closeTicket(id));
    }

    @PostMapping("/support/tickets/{id}/reopen")
    public ResponseEntity<SupportTicketDto> reopenTicket(@PathVariable Long id) {
        return ResponseEntity.ok(supportService.reopenTicket(id));
    }

    // ── Dashboard & Notifications ──────────────────────────────────────────

    @GetMapping("/dashboard")
    public ResponseEntity<PartnerDashboardDataDto> getDashboard(
            @RequestParam Long hotelId,
            @RequestParam(defaultValue = "TODAY") String period
    ) {
        return ResponseEntity.ok(dashboardService.getDashboard(hotelId, period));
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<PartnerNotificationDto>> getNotifications(@RequestParam(required = false) Long hotelId) {
        return ResponseEntity.ok(dashboardService.getNotifications(hotelId));
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, String>> sync() {
        return ResponseEntity.ok(Map.of("syncedAt", LocalDateTime.now().toString()));
    }

    // ── Onboarding / Application ───────────────────────────────────────────

    @PostMapping(value = "/applications", consumes = {"multipart/form-data", "application/json"})
    public ResponseEntity<PartnerApplicationDto> submitApplication(
            @RequestParam(value = "application", required = false) String applicationJson,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Map<String, Object> form = body;
        if (form == null && applicationJson != null) {
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                form = mapper.readValue(applicationJson, Map.class);
            } catch (Exception e) {
                form = Map.of();
            }
        }
        if (form == null) form = Map.of();
        return ResponseEntity.status(HttpStatus.CREATED).body(onboardingService.submitApplication(form));
    }

    @GetMapping("/applications/me")
    public ResponseEntity<PartnerApplicationDto> getMyApplication() {
        return ResponseEntity.ok(onboardingService.getMyApplication());
    }
}

