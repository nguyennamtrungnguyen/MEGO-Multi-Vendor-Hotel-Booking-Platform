package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.partner.internal.dto.PayoutAccountDto;
import com.mego.backend.partner.internal.dto.RevenueTransactionDto;
import com.mego.backend.partner.internal.dto.WalletSummaryDto;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.payment.internal.domain.PayoutStatus;
import com.mego.backend.payment.internal.entity.Payout;
import com.mego.backend.shared.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sổ giao dịch, ví và lệnh rút của đối tác (Đợt B). */
class PartnerLedgerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 11);
    private static final BigDecimal RATE = new BigDecimal("15.00");

    private static Booking booking(long id, BookingStatus status, String method, String total) {
        Booking b = Booking.builder()
                .bookingCode("MG" + id)
                .hotelId("2")
                .roomTypeId("room-5")
                .roomName("Deluxe")
                .status(status)
                .paymentMethod(method)
                .paymentStatus("PAID")
                .numberOfNights(2)
                .total(new BigDecimal(total))
                .checkOutDate(TODAY.minusDays(5))
                .build();
        b.setId(id);
        return b;
    }

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void stayIsRecognizedOnCheckoutWithCommissionAndSettlesImmediately() {
        Booking b = booking(1, BookingStatus.COMPLETED, "Thẻ Quốc tế (Credit / Debit Card)", "2000000");
        b.setCheckedOutAt(TODAY.minusDays(2).atTime(11, 0));
        RevenueTransactionDto tx = PartnerLedgerService.toTransaction(b, bd("100000"), RATE, TODAY);

        assertThat(tx.getKind()).isEqualTo("STAY");
        assertThat(tx.getRecognizedOn()).isEqualTo(TODAY.minusDays(2).toString());
        assertThat(tx.getCommissionAmount()).isEqualByComparingTo("300000");
        assertThat(tx.getNetAmount()).isEqualByComparingTo("1800000"); // 2.000.000 + 100.000 phụ phí − 300.000
        assertThat(tx.getCollectedByMego()).isEqualByComparingTo("2000000");
        assertThat(tx.getRoomTypeId()).isEqualTo(5L);
        assertThat(tx.getPaymentMethod()).isEqualTo("VNPAY");
        // Khách trả phòng xong là MeGo chuyển tiền cho khách sạn ngay trong ngày (T+0)
        assertThat(tx.getSettlementStatus()).isEqualTo("SETTLED");
        assertThat(tx.getSettlesOn()).isEqualTo(TODAY.minusDays(2).toString());

        b.setCheckedOutAt(TODAY.atTime(11, 0));
        assertThat(PartnerLedgerService.toTransaction(b, BigDecimal.ZERO, RATE, TODAY).getSettlementStatus()).isEqualTo("SETTLED");
    }

    @Test
    void payAtHotelStayGivesNegativeWalletDelta() {
        Booking b = booking(2, BookingStatus.COMPLETED, "Thanh toán tại khách sạn", "1000000");
        b.setPayAtHotel(true);
        RevenueTransactionDto tx = PartnerLedgerService.toTransaction(b, BigDecimal.ZERO, RATE, TODAY);

        assertThat(tx.getPaymentMethod()).isEqualTo("PAY_AT_HOTEL");
        assertThat(tx.getCollectedByMego()).isEqualByComparingTo("0");
        assertThat(PartnerLedgerService.walletDelta(tx)).isEqualByComparingTo("-150000");
    }

    @Test
    void noShowAndCancellationFeeAreRecognizedButPlainCancellationIsNot() {
        Booking noShow = booking(3, BookingStatus.NO_SHOW, "VNPay", "1500000");
        noShow.setNoShowAt(TODAY.minusDays(1).atTime(23, 0));
        RevenueTransactionDto tx = PartnerLedgerService.toTransaction(noShow, bd("50000"), RATE, TODAY);
        assertThat(tx.getKind()).isEqualTo("NO_SHOW");
        assertThat(tx.getGrossAmount()).isEqualByComparingTo("1500000"); // trả trước đã thanh toán → coi như trả đủ
        assertThat(tx.getSurchargeAmount()).isEqualByComparingTo("0");
        assertThat(tx.getNights()).isZero();

        Booking fee = booking(4, BookingStatus.CANCELLED, "VNPay", "1500000");
        fee.setCancellationPenalty(bd("300000"));
        fee.setCancellationDecidedAt(LocalDateTime.of(TODAY.minusDays(10), java.time.LocalTime.NOON));
        RevenueTransactionDto feeTx = PartnerLedgerService.toTransaction(fee, BigDecimal.ZERO, RATE, TODAY);
        assertThat(feeTx.getKind()).isEqualTo("CANCELLATION_FEE");
        assertThat(feeTx.getGrossAmount()).isEqualByComparingTo("300000");

        Booking free = booking(5, BookingStatus.CANCELLED, "VNPay", "1500000");
        assertThat(PartnerLedgerService.toTransaction(free, BigDecimal.ZERO, RATE, TODAY)).isNull();
        assertThat(PartnerLedgerService.toTransaction(booking(6, BookingStatus.CONFIRMED, "VNPay", "1"), BigDecimal.ZERO, RATE, TODAY)).isNull();
    }

    @Test
    void bankTransferIsNotMistakenForPayAtHotel() {
        // "Chuyển khoản" chứa "kh": trước đây bị nhận nhầm thành trả tại khách sạn
        assertThat(PartnerLedgerService.paymentMethodCode(booking(7, BookingStatus.COMPLETED, "Chuyển khoản ngân hàng", "1"))).isEqualTo("BANK_TRANSFER");
        assertThat(PartnerLedgerService.paymentMethodCode(booking(8, BookingStatus.COMPLETED, "Thanh toán tại khách sạn", "1"))).isEqualTo("PAY_AT_HOTEL");
        assertThat(PartnerLedgerService.paymentMethodCode(booking(9, BookingStatus.COMPLETED, "Ví điện tử (MoMo / ZaloPay)", "1"))).isEqualTo("VNPAY");
    }

    @Test
    void paidOrderIsHeldByMeGoUntilGuestChecksOut() {
        Booking confirmed = booking(10, BookingStatus.CONFIRMED, "Chuyển khoản ngân hàng", "2000000");
        confirmed.setPaidAmount(bd("2000000"));
        assertThat(PartnerLedgerService.heldNet(confirmed, RATE)).isEqualByComparingTo("1700000"); // 2.000.000 − 15%

        Booking inHouse = booking(11, BookingStatus.CHECKED_IN, "Thẻ Quốc tế (Credit / Debit Card)", "1000000");
        assertThat(PartnerLedgerService.heldNet(inHouse, RATE)).isEqualByComparingTo("850000"); // chưa ghi paidAmount: coi như trả đủ

        // Khách trả phòng rồi thì thành doanh thu, không còn là tiền đang giữ
        assertThat(PartnerLedgerService.heldNet(booking(12, BookingStatus.COMPLETED, "Chuyển khoản", "1000000"), RATE)).isEqualByComparingTo("0");
        // Chưa thanh toán thì MeGo chưa giữ gì
        Booking unpaid = booking(13, BookingStatus.PENDING_PAYMENT, "Chuyển khoản", "1000000");
        unpaid.setPaymentStatus("UNPAID");
        assertThat(PartnerLedgerService.heldNet(unpaid, RATE)).isEqualByComparingTo("0");
        // Đơn trả tại khách sạn (cũ) không do MeGo giữ tiền
        Booking atHotel = booking(14, BookingStatus.CONFIRMED, "Thanh toán tại khách sạn", "1000000");
        atHotel.setPayAtHotel(true);
        assertThat(PartnerLedgerService.heldNet(atHotel, RATE)).isEqualByComparingTo("0");
    }

    @Test
    void autoPayoutSendsWholeAvailableBalanceOnlyWhenBankAccountExists() {
        PartnerProfile withBank = PartnerProfile.builder().bankName("VCB").bankAccountNumber("0041000888999").build();
        PartnerProfile noBank = PartnerProfile.builder().build();

        assertThat(PartnerFinanceService.autoPayoutAmount(wallet("3450000", "0", "x"), withBank)).isEqualByComparingTo("3450000");
        // Không có số dư dương → không chuyển (ví âm vì hoa hồng đơn trả tại khách sạn cũng không chuyển)
        assertThat(PartnerFinanceService.autoPayoutAmount(wallet("0", "0", "x"), withBank)).isNull();
        assertThat(PartnerFinanceService.autoPayoutAmount(wallet("-300000", "0", "x"), withBank)).isNull();
        // Chưa khai báo tài khoản ngân hàng → tiền ở lại ví
        assertThat(PartnerFinanceService.autoPayoutAmount(wallet("3450000", "0", "x"), noBank)).isNull();
    }

    private static RevenueTransactionDto tx(String status, String collected, String commission) {
        return RevenueTransactionDto.builder().settlementStatus(status)
                .collectedByMego(bd(collected)).commissionAmount(bd(commission)).build();
    }

    private static Payout payout(PayoutStatus status, String amount, LocalDateTime requestedAt, LocalDateTime processedAt) {
        return Payout.builder().status(status).amount(bd(amount)).requestedAt(requestedAt).processedAt(processedAt).build();
    }

    @Test
    void walletSubtractsActivePayoutsAndIgnoresRejected() {
        PartnerProfile profile = PartnerProfile.builder().bankName("VCB").bankAccountNumber("0041000888999")
                .bankAccountHolder("A").commissionRate(RATE).build();
        List<RevenueTransactionDto> txs = List.of(
                tx("SETTLED", "10000000", "1500000"),
                tx("SETTLED", "0", "300000"),      // trả tại khách sạn: nợ hoa hồng
                tx("PENDING", "2000000", "300000"));
        LocalDateTime now = TODAY.atTime(9, 0);
        List<Payout> payouts = List.of(
                payout(PayoutStatus.PAID, "3000000", now.minusDays(3), now.minusDays(2)),
                payout(PayoutStatus.PENDING, "1000000", now, null),
                payout(PayoutStatus.REJECTED, "5000000", now, now));

        WalletSummaryDto w = PartnerFinanceService.summarize(txs, payouts, profile, TODAY);

        assertThat(w.getAvailableBalance()).isEqualByComparingTo("4200000"); // 8.500.000 − 300.000 − (3.000.000 + 1.000.000)
        assertThat(w.getPendingBalance()).isEqualByComparingTo("1700000");
        assertThat(w.getInProgressPayouts()).isEqualByComparingTo("1000000");
        assertThat(w.getPaidThisMonth()).isEqualByComparingTo("3000000");
        assertThat(w.getRequestedToday()).isEqualByComparingTo("1000000");
    }

    private static WalletSummaryDto wallet(String available, String requestedToday, String account) {
        return WalletSummaryDto.builder()
                .availableBalance(bd(available))
                .requestedToday(bd(requestedToday))
                .account(PayoutAccountDto.builder().bankAccountNumber(account).build())
                .build();
    }

    @Test
    void payoutRulesBalanceMinimumDailyLimitAndBankAccount() {
        WalletSummaryDto ok = wallet("5000000", "0", "0041000888999");
        PartnerFinanceService.validatePayout(bd("1000000"), "", ok);

        assertThatThrownBy(() -> PartnerFinanceService.validatePayout(bd("199999"), "", ok)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PartnerFinanceService.validatePayout(bd("300000.5"), "", ok)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PartnerFinanceService.validatePayout(bd("5000001"), "", ok))
                .hasMessageContaining("vượt số dư");
        assertThatThrownBy(() -> PartnerFinanceService.validatePayout(bd("1000000"), "", wallet("900000000", "499500000", "1")))
                .hasMessageContaining("hạn mức");
        assertThatThrownBy(() -> PartnerFinanceService.validatePayout(bd("1000000"), "", wallet("5000000", "0", null)))
                .hasMessageContaining("tài khoản ngân hàng");
        assertThatThrownBy(() -> PartnerFinanceService.validatePayout(bd("1000000"), "x".repeat(201), ok))
                .hasMessageContaining("200");
    }
}
