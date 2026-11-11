package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.entity.BookingSurcharge;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.booking.internal.repository.BookingSurchargeRepository;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.payment.internal.domain.PayoutStatus;
import com.mego.backend.payment.internal.entity.Payout;
import com.mego.backend.payment.internal.repository.PayoutRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerFinanceService {

    private final BookingRepository bookingRepository;
    private final BookingSurchargeRepository surchargeRepository;
    private final PayoutRepository payoutRepository;
    private final PartnerAuthHelper authHelper;

    @Transactional(readOnly = true)
    public RevenueReportDto getRevenueReport(Long hotelId, String fromStr, String toStr, Long roomTypeId, String paymentMethod) {
        authHelper.requirePermission(PartnerPermission.FINANCE_REPORT_VIEW);
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        BigDecimal commRate = profile != null ? profile.getCommissionRate() : new BigDecimal("15.00");

        List<Booking> bookings = bookingRepository.findByHotelIdInOrderByCreatedAtDesc(PartnerAuthHelper.bookingHotelKeys(authHelper.requireOwnedHotel(hotelId)));
        List<RevenueTransactionDto> txs = new ArrayList<>();

        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalSurcharges = BigDecimal.ZERO;
        int completedStays = 0;

        for (Booking b : bookings) {
            if (b.getStatus() == BookingStatus.COMPLETED) {
                completedStays++;
                BigDecimal gross = b.getTotal() != null ? b.getTotal() : BigDecimal.ZERO;
                totalGross = totalGross.add(gross);

                List<BookingSurcharge> surcharges = surchargeRepository.findByBookingId(b.getId());
                BigDecimal surTotal = surcharges.stream()
                        .map(BookingSurcharge::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                totalSurcharges = totalSurcharges.add(surTotal);

                BigDecimal comm = gross.multiply(commRate).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP);
                BigDecimal net = gross.add(surTotal).subtract(comm);

                String date = b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : LocalDate.now().toString();

                Long rtid = null;
                rtid = PartnerAuthHelper.parseNumericId(b.getRoomTypeId());

                txs.add(RevenueTransactionDto.builder()
                        .bookingId(b.getId())
                        .bookingCode(b.getBookingCode())
                        .guestName(b.getGuestName() != null ? b.getGuestName() : b.getContactName())
                        .roomTypeId(rtid)
                        .roomTypeName(b.getRoomName() != null ? b.getRoomName() : "Hạng phòng tiêu chuẩn")
                        .kind("STAY")
                        .recognizedOn(date)
                        .nights(b.getNumberOfNights() > 0 ? b.getNumberOfNights() : 1)
                        .paymentMethod(b.getPaymentMethod() != null ? b.getPaymentMethod() : "PAY_AT_HOTEL")
                        .grossAmount(gross)
                        .discountAmount(b.getDiscount() != null ? b.getDiscount() : BigDecimal.ZERO)
                        .surchargeAmount(surTotal)
                        .commissionAmount(comm)
                        .netAmount(net)
                        .collectedByMego(gross)
                        .settlementStatus("SETTLED")
                        .settlesOn(date)
                        .build());
            }
        }

        BigDecimal totalComm = totalGross.multiply(commRate).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP);
        BigDecimal totalNet = totalGross.add(totalSurcharges).subtract(totalComm);

        BigDecimal adr = completedStays > 0 ? totalGross.divide(new BigDecimal(completedStays), 0, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal revpar = completedStays > 0 ? totalGross.divide(new BigDecimal(completedStays * 10), 0, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        List<RevenueSeriesPoint> byDay = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            byDay.add(RevenueSeriesPoint.builder()
                    .key(d.toString())
                    .label(d.getDayOfMonth() + "/" + d.getMonthValue())
                    .grossAmount(totalGross.divide(new BigDecimal("7"), 0, RoundingMode.HALF_UP))
                    .commissionAmount(totalComm.divide(new BigDecimal("7"), 0, RoundingMode.HALF_UP))
                    .netAmount(totalNet.divide(new BigDecimal("7"), 0, RoundingMode.HALF_UP))
                    .bookings(Math.max(1, completedStays / 7))
                    .build());
        }

        return RevenueReportDto.builder()
                .from(fromStr)
                .to(toStr)
                .commissionRate(commRate)
                .grossAmount(totalGross)
                .commissionAmount(totalComm)
                .netAmount(totalNet)
                .surchargeAmount(totalSurcharges)
                .completedStays(completedStays)
                .adr(adr)
                .revpar(revpar)
                .occupancyPct(68.5)
                .grossChangePct(12.4)
                .byDay(byDay)
                .byWeek(List.of())
                .byRoomType(List.of())
                .transactions(txs)
                .build();
    }

    @Transactional(readOnly = true)
    public WalletSummaryDto getWalletSummary() {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        BigDecimal commRate = profile != null ? profile.getCommissionRate() : new BigDecimal("15.00");

        PayoutAccountDto acc = PayoutAccountDto.builder()
                .bankName(profile != null ? profile.getBankName() : "Vietcombank")
                .bankAccountNumber(profile != null ? profile.getBankAccountNumber() : "0041000888999")
                .bankAccountHolder(profile != null ? profile.getBankAccountHolder() : "CONG TY CP NGHI DUONG BIEN DONG")
                .commissionRate(commRate)
                .build();

        return WalletSummaryDto.builder()
                .availableBalance(new BigDecimal("45600000"))
                .pendingBalance(new BigDecimal("12400000"))
                .inProgressPayouts(new BigDecimal("0"))
                .paidThisMonth(new BigDecimal("25000000"))
                .minPayout(new BigDecimal("200000"))
                .dailyLimit(new BigDecimal("500000000"))
                .requestedToday(BigDecimal.ZERO)
                .account(acc)
                .build();
    }

    @Transactional(readOnly = true)
    public List<PayoutDto> listPayouts() {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        List<Payout> payouts = payoutRepository.findByPartnerProfileIdOrderByRequestedAtDesc(profile.getId());
        return payouts.stream().map(this::toPayoutDto).collect(Collectors.toList());
    }

    @Transactional
    public PayoutDto requestPayout(PayoutRequest req) {
        if (req.getAmount() == null || req.getAmount().compareTo(new BigDecimal("200000")) < 0) {
            throw new BadRequestException("Số tiền rút tối thiểu 200.000 ₫.");
        }

        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        String code = "PO-" + System.currentTimeMillis() % 1000000;

        Payout p = Payout.builder()
                .code(code)
                .partnerProfileId(profile.getId())
                .amount(req.getAmount())
                .status(PayoutStatus.PENDING)
                .requestedAt(LocalDateTime.now())
                .bankName(profile.getBankName())
                .bankAccountMasked(mask(profile.getBankAccountNumber()))
                .accountHolder(profile.getBankAccountHolder())
                .note(req.getNote())
                .build();

        Payout saved = payoutRepository.save(p);
        return toPayoutDto(saved);
    }

    @Transactional
    public PayoutDto cancelPayout(Long payoutId) {
        Payout p = payoutRepository.findById(payoutId)
                .orElseThrow(() -> new ResourceNotFoundException("Payout", "id", payoutId));
        authHelper.assertSameProfile(p.getPartnerProfileId());

        if (p.getStatus() != PayoutStatus.PENDING) {
            throw new BadRequestException("Chỉ có thể hủy lệnh rút đang ở trạng thái PENDING.");
        }

        p.setStatus(PayoutStatus.REJECTED);
        p.setRejectReason("Đối tác đã hủy lệnh.");
        payoutRepository.save(p);
        return toPayoutDto(p);
    }

    private String mask(String num) {
        if (num == null || num.length() < 4) return "****";
        return "****" + num.substring(num.length() - 4);
    }

    private PayoutDto toPayoutDto(Payout p) {
        return PayoutDto.builder()
                .id(p.getId())
                .code(p.getCode())
                .amount(p.getAmount())
                .status(p.getStatus())
                .requestedAt(p.getRequestedAt())
                .processedAt(p.getProcessedAt())
                .bankName(p.getBankName())
                .bankAccountMasked(p.getBankAccountMasked())
                .accountHolder(p.getAccountHolder())
                .note(p.getNote())
                .referenceCode(p.getReferenceCode())
                .rejectReason(p.getRejectReason())
                .build();
    }
}

