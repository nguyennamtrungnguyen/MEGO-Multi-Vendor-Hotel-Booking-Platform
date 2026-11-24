package com.mego.backend.payment.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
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
 * Giả lập MeGo nhận được tiền chuyển khoản: sau 15 giây kể từ khi hiển thị mã QR thanh toán đơn được xác nhận
 * (thay cho webhook ngân hàng/cổng thanh toán). Khách sạn không tham gia bước này.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AutoConfirmTransferJob {

    private final PaymentRequestRepository paymentRequestRepository;
    private final BookingRepository bookingRepository;
    private final PlatformPaymentService platformPaymentService;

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
                platformPaymentService.confirmReceived(locked);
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
                platformPaymentService.confirmReceived(booking);

                lockedReq.setStatus(PaymentRequestStatus.CONFIRMED);
                lockedReq.setRespondedAt(LocalDateTime.now());
                paymentRequestRepository.save(lockedReq);
            } catch (Exception e) {
                log.warn("[AutoConfirmTransferJob] Lỗi khi tự động xác nhận paymentRequest {}: {}", req.getId(), e.getMessage());
            }
        }
    }
}
