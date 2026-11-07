package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminBookingDto;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminBookingService {

    private final BookingRepository bookingRepository;
    private final AdminAuditLogService auditLogService;
    private final com.mego.backend.shared.outbox.OutboxEventService outboxEventService;
    private final com.mego.backend.booking.BookingInventoryService bookingInventoryService;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");

    @Transactional(readOnly = true)
    public List<AdminBookingDto> getAllBookings(String status, String search) {
        return listBookings(search, status);
    }

    @Transactional
    public AdminBookingDto updateBookingStatus(Long id, String status, String note, String adminEmail) {
        Booking b = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));

        BookingStatus target;
        try {
            target = BookingStatus.valueOf(status == null ? "" : status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Trạng thái booking không hợp lệ: " + status);
        }
        b.setStatus(target);
        // Đồng bộ tồn kho: xác nhận → trừ phòng đang giữ; hủy → hoàn phòng
        if (target == BookingStatus.CONFIRMED) {
            bookingInventoryService.markSold(b);
        } else if (target == BookingStatus.CANCELLED) {
            bookingInventoryService.release(b);
        }
        bookingRepository.save(b);

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "Cập nhật trạng thái Booking",
                "BOOKING",
                b.getBookingCode(),
                "Chuyển trạng thái sang " + status + (note != null && !note.isEmpty() ? " • " + note : "")
        );

        return toDto(b);
    }

    @Transactional(readOnly = true)
    public List<AdminBookingDto> listBookings(String search, String status) {
        List<Booking> all = bookingRepository.findAll();

        return all.stream()
                .filter(b -> {
                    String s = mapStatus(b.getStatus());
                    if (status != null && !status.equalsIgnoreCase("all") && !s.equalsIgnoreCase(status)) {
                        return false;
                    }
                    if (search != null && !search.trim().isEmpty()) {
                        String kw = search.trim().toLowerCase();
                        boolean matchCode = b.getBookingCode() != null && b.getBookingCode().toLowerCase().contains(kw);
                        boolean matchCust = (b.getGuestName() != null && b.getGuestName().toLowerCase().contains(kw)) ||
                                (b.getContactName() != null && b.getContactName().toLowerCase().contains(kw));
                        boolean matchHotel = b.getHotelName() != null && b.getHotelName().toLowerCase().contains(kw);
                        boolean matchPhone = b.getContactPhone() != null && b.getContactPhone().contains(kw);
                        if (!matchCode && !matchCust && !matchHotel && !matchPhone) return false;
                    }
                    return true;
                })
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public AdminBookingDto cancelBooking(Long id, String reason) {
        Booking b = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));

        b.setStatus(BookingStatus.CANCELLED);
        b.setCancellationStatus("APPROVED");
        b.setCancellationReason(reason);
        bookingInventoryService.release(b);
        bookingRepository.save(b);
        Long parsedHotelId = null;
        if (b.getHotelId() != null && b.getHotelId().matches("\\d+")) {
            parsedHotelId = Long.parseLong(b.getHotelId());
        }
        outboxEventService.recordBookingCancelled(
                b.getId(),
                b.getBookingCode(),
                b.getUserId(),
                parsedHotelId,
                reason
        );

        auditLogService.record("Super Admin", "Hủy đơn đặt phòng cưỡng chế", "Financial", b.getBookingCode(), "Hủy đơn do khiếu nại: " + reason, "192.168.1.100", "warning");

        return toDto(b);
    }

    private String mapStatus(BookingStatus s) {
        if (s == null) return "confirmed";
        switch (s) {
            case COMPLETED: return "completed";
            case CANCELLED: return "cancelled";
            default: return "confirmed";
        }
    }

    private AdminBookingDto toDto(Booking b) {
        String payMethod = "vnpay";
        if (b.getPaymentMethod() != null) {
            String pm = b.getPaymentMethod().toLowerCase();
            if (pm.contains("hotel") || pm.contains("khách sạn")) payMethod = "hotel_pay";
            else if (pm.contains("stripe")) payMethod = "stripe";
        }

        String payStatus = "paid";
        if (b.getStatus() == BookingStatus.CANCELLED) payStatus = "refunded";
        else if (b.getPaymentStatus() != null && b.getPaymentStatus().toLowerCase().contains("pending")) payStatus = "pending";

        return AdminBookingDto.builder()
                .id(b.getId().toString())
                .bookingCode(b.getBookingCode())
                .customerName(b.getGuestName() != null ? b.getGuestName() : (b.getContactName() != null ? b.getContactName() : "Khách hàng"))
                .customerPhone(b.getContactPhone() != null ? b.getContactPhone() : "")
                .customerEmail(b.getContactEmail() != null ? b.getContactEmail() : "")
                .hotelName(b.getHotelName() != null ? b.getHotelName() : "Khách sạn cao cấp")
                .roomType(b.getRoomName() != null ? b.getRoomName() : "Phòng tiêu chuẩn")
                .checkIn(b.getCheckInDate() != null ? b.getCheckInDate().toString() : "2026-11-01")
                .checkOut(b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : "2026-11-03")
                .totalAmount(b.getTotal() != null ? b.getTotal().doubleValue() : 2500000.0)
                .paymentMethod(payMethod)
                .paymentStatus(payStatus)
                .bookingStatus(mapStatus(b.getStatus()))
                .createdAt(b.getCreatedAt() != null ? b.getCreatedAt().format(FORMATTER) : "14:30 25/10/2026")
                .build();
    }
}
