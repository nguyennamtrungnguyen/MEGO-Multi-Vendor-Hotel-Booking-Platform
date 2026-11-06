package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminPromotionDto;
import com.mego.backend.admin.internal.dto.AdminPromotionRequest;
import com.mego.backend.admin.internal.service.AdminPromotionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/promotions")
@RequiredArgsConstructor
public class AdminPromotionController {

    private final AdminPromotionService promotionService;

    @GetMapping
    public ResponseEntity<List<AdminPromotionDto>> getAllPromotions() {
        return ResponseEntity.ok(promotionService.getAllPromotions());
    }

    @PostMapping
    public ResponseEntity<AdminPromotionDto> createPromotion(
            @RequestBody AdminPromotionRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(promotionService.createPromotion(request, adminEmail));
    }

    @PostMapping("/{id}/toggle-status")
    public ResponseEntity<AdminPromotionDto> toggleStatus(
            @PathVariable String id,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(promotionService.toggleStatus(id, adminEmail));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePromotion(
            @PathVariable String id,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        promotionService.deletePromotion(id, adminEmail);
        return ResponseEntity.noContent().build();
    }
}

