package com.mego.backend.partner.internal.controller;

import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.service.PartnerDashboardInsightsService;
import com.mego.backend.partner.internal.service.PartnerDashboardService;
import com.mego.backend.partner.internal.service.PartnerOnboardingService;
import com.mego.backend.partner.internal.service.PartnerReviewService;
import com.mego.backend.partner.internal.service.PartnerSupportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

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
    private final PartnerDashboardInsightsService insightsService;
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

    /** Frontend gửi multipart: part "data" = TicketRequest (JSON), part "files" = tệp đính kèm. */
    @PostMapping(value = "/support/tickets", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SupportTicketDto> createTicket(
            @RequestPart("data") TicketRequest req,
            @RequestPart(value = "files", required = false) List<MultipartFile> files
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supportService.createTicket(req, files));
    }

    /** Biến thể JSON (không đính kèm) cho Postman / client cũ. */
    @PostMapping(value = "/support/tickets", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SupportTicketDto> createTicketJson(@RequestBody TicketRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supportService.createTicket(req, List.of()));
    }

    @PostMapping(value = "/support/tickets/{id}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SupportTicketDto> addMessage(
            @PathVariable Long id,
            @RequestPart("data") TicketReplyRequest req,
            @RequestPart(value = "files", required = false) List<MultipartFile> files
    ) {
        return ResponseEntity.ok(supportService.addMessage(id, req.getContent(), files));
    }

    @PostMapping(value = "/support/tickets/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SupportTicketDto> addMessageJson(@PathVariable Long id, @RequestBody TicketReplyRequest req) {
        return ResponseEntity.ok(supportService.addMessage(id, req.getContent(), List.of()));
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

    /** Số liệu điều hành bổ sung: hôm nay cần làm gì, hiệu suất, khách và đơn, chất lượng. */
    @GetMapping("/hotels/{hotelId}/dashboard/insights")
    public ResponseEntity<DashboardInsightsDto> getDashboardInsights(
            @PathVariable Long hotelId,
            @RequestParam(defaultValue = "THIS_MONTH") String period
    ) {
        return ResponseEntity.ok(insightsService.getInsights(hotelId, period));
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

    /**
     * Đăng ký đối tác (public). Multipart:
     * part "application" = OnboardingRequest (JSON), part "documents[&lt;CATEGORY&gt;]" = file giấy tờ.
     */
    @PostMapping(value = "/applications", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PartnerApplicationDto> submitApplication(
            @RequestPart("application") OnboardingRequest application,
            MultipartHttpServletRequest request
    ) {
        Map<String, MultipartFile> documents = new java.util.HashMap<>();
        request.getFileMap().forEach((name, file) -> {
            if (name.startsWith("documents[") && name.endsWith("]")) {
                documents.put(name.substring("documents[".length(), name.length() - 1).trim().toUpperCase(), file);
            }
        });
        return ResponseEntity.status(HttpStatus.CREATED).body(onboardingService.submitApplication(application, documents));
    }

    @GetMapping("/applications/me")
    public ResponseEntity<PartnerApplicationDto> getMyApplication() {
        return ResponseEntity.ok(onboardingService.getMyApplication());
    }
}

