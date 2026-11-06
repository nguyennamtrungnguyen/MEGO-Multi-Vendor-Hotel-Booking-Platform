package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminReviewDto;
import com.mego.backend.admin.internal.dto.ReviewModerationActionRequest;
import com.mego.backend.admin.internal.service.AdminReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/reviews")
@RequiredArgsConstructor
public class AdminReviewController {

    private final AdminReviewService reviewService;

    @GetMapping("/flagged")
    public ResponseEntity<List<AdminReviewDto>> getFlaggedReviews() {
        return ResponseEntity.ok(reviewService.getAllFlaggedReviews());
    }

    @PostMapping("/{id}/moderate")
    public ResponseEntity<AdminReviewDto> moderateReview(
            @PathVariable String id,
            @RequestBody ReviewModerationActionRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(reviewService.moderateReview(id, request, adminEmail));
    }
}

