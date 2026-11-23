package com.mego.backend.payment.internal.service;

import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.BookingInventoryService;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.customer.internal.entity.PointHistory;
import com.mego.backend.customer.internal.repository.PointHistoryRepository;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.payment.internal.entity.PaymentRequest;
import com.mego.backend.payment.internal.repository.PaymentRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Giả lập xác nhận chuyển khoản thành công sau 15 giây kể từ khi hiển thị mã QR thanh toán
 * (hoặc kể từ khi gửi yêu cầu xác nhận chuyển khoản).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AutoConfirmTransferJob {

    private final PaymentRequestRepository paymentRequestRepository;
    private final BookingRepository bookingRepository;
    private final BookingInventoryService bookingInventoryService;
    private final UnifiedNotificationService notificationService;
    private final UserRepository userRepository;
    private final PointHistoryRepository pointHistoryRepository;

    @Scheduled(fixedDelay = 3000, initialDelay = 5000)
    @Transactional
    public void autoConfirmTransfers() {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(15);

        // 1. Tự động xác nhận các đơn BANK_TRANSFER đang PENDING_PAYMENT sau 15 giây kể từ lúc tạo (hiện QR)
        List<Booking> pendingBankBookings = bookingRepository.findByStatusAndPaymentMethodAndCreatedAtBefore(
                BookingStatus.PENDING_PAYMENT, "BANK_TRANSFER", threshold);
        for (Booking b : pendingBankBookings) {
            try {
                Booking locked = bookingRepository.findByIdForUpdate(b.getId()).orElse(null);
                if (locked == null || locked.getStatus() != BookingStatus.PENDING_PAYMENT) {
                    continue;
                }
                confirmBooking(locked);
            } catch (Exception e) {
                log.warn("[AutoConfirmTransferJob] Lỗi khi tự động xác nhận đơn {}: {}", b.getId(), e.getMessage());
            }
        }

        // 2. Tự động xác nhận các PaymentRequest PENDING sau 15 giây (nếu có)
        List<PaymentRequest> pendingReqs = paymentRequestRepository.findByStatusAndCreatedAtBefore(
                PaymentRequestStatus.PENDING, threshold);
        for (PaymentRequest req : pendingReqs) {
            try {
                PaymentRequest lockedReq = paymentRequestRepository.findByIdForUpdate(req.getId()).orElse(null);
                if (lockedReq == null || lockedReq.getStatus() != PaymentRequestStatus.PENDING) {
                    continue;
                }
                Booking booking = bookingRepository.findByIdForUpdate(lockedReq.getBookingId()).orElse(null);
                if (booking == null || booking.getStatus() != BookingStatus.AWAITING_PARTNER_CONFIRM) {
                    continue;
                }
                confirmBooking(booking);

                lockedReq.setStatus(PaymentRequestStatus.CONFIRMED);
                lockedReq.setRespondedAt(LocalDateTime.now());
                paymentRequestRepository.save(lockedReq);
            } catch (Exception e) {
                log.warn("[AutoConfirmTransferJob] Lỗi khi tự động xác nhận paymentRequest {}: {}", req.getId(), e.getMessage());
            }
        }
    }

    private void confirmBooking(Booking booking) {
        LocalDateTime now = LocalDateTime.now();
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus("PAID");
        booking.setConfirmedAt(now);
        booking.setPaidAmount(booking.getTotal());
        bookingInventoryService.markSold(booking);
        bookingRepository.save(booking);

        awardLoyaltyPoints(booking);

        notificationService.notify(
                NotificationRole.CUSTOMER,
                booking.getUserId(),
                "BOOKING_CONFIRMED",
                "Đặt phòng thành công",
                "Giao dịch chuyển khoản cho đơn " + booking.getBookingCode() + " đã được xác nhận thành công.",
                booking.getId()
        );
        log.info("[AutoConfirmTransferJob] Đã tự động xác nhận chuyển khoản sau 15s cho đơn {}", booking.getBookingCode());
    }

    private void awardLoyaltyPoints(Booking booking) {
        if (booking.getUserId() == null || booking.getBookingCode() == null) return;
        long paid = booking.getPaidAmount() != null
                ? booking.getPaidAmount().longValue()
                : (booking.getTotal() != null ? booking.getTotal().longValue() : 0L);
        int earnedPoints = (int) (paid / 10_000L);
        if (earnedPoints <= 0) return;
        if (pointHistoryRepository.existsByUserIdAndBookingCodeAndPointsGreaterThan(
                booking.getUserId(), booking.getBookingCode(), 0)) {
            return;
        }
        userRepository.findById(booking.getUserId()).ifPresent(user -> {
            user.setLoyaltyPoints(user.getLoyaltyPoints() + earnedPoints);
            userRepository.save(user);
            pointHistoryRepository.save(PointHistory.builder()
                    .userId(user.getId())
                    .points(earnedPoints)
                    .reason("Tích điểm đặt phòng " + (booking.getHotelName() != null ? booking.getHotelName() : ""))
                    .bookingCode(booking.getBookingCode())
                    .build());
        });
    }
}
