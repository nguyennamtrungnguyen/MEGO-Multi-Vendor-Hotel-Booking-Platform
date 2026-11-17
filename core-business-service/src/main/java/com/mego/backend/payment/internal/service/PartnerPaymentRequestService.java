package com.mego.backend.payment.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.booking.BookingInventoryService;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.service.PartnerAuthHelper;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.domain.PaymentReportResolution;
import com.mego.backend.payment.internal.domain.PaymentReportStatus;
import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.payment.internal.dto.PaymentRequestDto;
import com.mego.backend.payment.internal.entity.PaymentReport;
import com.mego.backend.payment.internal.entity.PaymentRequest;
import com.mego.backend.payment.internal.repository.PaymentReportRepository;
import com.mego.backend.payment.internal.repository.PaymentRequestRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ConflictException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PartnerPaymentRequestService {

    private final PaymentRequestRepository paymentRequestRepository;
    private final PaymentReportRepository paymentReportRepository;
    private final BookingRepository bookingRepository;
    private final BookingInventoryService bookingInventoryService;
    private final PartnerAuthHelper partnerAuthHelper;
    private final UnifiedNotificationService notificationService;

    @Transactional(readOnly = true)
    public List<PaymentRequestDto> listPaymentRequests(PaymentRequestStatus status) {
        partnerAuthHelper.requirePermission(PartnerPermission.BOOKING_VIEW);
        List<Long> hotelIds = partnerAuthHelper.getPartnerHotels().stream().map(Hotel::getId).toList();
        if (hotelIds.isEmpty()) {
            return List.of();
        }
        List<PaymentRequest> requests = status != null
                ? paymentRequestRepository.findByHotelIdInAndStatusOrderByCreatedAtDesc(hotelIds, status)
                : paymentRequestRepository.findByHotelIdInOrderByCreatedAtDesc(hotelIds);

        List<Long> bookingIds = requests.stream().map(PaymentRequest::getBookingId).distinct().toList();
        Map<Long, Booking> bookingMap = bookingIds.isEmpty()
                ? Map.of()
                : bookingRepository.findAllById(bookingIds).stream()
                        .collect(Collectors.toMap(Booking::getId, Function.identity()));

        return requests.stream().map(r -> toDto(r, bookingMap.get(r.getBookingId()))).toList();
    }

    @Transactional
    public PaymentRequestDto confirmPaymentRequest(Long requestId) {
        partnerAuthHelper.requirePermission(PartnerPermission.BOOKING_CHECKIN_CHECKOUT);
        User currentUser = partnerAuthHelper.getCurrentUser();

        PaymentRequest req = paymentRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu thanh toán."));
        partnerAuthHelper.requireOwnedHotel(req.getHotelId());

        Booking booking = bookingRepository.findByIdForUpdate(req.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        if (req.getStatus() != PaymentRequestStatus.PENDING) {
            throw new ConflictException("Trạng thái đơn đã thay đổi, yêu cầu thanh toán đã được xử lý.", booking.getStatus().name());
        }
        if (booking.getStatus() != BookingStatus.AWAITING_PARTNER_CONFIRM
                && booking.getStatus() != BookingStatus.PAYMENT_DISPUTED) {
            throw new ConflictException("Trạng thái đơn đã thay đổi, không thể xác nhận.", booking.getStatus().name());
        }

        LocalDateTime now = LocalDateTime.now();
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus("PAID");
        booking.setConfirmedAt(now);
        booking.setPaidAmount(booking.getTotal());
        bookingInventoryService.markSold(booking);
        bookingRepository.save(booking);

        req.setStatus(PaymentRequestStatus.CONFIRMED);
        req.setRespondedAt(now);
        req.setRespondedBy(currentUser.getId());
        paymentRequestRepository.save(req);

        // Nếu đang có khiếu nại mở cho đơn này thì tự động đóng với ghi chú đối tác đã phản hồi
        List<PaymentReport> openReports = paymentReportRepository.findByBookingIdAndStatusIn(
                booking.getId(), List.of(PaymentReportStatus.OPEN, PaymentReportStatus.IN_PROGRESS));
        for (PaymentReport report : openReports) {
            report.setStatus(PaymentReportStatus.RESOLVED);
            report.setResolution(PaymentReportResolution.CONFIRM_BOOKING);
            report.setConclusion("Đối tác đã phản hồi");
            report.setResolvedAt(now);
            report.setResolvedBy(currentUser.getId());
            paymentReportRepository.save(report);
        }

        notificationService.notify(
                NotificationRole.CUSTOMER,
                booking.getUserId(),
                "BOOKING_CONFIRMED",
                "Đặt phòng thành công",
                "Khách sạn " + booking.getHotelName() + " đã xác nhận thanh toán cho đơn " + booking.getBookingCode() + ".",
                booking.getId()
        );

        return toDto(req, booking);
    }

    @Transactional
    public PaymentRequestDto rejectPaymentRequest(Long requestId, String reason) {
        partnerAuthHelper.requirePermission(PartnerPermission.BOOKING_CHECKIN_CHECKOUT);
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Vui lòng nhập lý do từ chối.");
        }
        User currentUser = partnerAuthHelper.getCurrentUser();

        PaymentRequest req = paymentRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu thanh toán."));
        partnerAuthHelper.requireOwnedHotel(req.getHotelId());

        Booking booking = bookingRepository.findByIdForUpdate(req.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        if (req.getStatus() != PaymentRequestStatus.PENDING) {
            throw new ConflictException("Trạng thái đơn đã thay đổi, yêu cầu thanh toán đã được xử lý.", booking.getStatus().name());
        }
        if (booking.getStatus() != BookingStatus.AWAITING_PARTNER_CONFIRM
                && booking.getStatus() != BookingStatus.PAYMENT_DISPUTED) {
            throw new ConflictException("Trạng thái đơn đã thay đổi, không thể từ chối.", booking.getStatus().name());
        }

        LocalDateTime now = LocalDateTime.now();
        String cleanReason = reason.trim();

        booking.setStatus(BookingStatus.REJECTED);
        booking.setPaymentStatus("UNPAID");
        booking.setRejectedReason(cleanReason);
        bookingInventoryService.release(booking);
        bookingRepository.save(booking);

        req.setStatus(PaymentRequestStatus.REJECTED);
        req.setRejectReason(cleanReason);
        req.setRespondedAt(now);
        req.setRespondedBy(currentUser.getId());
        paymentRequestRepository.save(req);

        notificationService.notify(
                NotificationRole.CUSTOMER,
                booking.getUserId(),
                "PAYMENT_REJECTED",
                "Thanh toán chưa được xác nhận",
                "Đơn " + booking.getBookingCode() + " bị từ chối xác nhận. Lý do: " + cleanReason,
                booking.getId()
        );

        return toDto(req, booking);
    }

    private PaymentRequestDto toDto(PaymentRequest req, Booking b) {
        return PaymentRequestDto.builder()
                .id(req.getId())
                .bookingId(req.getBookingId())
                .bookingCode(b != null ? b.getBookingCode() : req.getTransferContent())
                .hotelId(req.getHotelId())
                .hotelName(b != null ? b.getHotelName() : null)
                .guestName(b != null ? b.getGuestName() : null)
                .guestPhone(b != null ? b.getContactPhone() : null)
                .roomName(b != null ? b.getRoomName() : null)
                .checkIn(b != null ? b.getCheckInDate() : null)
                .checkOut(b != null ? b.getCheckOutDate() : null)
                .amount(req.getAmount())
                .transferContent(req.getTransferContent())
                .status(req.getStatus().name())
                .createdAt(req.getCreatedAt())
                .respondBy(req.getRespondBy())
                .respondedAt(req.getRespondedAt())
                .rejectReason(req.getRejectReason())
                .respondedBy(req.getRespondedBy())
                .build();
    }
}
