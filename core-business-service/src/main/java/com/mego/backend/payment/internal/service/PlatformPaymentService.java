package com.mego.backend.payment.internal.service;

import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.BookingInventoryService;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.customer.internal.entity.PointHistory;
import com.mego.backend.customer.internal.repository.PointHistoryRepository;
import com.mego.backend.payment.internal.domain.NotificationRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.mego.backend.booking.BookingDecisionEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Dòng tiền qua nền tảng: khách thanh toán vào tài khoản của MeGo (không chuyển thẳng cho khách sạn).
 * MeGo giữ tiền cho tới khi khách trả phòng (đơn COMPLETED), sau đó trả cho khách sạn phần doanh thu
 * trừ hoa hồng (xem PartnerAutoPayoutJob). Khách sạn không phải xác nhận đã nhận tiền.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformPaymentService {

    private final BookingRepository bookingRepository;
    private final BookingInventoryService bookingInventoryService;
    private final UnifiedNotificationService notificationService;
    private final UserRepository userRepository;
    private final PointHistoryRepository pointHistoryRepository;

    @Value("${mego.payment.platform-account.bank-code:VCB}")
    private String bankCode;

    @Value("${mego.payment.platform-account.bank-name:Vietcombank (MeGo)}")
    private String bankName;

    @Value("${mego.payment.platform-account.account-no:1903000000001}")
    private String accountNo;

    @Value("${mego.payment.platform-account.account-name:CONG TY MEGO}")
    private String accountName;

    public String bankCode() { return bankCode; }
    public String bankName() { return bankName; }
    public String accountNo() { return accountNo; }
    public String accountName() { return accountName; }

    /**
     * MeGo đã nhận tiền của khách: đơn → CONFIRMED + PAID, phòng giữ chuyển thành đã bán, cộng điểm, báo khách
     * và báo khách sạn có đơn mới (tiền đang do MeGo giữ). An toàn khi gọi lặp: đơn đã PAID thì bỏ qua.
     * Người gọi phải đã khóa đơn (findByIdForUpdate).
     */
    public void confirmReceived(Booking booking) {
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT
                && booking.getStatus() != BookingStatus.AWAITING_PARTNER_CONFIRM) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus("PAID");
        booking.setConfirmedAt(now);
        booking.setPaidAmount(booking.getTotal());
        booking.setHoldUntil(null);
        booking.setHoldExpiresAt(null);
        bookingInventoryService.markSold(booking);
        bookingRepository.save(booking);

        awardLoyaltyPoints(booking);

        notificationService.notify(
                NotificationRole.CUSTOMER,
                booking.getUserId(),
                "BOOKING_CONFIRMED",
                "Đặt phòng thành công",
                "MeGo đã nhận thanh toán cho đơn " + booking.getBookingCode() + ". Đặt phòng của bạn đã được xác nhận.",
                booking.getId()
        );
        Long hotelId = parseHotelId(booking.getHotelId());
        if (hotelId != null) {
            notificationService.notifyPartnerByHotelId(
                    hotelId,
                    "BOOKING_PAID",
                    "Đơn mới đã thanh toán qua MeGo",
                    "Đơn " + booking.getBookingCode() + " đã được thanh toán. MeGo đang giữ tiền và sẽ chuyển cho khách sạn sau khi khách trả phòng.",
                    booking.getId()
            );
        }
        log.info("[PlatformPayment] MeGo đã nhận thanh toán đơn {}", booking.getBookingCode());
    }

    /** Khách sạn duyệt hủy kèm số tiền hoàn → MeGo phải hoàn cho khách: báo admin để xử lý trong hàng đợi hoàn tiền. */
    @EventListener
    public void onBookingDecision(BookingDecisionEvent event) {
        if (event.type() == BookingDecisionEvent.Type.REFUND_COMPLETED) {
            notifyPartnerRefundCompleted(event);
            return;
        }
        if (event.type() != BookingDecisionEvent.Type.CANCELLATION_APPROVED
                || event.amount() == null || event.amount().signum() <= 0) {
            return;
        }
        try {
            notificationService.notifyAllAdmins(
                    "REFUND_REQUESTED",
                    "Có khoản cần hoàn tiền cho khách",
                    "Đơn " + event.bookingCode() + ": khách sạn đã duyệt hủy, MeGo cần hoàn "
                            + String.format("%,d", event.amount().longValue()) + "đ cho khách. Xử lý tại Hoàn tiền.",
                    event.bookingId());
        } catch (Exception e) {
            log.warn("[PlatformPayment] Không gửi được thông báo hoàn tiền cho admin: {}", e.getMessage());
        }
    }

    /** Admin đã hoàn tiền cho khách → báo khách sạn để đối soát. */
    private void notifyPartnerRefundCompleted(BookingDecisionEvent event) {
        try {
            bookingRepository.findById(event.bookingId()).ifPresent(b -> {
                Long hotelId = parseHotelId(b.getHotelId());
                if (hotelId == null) return;
                String ref = event.note() == null || event.note().isBlank() ? "" : " Mã tham chiếu: " + event.note().trim() + ".";
                notificationService.notifyPartnerByHotelId(
                        hotelId,
                        "REFUND_COMPLETED",
                        "MeGo đã hoàn tiền cho khách",
                        "Đơn " + event.bookingCode() + ": MeGo đã hoàn " + String.format("%,d", event.amount() == null ? 0L : event.amount().longValue())
                                + "đ cho khách." + ref,
                        b.getId());
            });
        } catch (Exception e) {
            log.warn("[PlatformPayment] Không gửi được thông báo hoàn tiền xong cho khách sạn: {}", e.getMessage());
        }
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

    private static Long parseHotelId(String raw) {
        try {
            return raw == null ? null : Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
