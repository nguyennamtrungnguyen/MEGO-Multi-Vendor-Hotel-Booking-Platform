package com.mego.backend.customer.internal.service;

import com.mego.backend.booking.BookingInventoryService;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.payment.internal.entity.PaymentRequest;
import com.mego.backend.payment.internal.repository.PaymentRequestRepository;
import com.mego.backend.payment.internal.service.UnifiedNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Mỗi 30 giây:
 * 1. Hủy các đơn PENDING_PAYMENT đã quá hạn giữ chỗ (holdExpiresAt / holdUntil), hoàn tồn kho và thông báo khách hàng.
 * 2. Nhắc 1 lần cho đối tác nếu đơn AWAITING_PARTNER_CONFIRM đã quá hạn partnerRespondBy (không tự động hủy).
 * Mỗi phút hủy các đơn chờ thanh toán đã quá {@code holdUntil}, để phòng đang giữ được trả lại cho khách khác:
 * chưa thanh toán (UNPAID), khách sạn chưa xác nhận trong 24 giờ (AWAITING_CONFIRMATION) hoặc bị từ chối mà khách
 * không gửi lại (REJECTED).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingHoldExpiryJob {

    private final BookingRepository bookingRepository;
    private final BookingInventoryService bookingInventoryService;
    private final PaymentRequestRepository paymentRequestRepository;
    private final UnifiedNotificationService notificationService;

    @Scheduled(fixedDelayString = "${app.booking.hold-expiry-check-ms:30000}", initialDelay = 30000)
    @Transactional
    public void releaseExpiredHolds() {
        LocalDateTime now = LocalDateTime.now();

        List<Booking> expired = bookingRepository.findExpiredPendingBookings(BookingStatus.PENDING_PAYMENT, now);
        for (Booking b : expired) {
            try {
                Booking locked = bookingRepository.findByIdForUpdate(b.getId()).orElse(null);
                if (locked == null || locked.getStatus() != BookingStatus.PENDING_PAYMENT) {
                    continue;
                }
                locked.setStatus(BookingStatus.CANCELLED);
                locked.setCancelReason("Hết hạn thanh toán");
                locked.setCancellationReason("Hết hạn thanh toán");
                bookingInventoryService.release(locked);
                bookingRepository.save(locked);

                List<PaymentRequest> pendingReqs = paymentRequestRepository.findByBookingIdAndStatusIn(
                        locked.getId(), List.of(PaymentRequestStatus.PENDING));
                for (PaymentRequest pr : pendingReqs) {
                    pr.setStatus(PaymentRequestStatus.EXPIRED);
                    pr.setRespondedAt(now);
                    paymentRequestRepository.save(pr);
                }

                notificationService.notify(
                        NotificationRole.CUSTOMER,
                        locked.getUserId(),
                        "BOOKING_EXPIRED",
                        "Đơn đặt phòng đã hết hạn thanh toán",
                        "Đơn " + locked.getBookingCode() + " đã tự động hủy do hết thời gian giữ phòng.",
                        locked.getId()
                );
            } catch (Exception e) {
                log.warn("[BookingHoldExpiryJob] Không hủy được đơn hết hạn {}: {}", b.getBookingCode(), e.getMessage());
            }
        }

        List<Booking> overdue = bookingRepository.findOverduePartnerConfirmBookings(
                BookingStatus.AWAITING_PARTNER_CONFIRM, now);
        for (Booking b : overdue) {
            try {
                Booking locked = bookingRepository.findByIdForUpdate(b.getId()).orElse(null);
                if (locked == null || locked.getStatus() != BookingStatus.AWAITING_PARTNER_CONFIRM) {
                    continue;
                }

                // Nếu đã quá thời hạn phản hồi quá 15 phút mà đối tác vẫn chưa xác nhận: tự động hủy đơn và hoàn lại tồn phòng
                LocalDateTime partnerRespondBy = locked.getPartnerRespondBy();
                if (partnerRespondBy != null && now.isAfter(partnerRespondBy.plusMinutes(15))) {
                    locked.setStatus(BookingStatus.CANCELLED);
                    locked.setCancelReason("Quá hạn xác nhận của đối tác");
                    locked.setCancellationReason("Đối tác khách sạn quá hạn xác nhận đặt phòng");
                    bookingInventoryService.release(locked);
                    bookingRepository.save(locked);

                    List<PaymentRequest> pendingReqs = paymentRequestRepository.findByBookingIdAndStatusIn(
                            locked.getId(), List.of(PaymentRequestStatus.PENDING));
                    for (PaymentRequest pr : pendingReqs) {
                        pr.setStatus(PaymentRequestStatus.EXPIRED);
                        pr.setRespondedAt(now);
                        paymentRequestRepository.save(pr);
                    }

                    notificationService.notify(
                            NotificationRole.CUSTOMER,
                            locked.getUserId(),
                            "BOOKING_PARTNER_OVERDUE_CANCELLED",
                            "Đơn đặt phòng tự động hủy do đối tác quá hạn xác nhận",
                            "Đơn " + locked.getBookingCode() + " đã tự động hủy do đối tác không xác nhận kịp thời. Tồn phòng đã được hoàn lại.",
                            locked.getId()
                    );
                    continue;
                }

                if (Boolean.TRUE.equals(locked.getPartnerOverdueNotified())) {
                    continue;
                }
                locked.setPartnerOverdueNotified(true);
                bookingRepository.save(locked);

                if (locked.getHotelId() != null) {
                    try {
                        Long hotelIdLong = Long.parseLong(locked.getHotelId());
                        notificationService.notifyPartnerByHotelId(
                                hotelIdLong,
                                "PARTNER_RESPONSE_OVERDUE",
                                "Đơn chờ xác nhận đã quá hạn phản hồi",
                                "Đơn " + locked.getBookingCode() + " đã quá hạn xác nhận chuyển khoản. Vui lòng kiểm tra sớm.",
                                locked.getId()
                        );
                    } catch (NumberFormatException ignored) {
                    }
                }
            } catch (Exception e) {
                log.warn("[BookingHoldExpiryJob] Không gửi được nhắc quá hạn cho đơn {}: {}", b.getBookingCode(), e.getMessage());
            }
        }
    }
}
