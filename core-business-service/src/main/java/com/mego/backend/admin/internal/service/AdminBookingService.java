package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminBookingDto;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.entity.BookingEvent;
import com.mego.backend.booking.internal.repository.BookingEventRepository;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminBookingService {

    private final BookingRepository bookingRepository;
    private final BookingEventRepository bookingEventRepository;
    private final AdminAuditLogService auditLogService;
    private final com.mego.backend.booking.BookingInventoryService bookingInventoryService;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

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

        // Record booking event
        try {
            bookingEventRepository.save(BookingEvent.builder()
                    .bookingId(b.getId())
                    .actor(adminEmail != null ? adminEmail : "Admin")
                    .message("Admin cập nhật trạng thái: " + target.name() + (note != null && !note.isEmpty() ? " (" + note + ")" : ""))
                    .eventTime(java.time.LocalDateTime.now())
                    .build());
        } catch (Exception ex) {
            log.warn("Không thể lưu BookingEvent: {}", ex.getMessage());
        }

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
        List<Booking> all = bookingRepository.findAll(
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        return all.stream()
                .filter(b -> {
                    String s = b.getStatus() != null ? b.getStatus().name() : "CONFIRMED";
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

        try {
            bookingEventRepository.save(BookingEvent.builder()
                    .bookingId(b.getId())
                    .actor("Super Admin")
                    .message("Hủy đơn cưỡng chế: " + (reason != null ? reason : "Theo yêu cầu của quản trị viên"))
                    .eventTime(java.time.LocalDateTime.now())
                    .build());
        } catch (Exception ex) {
            log.warn("Không thể lưu BookingEvent khi hủy: {}", ex.getMessage());
        }

        auditLogService.record("Super Admin", "Hủy đơn đặt phòng cưỡng chế", "Financial", b.getBookingCode(), "Hủy đơn do khiếu nại: " + reason, "192.168.1.100", "warning");

        return toDto(b);
    }

    private AdminBookingDto toDto(Booking b) {
        String payMethod = b.getPaymentMethod() != null ? b.getPaymentMethod() : "VNPAY";
        String payStatus = b.getPaymentStatus() != null ? b.getPaymentStatus().toUpperCase() : "PAID";
        String bookStatus = b.getStatus() != null ? b.getStatus().name() : "CONFIRMED";

        // Query events or generate fallback timeline
        List<AdminBookingDto.TimelineEvent> timelineEvents = new ArrayList<>();
        try {
            List<BookingEvent> events = bookingEventRepository.findByBookingIdOrderByEventTimeAsc(b.getId());
            if (events != null && !events.isEmpty()) {
                for (BookingEvent ev : events) {
                    timelineEvents.add(AdminBookingDto.TimelineEvent.builder()
                            .id(String.valueOf(ev.getId()))
                            .timestamp(ev.getEventTime() != null ? ev.getEventTime().format(FORMATTER) : "")
                            .actor(ev.getActor() != null ? ev.getActor() : "Hệ thống")
                            .action("Cập nhật đơn")
                            .message(ev.getMessage())
                            .type(ev.getMessage().contains("Hủy") ? "CANCEL" : ev.getMessage().contains("thanh toán") ? "PAYMENT" : "INFO")
                            .build());
                }
            }
        } catch (Exception e) {
            log.debug("No event records found for booking {}", b.getId());
        }

        if (timelineEvents.isEmpty()) {
            String createdTime = b.getCreatedAt() != null ? b.getCreatedAt().format(FORMATTER) : "14:30 25/10/2026";
            timelineEvents.add(AdminBookingDto.TimelineEvent.builder()
                    .id("ev-1")
                    .timestamp(createdTime)
                    .actor("Khách hàng")
                    .action("Tạo đơn đặt phòng")
                    .message("Khách hàng đã tạo yêu cầu giữ chỗ trên MeGo Portal.")
                    .type("CREATE")
                    .build());

            if ("PAID".equalsIgnoreCase(payStatus) || "REFUNDED".equalsIgnoreCase(payStatus)) {
                timelineEvents.add(AdminBookingDto.TimelineEvent.builder()
                        .id("ev-2")
                        .timestamp(createdTime)
                        .actor("Cổng thanh toán " + payMethod)
                        .action("Thanh toán thành công")
                        .message("Giao dịch thanh toán hợp lệ với số tiền " + (b.getTotal() != null ? b.getTotal().longValue() : 0) + " đ.")
                        .type("PAYMENT")
                        .build());
            }

            if ("CONFIRMED".equalsIgnoreCase(bookStatus) || "COMPLETED".equalsIgnoreCase(bookStatus)) {
                timelineEvents.add(AdminBookingDto.TimelineEvent.builder()
                        .id("ev-3")
                        .timestamp(createdTime)
                        .actor("Hệ thống MeGo")
                        .action("Xác nhận phòng")
                        .message("Khách sạn đã ghi nhận đặt phòng, phân bổ quỹ phòng thành công.")
                        .type("CONFIRM")
                        .build());
            }

            if ("CANCELLED".equalsIgnoreCase(bookStatus)) {
                timelineEvents.add(AdminBookingDto.TimelineEvent.builder()
                        .id("ev-4")
                        .timestamp(createdTime)
                        .actor("Quản trị viên")
                        .action("Hủy đơn đặt phòng")
                        .message("Đơn đã bị hủy" + (b.getCancellationReason() != null ? ": " + b.getCancellationReason() : ""))
                        .type("CANCEL")
                        .build());
            }
        }

        double totalVal = b.getTotal() != null ? b.getTotal().doubleValue() : 0.0;
        double paidVal = b.getPaidAmount() != null ? b.getPaidAmount().doubleValue() : ("PAID".equalsIgnoreCase(payStatus) ? totalVal : 0.0);
        boolean refundState = "REFUNDING".equalsIgnoreCase(payStatus) || "REFUNDED".equalsIgnoreCase(payStatus) || "PARTIALLY_REFUNDED".equalsIgnoreCase(payStatus);
        Double refundVal = refundState
                ? (b.getCancellationRefund() != null ? b.getCancellationRefund().doubleValue() : ("REFUNDED".equalsIgnoreCase(payStatus) ? totalVal : null))
                : null;

        return AdminBookingDto.builder()
                .id(b.getId().toString())
                .bookingCode(b.getBookingCode())
                .customerName(b.getContactName() != null ? b.getContactName() : (b.getGuestName() != null ? b.getGuestName() : "Khách hàng"))
                .customerPhone(b.getContactPhone() != null ? b.getContactPhone() : "")
                .customerEmail(b.getContactEmail() != null ? b.getContactEmail() : "")
                .guestName(b.getGuestName() != null ? b.getGuestName() : b.getContactName())
                .hotelName(b.getHotelName() != null ? b.getHotelName() : "Khách sạn cao cấp")
                .hotelAddress(b.getHotelAddress() != null ? b.getHotelAddress() : "Việt Nam")
                .hotelImageUrl(b.getHotelImageUrl() != null ? b.getHotelImageUrl() : "https://images.unsplash.com/photo-1566073771259-6a8506099945?w=800&auto=format&fit=crop&q=80")
                .roomType(b.getRoomName() != null ? b.getRoomName() : "Phòng tiêu chuẩn")
                .roomNumber(b.getRoomNumber() != null ? b.getRoomNumber() : "Tự động phân bổ")
                .checkIn(b.getCheckInDate() != null ? b.getCheckInDate().toString() : "2026-11-01")
                .checkOut(b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : "2026-11-03")
                .numberOfNights(b.getNumberOfNights() > 0 ? b.getNumberOfNights() : 1)
                .numberOfRooms(b.getNumberOfRooms() > 0 ? b.getNumberOfRooms() : 1)
                .numberOfGuests(b.getNumberOfGuests() > 0 ? b.getNumberOfGuests() : 2)
                .adults(b.getAdults() > 0 ? b.getAdults() : 2)
                .children(b.getChildren())
                .pricePerNight(b.getPricePerNight() != null ? b.getPricePerNight().doubleValue() : (totalVal > 0 ? totalVal : 1500000.0))
                .taxes(b.getTaxes() != null ? b.getTaxes().doubleValue() : Math.round(totalVal * 0.08))
                .discount(b.getDiscount() != null ? b.getDiscount().doubleValue() : 0.0)
                .totalAmount(totalVal > 0 ? totalVal : 2500000.0)
                .paidAmount(paidVal)
                .refundAmount(refundVal)
                .refundDate(b.getRefundCompletedAt() != null ? b.getRefundCompletedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : null)
                .paymentMethod(payMethod)
                .paymentStatus(payStatus)
                .bookingStatus(bookStatus)
                .channel(b.getChannel() != null ? b.getChannel() : "MEGO_WEB")
                .memberTier(b.getMemberTier() != null ? b.getMemberTier() : "Standard")
                .specialRequest(b.getSpecialRequest() != null ? b.getSpecialRequest() : "Không có yêu cầu đặc biệt.")
                .cancellationPolicy(b.getCancellationPolicy() != null ? b.getCancellationPolicy() : "Hủy miễn phí trước thời điểm nhận phòng 48 giờ.")
                .cancellationReason(b.getCancellationReason())
                .transactionCode("TXN-" + (b.getId() * 1000 + 789))
                .createdAt(b.getCreatedAt() != null ? b.getCreatedAt().format(FORMATTER) : "14:30 25/10/2026")
                .timeline(timelineEvents)
                .build();
    }
}
