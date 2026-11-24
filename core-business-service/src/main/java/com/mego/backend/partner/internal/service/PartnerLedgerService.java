package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.entity.BookingSurcharge;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.booking.internal.repository.BookingSurchargeRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.partner.internal.dto.RevenueTransactionDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Sổ giao dịch doanh thu của đối tác, tính từ đơn đặt phòng (không lưu bảng riêng nên luôn khớp với đơn).
 *
 * <ul>
 *   <li>Mỗi đơn sinh tối đa 1 giao dịch: {@code STAY} khi trả phòng (COMPLETED), {@code NO_SHOW} khi ghi không đến
 *       (tiền khách đã trả), {@code CANCELLATION_FEE} khi duyệt hủy có phí.</li>
 *   <li>Hoa hồng = commissionRate% × doanh thu (không tính phụ phí khách sạn thu trực tiếp).</li>
 *   <li>Khách thanh toán vào tài khoản MeGo; MeGo giữ tiền tới khi khách trả phòng (đơn COMPLETED), rồi trả cho khách sạn
 *       ngay trong ngày ghi nhận (đối soát T+{@value #SETTLEMENT_DAYS}, xem PartnerAutoPayoutJob).</li>
 *   <li>Ảnh hưởng tới ví = phần MeGo thu hộ − hoa hồng: đơn trả tại khách sạn ra số âm (khách sạn nợ hoa hồng).</li>
 * </ul>
 * Quy tắc giống hệt mock frontend ({@code partnerFinanceApi.ts}) để số liệu không đổi khi chuyển sang API thật.
 */
@Service
@RequiredArgsConstructor
public class PartnerLedgerService {

    public static final int SETTLEMENT_DAYS = 0;
    public static final String PAY_AT_HOTEL = "PAY_AT_HOTEL";
    public static final String BANK_TRANSFER = "BANK_TRANSFER";
    public static final String VNPAY = "VNPAY";

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final BookingRepository bookingRepository;
    private final BookingSurchargeRepository surchargeRepository;

    /** Giao dịch của các khách sạn (đã sắp xếp mới nhất trước). */
    @Transactional(readOnly = true)
    public List<RevenueTransactionDto> transactions(Collection<Hotel> hotels, BigDecimal commissionRate, LocalDate today) {
        List<String> keys = hotels.stream().flatMap(h -> PartnerAuthHelper.bookingHotelKeys(h).stream()).toList();
        if (keys.isEmpty()) return List.of();
        List<Booking> bookings = bookingRepository.findByHotelIdInOrderByCreatedAtDesc(keys);

        List<Long> completedIds = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.COMPLETED)
                .map(Booking::getId)
                .toList();
        Map<Long, BigDecimal> surcharges = completedIds.isEmpty() ? Map.of()
                : surchargeRepository.findByBookingIdIn(completedIds).stream()
                .filter(s -> s.getAmount() != null)
                .collect(Collectors.groupingBy(BookingSurcharge::getBookingId,
                        Collectors.reducing(BigDecimal.ZERO, BookingSurcharge::getAmount, BigDecimal::add)));

        BigDecimal rate = commissionRate != null ? commissionRate : new BigDecimal("15.00");
        return bookings.stream()
                .map(b -> toTransaction(b, surcharges.getOrDefault(b.getId(), BigDecimal.ZERO), rate, today))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(RevenueTransactionDto::getRecognizedOn).reversed()
                        .thenComparing(RevenueTransactionDto::getBookingId, Comparator.reverseOrder()))
                .toList();
    }

    /** Một đơn → tối đa 1 giao dịch; null nếu đơn chưa phát sinh doanh thu. */
    static RevenueTransactionDto toTransaction(Booking b, BigDecimal surchargeTotal, BigDecimal commissionRate, LocalDate today) {
        if (b == null || b.getStatus() == null) return null;
        String method = paymentMethodCode(b);
        boolean prepaidOnline = !PAY_AT_HOTEL.equals(method);

        String kind;
        LocalDate recognizedOn;
        BigDecimal gross;
        switch (b.getStatus()) {
            case COMPLETED -> {
                kind = "STAY";
                recognizedOn = b.getCheckedOutAt() != null ? b.getCheckedOutAt().toLocalDate() : b.getCheckOutDate();
                gross = nz(b.getTotal());
            }
            case NO_SHOW -> {
                kind = "NO_SHOW";
                recognizedOn = dateOf(b.getNoShowAt());
                gross = paidAmount(b, prepaidOnline);
            }
            case CANCELLED -> {
                if (nz(b.getCancellationPenalty()).signum() <= 0) return null;
                kind = "CANCELLATION_FEE";
                recognizedOn = dateOf(b.getCancellationDecidedAt());
                gross = nz(b.getCancellationPenalty());
            }
            default -> {
                return null;
            }
        }
        if (recognizedOn == null || gross.signum() <= 0) return null;

        boolean stay = "STAY".equals(kind);
        BigDecimal surcharge = stay ? nz(surchargeTotal) : BigDecimal.ZERO;
        BigDecimal commission = gross.multiply(nz(commissionRate)).divide(HUNDRED, 0, RoundingMode.HALF_UP);
        LocalDate settlesOn = recognizedOn.plusDays(SETTLEMENT_DAYS);

        return RevenueTransactionDto.builder()
                .bookingId(b.getId())
                .bookingCode(b.getBookingCode())
                .guestName(b.getGuestName() != null ? b.getGuestName() : b.getContactName())
                .roomTypeId(PartnerAuthHelper.parseNumericId(b.getRoomTypeId()))
                .roomTypeName(b.getRoomName())
                .kind(kind)
                .recognizedOn(recognizedOn.toString())
                .nights(stay ? Math.max(1, b.getNumberOfNights()) : 0)
                .paymentMethod(method)
                .grossAmount(gross)
                .discountAmount(stay ? nz(b.getDiscount()) : BigDecimal.ZERO)
                .surchargeAmount(surcharge)
                .commissionAmount(commission)
                .netAmount(gross.add(surcharge).subtract(commission))
                .collectedByMego(prepaidOnline ? gross : BigDecimal.ZERO)
                .settlementStatus(!settlesOn.isAfter(today) ? "SETTLED" : "PENDING")
                .settlesOn(settlesOn.toString())
                .build();
    }

    /**
     * Tiền MeGo đang giữ cho đơn đã thanh toán nhưng khách chưa trả phòng (đã trả − hoa hồng).
     * Khi khách trả phòng, khoản này thành doanh thu và được chuyển cho khách sạn.
     */
    static BigDecimal heldNet(Booking b, BigDecimal commissionRate) {
        if (b == null || b.getStatus() == null) return BigDecimal.ZERO;
        if (b.getStatus() != BookingStatus.CONFIRMED && b.getStatus() != BookingStatus.CHECKED_IN) return BigDecimal.ZERO;
        if (PAY_AT_HOTEL.equals(paymentMethodCode(b))) return BigDecimal.ZERO;
        BigDecimal paid = paidAmount(b, true);
        if (paid.signum() <= 0) return BigDecimal.ZERO;
        BigDecimal commission = paid.multiply(nz(commissionRate)).divide(HUNDRED, 0, RoundingMode.HALF_UP);
        return paid.subtract(commission);
    }

    /** Tổng tiền MeGo đang giữ hộ các khách sạn (đơn đã thanh toán, khách chưa trả phòng). */
    @Transactional(readOnly = true)
    public BigDecimal heldBalance(Collection<Hotel> hotels, BigDecimal commissionRate) {
        List<String> keys = hotels.stream().flatMap(h -> PartnerAuthHelper.bookingHotelKeys(h).stream()).toList();
        if (keys.isEmpty()) return BigDecimal.ZERO;
        BigDecimal rate = commissionRate != null ? commissionRate : new BigDecimal("15.00");
        return bookingRepository.findByHotelIdInOrderByCreatedAtDesc(keys).stream()
                .map(b -> heldNet(b, rate))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Phần giao dịch cộng/trừ vào ví: MeGo thu hộ − hoa hồng. */
    public static BigDecimal walletDelta(RevenueTransactionDto tx) {
        return nz(tx.getCollectedByMego()).subtract(nz(tx.getCommissionAmount()));
    }

    /**
     * Mã phương thức thanh toán chuẩn (VNPAY / BANK_TRANSFER / PAY_AT_HOTEL) từ đơn.
     * Cột {@code payment_method} đang lưu nhãn tiếng Việt do khách chọn ("Thanh toán tại khách sạn", "Chuyển khoản", ...).
     * Kiểm "chuyển khoản" trước: chữ "khoản" chứa "kh" nên kiểm theo "kh" sẽ nhầm thành trả tại khách sạn.
     */
    public static String paymentMethodCode(Booking b) {
        String raw = b.getPaymentMethod() == null ? "" : stripAccents(b.getPaymentMethod()).toLowerCase(Locale.ROOT);
        if (raw.contains("bank_transfer") || raw.contains("chuyen khoan") || raw.contains("transfer")) return BANK_TRANSFER;
        if (b.isPayAtHotel() || raw.contains("pay_at_hotel") || raw.contains("tai khach san") || raw.contains("at hotel")) {
            return PAY_AT_HOTEL;
        }
        return VNPAY;
    }

    /** Tiền khách đã trả: đơn trả trước đã thanh toán mà chưa ghi paidAmount thì coi như trả đủ. */
    private static BigDecimal paidAmount(Booking b, boolean prepaidOnline) {
        if (b.getPaidAmount() != null && b.getPaidAmount().signum() > 0) return b.getPaidAmount();
        if (prepaidOnline && "PAID".equalsIgnoreCase(b.getPaymentStatus())) return nz(b.getTotal());
        return BigDecimal.ZERO;
    }

    static String stripAccents(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D');
    }

    private static LocalDate dateOf(LocalDateTime t) {
        return t != null ? t.toLocalDate() : null;
    }

    static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }
}
