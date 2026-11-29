package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminRefundDto;
import com.mego.backend.booking.BookingDecisionEvent;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Hàng đợi hoàn tiền: khách trả tiền cho MeGo nên khi khách sạn duyệt hủy kèm số tiền hoàn, MeGo phải chuyển trả khách.
 * Đơn ở trạng thái thanh toán REFUNDING là đang chờ; admin chuyển tiền rồi nhập mã tham chiếu để đóng khoản hoàn
 * (REFUNDED nếu hoàn đủ số đã trả, PARTIALLY_REFUNDED nếu hoàn một phần).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminRefundService {

    static final String PENDING = "REFUNDING";
    private final BookingRepository bookingRepository;
    private final AdminAuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    /** status = PENDING | DONE | ALL (mặc định PENDING). */
    @Transactional(readOnly = true)
    public List<AdminRefundDto> list(String status) {
        String s = status == null || status.isBlank() ? "PENDING" : status.trim().toUpperCase(Locale.ROOT);
        List<String> payStatuses = switch (s) {
            case "DONE" -> List.of("REFUNDED", "PARTIALLY_REFUNDED");
            case "ALL" -> List.of(PENDING, "REFUNDED", "PARTIALLY_REFUNDED");
            case "PENDING" -> List.of(PENDING);
            default -> throw new BadRequestException("Trạng thái không hợp lệ: " + status);
        };
        return bookingRepository.findByPaymentStatusInOrderByUpdatedAtDesc(payStatuses).stream()
                .map(AdminRefundService::toDto)
                .toList();
    }

    @Transactional
    public AdminRefundDto complete(Long bookingId, String referenceCode, String adminEmail) {
        Booking b = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));
        if (!PENDING.equals(b.getPaymentStatus())) {
            throw new BadRequestException("Đơn này không có khoản hoàn tiền đang chờ.");
        }
        String ref = referenceCode == null ? "" : referenceCode.trim();
        if (ref.isEmpty()) throw new BadRequestException("Vui lòng nhập mã tham chiếu giao dịch hoàn tiền.");
        if (ref.length() > 100) throw new BadRequestException("Mã tham chiếu tối đa 100 ký tự.");

        BigDecimal refund = nz(b.getCancellationRefund());
        b.setPaymentStatus(isFullRefund(refund, paidOf(b)) ? "REFUNDED" : "PARTIALLY_REFUNDED");
        b.setRefundReference(ref);
        b.setRefundCompletedAt(LocalDateTime.now());
        bookingRepository.save(b);

        auditLogService.logAction(adminEmail != null ? adminEmail : "admin@mego.vn", "Hoàn tiền cho khách", "REFUND",
                b.getBookingCode(), "Đã hoàn " + refund.toPlainString() + " ₫, mã tham chiếu " + ref);
        eventPublisher.publishEvent(new BookingDecisionEvent(
                b.getId(), b.getBookingCode(), b.getUserId(), BookingDecisionEvent.Type.REFUND_COMPLETED, refund, ref));
        return toDto(b);
    }

    /** Hoàn đủ khi số hoàn ≥ số đã trả. */
    static boolean isFullRefund(BigDecimal refund, BigDecimal paid) {
        return paid.signum() > 0 && refund.compareTo(paid) >= 0;
    }

    static BigDecimal paidOf(Booking b) {
        return b.getPaidAmount() != null && b.getPaidAmount().signum() > 0 ? b.getPaidAmount() : nz(b.getTotal());
    }

    static AdminRefundDto toDto(Booking b) {
        BigDecimal paid = paidOf(b);
        BigDecimal refund = nz(b.getCancellationRefund());
        boolean pending = PENDING.equals(b.getPaymentStatus());
        return AdminRefundDto.builder()
                .bookingId(b.getId())
                .bookingCode(b.getBookingCode())
                .customerName(b.getContactName() != null ? b.getContactName() : b.getGuestName())
                .customerEmail(b.getContactEmail())
                .customerPhone(b.getContactPhone())
                .hotelName(b.getHotelName())
                .paymentMethod(b.getPaymentMethod())
                .paidAmount(paid)
                .refundAmount(refund)
                .retainedAmount(paid.subtract(refund).max(BigDecimal.ZERO))
                .status(pending ? "PENDING" : "DONE")
                .cancellationReason(b.getCancellationReason())
                .hotelNote(b.getCancellationNote())
                .bankName(b.getBankName())
                .accountNo(b.getAccountNo())
                .accountName(b.getAccountName())
                .approvedAt(b.getCancellationDecidedAt())
                .completedAt(b.getRefundCompletedAt())
                .referenceCode(b.getRefundReference())
                .build();
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }
}
