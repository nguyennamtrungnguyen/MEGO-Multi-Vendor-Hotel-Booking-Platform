package com.mego.backend.partner.internal.controller;

import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.service.PartnerFinanceService;
import com.mego.backend.partner.internal.service.PartnerPromotionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
public class PartnerFinancePromotionController {

    private final PartnerFinanceService financeService;
    private final PartnerPromotionService promotionService;

    // ── Revenue & Payouts ──────────────────────────────────────────────────

    @GetMapping("/hotels/{hotelId}/revenue")
    public ResponseEntity<RevenueReportDto> getRevenueReport(
            @PathVariable Long hotelId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Long roomTypeId,
            @RequestParam(required = false) String paymentMethod
    ) {
        return ResponseEntity.ok(financeService.getRevenueReport(hotelId, from, to, roomTypeId, paymentMethod));
    }

    @GetMapping("/wallet")
    public ResponseEntity<WalletSummaryDto> getWalletSummary() {
        return ResponseEntity.ok(financeService.getWalletSummary());
    }

    @GetMapping("/payout-account")
    public ResponseEntity<PayoutAccountDto> getPayoutAccount() {
        return ResponseEntity.ok(financeService.getPayoutAccount());
    }

    @PutMapping("/payout-account")
    public ResponseEntity<PayoutAccountDto> updatePayoutAccount(@RequestBody PayoutAccountRequest req) {
        return ResponseEntity.ok(financeService.updatePayoutAccount(req));
    }

    @GetMapping("/payouts")
    public ResponseEntity<List<PayoutDto>> listPayouts() {
        return ResponseEntity.ok(financeService.listPayouts());
    }

    @PostMapping("/payouts")
    public ResponseEntity<PayoutDto> requestPayout(@RequestBody PayoutRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(financeService.requestPayout(req));
    }

    @PostMapping("/payouts/{id}/cancel")
    public ResponseEntity<PayoutDto> cancelPayout(@PathVariable Long id) {
        return ResponseEntity.ok(financeService.cancelPayout(id));
    }

    // ── Promotions ─────────────────────────────────────────────────────────

    @GetMapping("/hotels/{hotelId}/promotions")
    public ResponseEntity<List<PromotionDto>> listPromotions(@PathVariable Long hotelId) {
        return ResponseEntity.ok(promotionService.listPromotions(hotelId));
    }

    @GetMapping("/hotels/{hotelId}/promotions/stats")
    public ResponseEntity<PromotionStatsDto> getPromotionStats(@PathVariable Long hotelId) {
        return ResponseEntity.ok(promotionService.getPromotionStats(hotelId));
    }

    @PostMapping("/hotels/{hotelId}/promotions")
    public ResponseEntity<PromotionDto> createPromotion(@PathVariable Long hotelId, @RequestBody PromotionRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(promotionService.createPromotion(hotelId, req));
    }

    @PutMapping("/promotions/{id}")
    public ResponseEntity<PromotionDto> updatePromotion(@PathVariable Long id, @RequestBody PromotionRequest req) {
        return ResponseEntity.ok(promotionService.updatePromotion(id, req));
    }

    @PatchMapping("/promotions/{id}/active")
    public ResponseEntity<PromotionDto> setPromotionActive(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        boolean active = body.getOrDefault("active", true);
        return ResponseEntity.ok(promotionService.setPromotionActive(id, active));
    }

    @DeleteMapping("/promotions/{id}")
    public ResponseEntity<Void> deletePromotion(@PathVariable Long id) {
        promotionService.deletePromotion(id);
        return ResponseEntity.noContent().build();
    }
}

