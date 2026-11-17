package com.mego.backend.partner.internal.controller;

import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.service.PartnerBookingService;
import com.mego.backend.partner.internal.service.PartnerStaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
public class PartnerOpsController {

    private final PartnerStaffService staffService;
    private final PartnerBookingService bookingService;
    private final com.mego.backend.partner.internal.service.PartnerAuthHelper authHelper;

    /** Vai trò, khách sạn được gán và quyền của người đang đăng nhập (chủ cơ sở hoặc nhân viên). */
    @GetMapping("/me")
    public ResponseEntity<PartnerMeDto> me() {
        return ResponseEntity.ok(authHelper.describeCurrentUser());
    }

    // ── Staff ──────────────────────────────────────────────────────────────

    @GetMapping("/staff")
    public ResponseEntity<List<PartnerStaffDto>> listStaff() {
        return ResponseEntity.ok(staffService.listStaff());
    }

    @GetMapping("/staff/{id}")
    public ResponseEntity<PartnerStaffDto> getStaff(@PathVariable Long id) {
        return ResponseEntity.ok(staffService.getStaff(id));
    }

    @PostMapping("/staff")
    public ResponseEntity<PartnerStaffDto> createStaff(@RequestBody StaffRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(staffService.createStaff(req));
    }

    @PutMapping("/staff/{id}")
    public ResponseEntity<PartnerStaffDto> updateStaff(@PathVariable Long id, @RequestBody StaffRequest req) {
        return ResponseEntity.ok(staffService.updateStaff(id, req));
    }

    @PatchMapping("/staff/{id}/status")
    public ResponseEntity<PartnerStaffDto> updateStaffStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String status = body.get("status");
        return ResponseEntity.ok(staffService.updateStatus(id, status));
    }

    @PostMapping("/staff/{id}/invite")
    public ResponseEntity<Void> inviteStaff(@PathVariable Long id) {
        staffService.inviteStaff(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/staff/{id}")
    public ResponseEntity<Void> deleteStaff(@PathVariable Long id) {
        staffService.deleteStaff(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/staff/{id}/permissions")
    public ResponseEntity<PartnerStaffDto> updatePermissions(@PathVariable Long id, @RequestBody Map<String, List<String>> body) {
        List<String> permissions = body.get("permissions");
        return ResponseEntity.ok(staffService.updatePermissions(id, permissions));
    }

    // ── Bookings ───────────────────────────────────────────────────────────

    @GetMapping("/hotels/{hotelId}/bookings")
    public ResponseEntity<PageDto<BookingSummaryDto>> listBookings(
            @PathVariable Long hotelId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String quick,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long roomTypeId,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        return ResponseEntity.ok(bookingService.listBookings(hotelId, status, quick, q, roomTypeId, channel, from, to, page, size));
    }

    @GetMapping("/hotels/{hotelId}/bookings/stats")
    public ResponseEntity<BookingStatsDto> getBookingStats(@PathVariable Long hotelId) {
        return ResponseEntity.ok(bookingService.getBookingStats(hotelId));
    }

    @GetMapping("/hotels/{hotelId}/bookings/action-queue")
    public ResponseEntity<BookingActionQueueDto> getActionQueue(@PathVariable Long hotelId) {
        return ResponseEntity.ok(bookingService.getActionQueue(hotelId));
    }

    @GetMapping("/bookings/{id}")
    public ResponseEntity<BookingDto> getBooking(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getBooking(id));
    }

    @PostMapping("/bookings/{id}/check-in")
    public ResponseEntity<BookingDto> checkIn(@PathVariable Long id, @RequestBody Map<String, Long> body) {
        Long roomId = body.get("roomId");
        return ResponseEntity.ok(bookingService.checkIn(id, roomId));
    }

    @PostMapping("/bookings/{id}/check-out")
    public ResponseEntity<BookingDto> checkOut(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        BigDecimal collected = BigDecimal.ZERO;
        if (body.get("collectedAmount") != null) {
            collected = new BigDecimal(body.get("collectedAmount").toString());
        }
        return ResponseEntity.ok(bookingService.checkOut(id, collected));
    }

    @PostMapping("/bookings/{id}/surcharges")
    public ResponseEntity<BookingDto> addSurcharge(@PathVariable Long id, @RequestBody SurchargeDto req) {
        return ResponseEntity.ok(bookingService.addSurcharge(id, req));
    }

    @DeleteMapping("/bookings/{id}/surcharges/{surchargeId}")
    public ResponseEntity<BookingDto> deleteSurcharge(@PathVariable Long id, @PathVariable Long surchargeId) {
        return ResponseEntity.ok(bookingService.deleteSurcharge(id, surchargeId));
    }

    @PutMapping("/bookings/{id}/special-request")
    public ResponseEntity<BookingDto> replySpecialRequest(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String reply = body.get("reply");
        return ResponseEntity.ok(bookingService.replySpecialRequest(id, reply));
    }

    @PostMapping("/bookings/{id}/cancellation/approve")
    public ResponseEntity<BookingDto> approveCancellation(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        // Khách sạn nhập SỐ TIỀN HOÀN cho khách (phần còn lại khách sạn giữ lại)
        BigDecimal refund = null;
        if (body.get("refundAmount") != null) {
            try {
                refund = new BigDecimal(body.get("refundAmount").toString());
            } catch (NumberFormatException e) {
                throw new com.mego.backend.shared.exception.BadRequestException("Số tiền hoàn không hợp lệ.");
            }
        }
        String note = (String) body.get("note");
        return ResponseEntity.ok(bookingService.approveCancellation(id, refund, note));
    }

    /** Xác nhận đã nhận tiền của đơn khách đã thanh toán (chờ xác nhận) → đơn CONFIRMED. */
    @PostMapping("/bookings/{id}/payment/confirm")
    public ResponseEntity<BookingDto> confirmPayment(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.confirmPayment(id));
    }

    /** Từ chối xác nhận thanh toán (body {reason}); khách tải lại ảnh giao dịch. */
    @PostMapping("/bookings/{id}/payment/reject")
    public ResponseEntity<BookingDto> rejectPayment(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(bookingService.rejectPayment(id, body.get("reason")));
    }

    @PostMapping("/bookings/{id}/cancellation/reject")
    public ResponseEntity<BookingDto> rejectCancellation(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String note = body.get("note");
        return ResponseEntity.ok(bookingService.rejectCancellation(id, note));
    }

    @PostMapping("/bookings/{id}/no-show")
    public ResponseEntity<BookingDto> noShow(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String note = body.get("note");
        return ResponseEntity.ok(bookingService.noShow(id, note));
    }

    @PostMapping("/bookings/{id}/late-arrival")
    public ResponseEntity<BookingDto> lateArrival(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String expectedArrival = body.get("expectedArrival");
        return ResponseEntity.ok(bookingService.lateArrival(id, expectedArrival));
    }
}

