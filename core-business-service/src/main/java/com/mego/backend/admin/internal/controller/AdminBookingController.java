package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminBookingDto;
import com.mego.backend.admin.internal.service.AdminBookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/bookings")
@RequiredArgsConstructor
public class AdminBookingController {

    private final AdminBookingService bookingService;

    @GetMapping
    public ResponseEntity<List<AdminBookingDto>> getAllBookings(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(bookingService.getAllBookings(status, search));
    }

    @PostMapping("/{id}/status")
    public ResponseEntity<AdminBookingDto> updateBookingStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal Object principal) {
        String newStatus = body.getOrDefault("status", "CONFIRMED");
        String note = body.getOrDefault("note", "");
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(bookingService.updateBookingStatus(id, newStatus, note, adminEmail));
    }
}

