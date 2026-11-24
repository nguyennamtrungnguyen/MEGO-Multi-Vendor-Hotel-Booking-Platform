package com.mego.backend.partner.internal.controller;

import com.mego.backend.inventory.internal.domain.RoomStatus;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.partner.internal.service.PartnerHotelService;
import com.mego.backend.partner.internal.service.PartnerInventoryService;
import com.mego.backend.partner.internal.service.PartnerRoomService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
public class PartnerHotelController {

    private final PartnerHotelService hotelService;
    private final PartnerRoomService roomService;
    private final PartnerInventoryService inventoryService;

    // ── Hotels ─────────────────────────────────────────────────────────────

    @GetMapping("/hotels")
    public ResponseEntity<List<HotelSummaryDto>> listMyHotels() {
        return ResponseEntity.ok(hotelService.listMyHotels());
    }

    @GetMapping("/hotels/{id}")
    public ResponseEntity<HotelDto> getHotel(@PathVariable Long id) {
        return ResponseEntity.ok(hotelService.getHotel(id));
    }

    @PutMapping("/hotels/{id}")
    public ResponseEntity<HotelDto> updateHotel(@PathVariable Long id, @RequestBody HotelUpdateRequest req) {
        return ResponseEntity.ok(hotelService.updateHotel(id, req));
    }

    @PutMapping("/hotels/{id}/amenities")
    public ResponseEntity<HotelDto> updateAmenities(@PathVariable Long id, @RequestBody Map<String, List<Long>> body) {
        List<Long> amenityIds = body.get("amenityIds");
        return ResponseEntity.ok(hotelService.updateAmenities(id, amenityIds));
    }

    @PutMapping("/hotels/{id}/images")
    public ResponseEntity<HotelDto> updateImages(@PathVariable Long id, @RequestBody List<HotelImageRequest> images) {
        return ResponseEntity.ok(hotelService.updateImages(id, images));
    }

    @GetMapping("/hotels/{id}/policy")
    public ResponseEntity<HotelPolicyDto> getPolicy(@PathVariable Long id) {
        return ResponseEntity.ok(hotelService.getPolicy(id));
    }

    @PutMapping("/hotels/{id}/policy")
    public ResponseEntity<HotelPolicyDto> updatePolicy(@PathVariable Long id, @RequestBody HotelPolicyDto req) {
        return ResponseEntity.ok(hotelService.updatePolicy(id, req));
    }

    // ── Room Types & Rooms ─────────────────────────────────────────────────

    @GetMapping("/hotels/{hotelId}/room-types")
    public ResponseEntity<List<RoomTypeDto>> listRoomTypes(@PathVariable Long hotelId) {
        return ResponseEntity.ok(roomService.listRoomTypes(hotelId));
    }

    @PostMapping("/hotels/{hotelId}/room-types")
    public ResponseEntity<RoomTypeDto> createRoomType(@PathVariable Long hotelId, @RequestBody RoomTypeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.createRoomType(hotelId, req));
    }

    @PutMapping("/room-types/{id}")
    public ResponseEntity<RoomTypeDto> updateRoomType(@PathVariable Long id, @RequestBody RoomTypeRequest req) {
        return ResponseEntity.ok(roomService.updateRoomType(id, req));
    }

    @PatchMapping("/room-types/{id}/active")
    public ResponseEntity<RoomTypeDto> setRoomTypeActive(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        boolean active = body.getOrDefault("active", true);
        return ResponseEntity.ok(roomService.setRoomTypeActive(id, active));
    }

    @DeleteMapping("/room-types/{id}")
    public ResponseEntity<Void> deleteRoomType(@PathVariable Long id) {
        roomService.deleteRoomType(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/hotels/{hotelId}/rooms")
    public ResponseEntity<List<RoomDto>> listHotelRooms(@PathVariable Long hotelId) {
        return ResponseEntity.ok(roomService.listHotelRooms(hotelId));
    }

    @GetMapping("/hotels/{hotelId}/room-board")
    public ResponseEntity<List<RoomBoardItemDto>> roomBoard(@PathVariable Long hotelId) {
        return ResponseEntity.ok(roomService.roomBoard(hotelId));
    }

    @PatchMapping("/rooms/{id}/status")
    public ResponseEntity<RoomDto> setRoomStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        RoomStatus status;
        try {
            status = RoomStatus.valueOf(String.valueOf(body.get("status")).trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Trạng thái phòng không hợp lệ.");
        }
        return ResponseEntity.ok(roomService.setRoomStatus(id, status));
    }

    @GetMapping("/room-types/{id}/rooms")
    public ResponseEntity<List<RoomDto>> listRooms(@PathVariable Long id) {
        return ResponseEntity.ok(roomService.listRooms(id));
    }

    @PostMapping("/room-types/{id}/rooms")
    public ResponseEntity<RoomDto> createRoom(@PathVariable Long id, @RequestBody RoomRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.createRoom(id, req));
    }

    @PutMapping("/rooms/{id}")
    public ResponseEntity<RoomDto> updateRoom(@PathVariable Long id, @RequestBody RoomRequest req) {
        return ResponseEntity.ok(roomService.updateRoom(id, req));
    }

    @DeleteMapping("/rooms/{id}")
    public ResponseEntity<Void> deleteRoom(@PathVariable Long id) {
        roomService.deleteRoom(id);
        return ResponseEntity.noContent().build();
    }

    // ── Inventory & Rates ──────────────────────────────────────────────────

    @GetMapping("/hotels/{hotelId}/inventory")
    public ResponseEntity<List<RoomInventoryDto>> getInventory(
            @PathVariable Long hotelId,
            @RequestParam String from,
            @RequestParam String to
    ) {
        return ResponseEntity.ok(inventoryService.getInventory(hotelId, from, to));
    }

    @PatchMapping("/inventory/{id}")
    public ResponseEntity<RoomInventoryDto> updateInventory(@PathVariable Long id, @RequestBody InventoryUpdateRequest req) {
        return ResponseEntity.ok(inventoryService.updateInventory(id, req));
    }

    @PostMapping("/hotels/{hotelId}/inventory/bulk")
    public ResponseEntity<InventoryBulkResult> bulkUpdateInventory(
            @PathVariable Long hotelId,
            @RequestBody InventoryBulkRequest req
    ) {
        return ResponseEntity.ok(inventoryService.bulkUpdateInventory(hotelId, req));
    }
}

