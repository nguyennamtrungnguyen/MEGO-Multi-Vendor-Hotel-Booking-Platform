package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AdminHotelDto;
import com.mego.backend.admin.internal.dto.AdminHotelStatusRequest;
import com.mego.backend.admin.internal.service.AdminHotelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/hotels")
@RequiredArgsConstructor
public class AdminHotelController {

    private final AdminHotelService hotelService;

    @GetMapping
    public ResponseEntity<List<AdminHotelDto>> getAllHotels(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(hotelService.getAllHotels(status, city, search));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<AdminHotelDto> updateHotelStatus(
            @PathVariable Long id,
            @RequestBody AdminHotelStatusRequest request,
            @AuthenticationPrincipal Object principal) {
        String adminEmail = principal != null ? principal.toString() : "admin@mego.vn";
        return ResponseEntity.ok(hotelService.updateHotelStatus(id, request, adminEmail));
    }
}

