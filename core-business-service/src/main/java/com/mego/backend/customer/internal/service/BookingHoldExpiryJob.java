package com.mego.backend.customer.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Mỗi phút hủy các đơn chờ thanh toán chưa trả tiền đã quá {@code holdUntil}, để phòng đang giữ
 * được trả lại cho khách khác. Đơn chuyển khoản (paymentStatus = PENDING) không bị hủy tự động.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingHoldExpiryJob {

    private final BookingRepository bookingRepository;
    private final CustomerService customerService;

    @Scheduled(fixedDelayString = "${app.booking.hold-expiry-check-ms:60000}", initialDelay = 30000)
    public void releaseExpiredHolds() {
        List<Booking> expired = bookingRepository.findByStatusAndPaymentStatusAndHoldUntilBefore(
                BookingStatus.PENDING_PAYMENT, "UNPAID", LocalDateTime.now());
        for (Booking booking : expired) {
            try {
                customerService.expireHold(booking);
            } catch (Exception e) {
                log.warn("[BookingHoldExpiryJob] Không hủy được đơn hết hạn {}: {}", booking.getBookingCode(), e.getMessage());
            }
        }
    }
}
