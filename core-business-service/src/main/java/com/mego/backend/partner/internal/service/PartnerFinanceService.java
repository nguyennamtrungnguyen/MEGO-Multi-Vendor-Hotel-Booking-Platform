package com.mego.backend.partner.internal.service;

import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Doanh thu, ví và rút tiền của đối tác. Mọi con số tính từ sổ giao dịch {@link PartnerLedgerService}
 * (từ đơn thật) và lệnh rút trong {@code payment_payouts}; không còn số viết cứng.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerFinanceService {

    public static final BigDecimal MIN_PAYOUT = new BigDecimal("200000");
    public static final BigDecimal DAILY_PAYOUT_LIMIT = new BigDecimal("500000000");
    static final int MAX_REPORT_DAYS = 366;
    private static final int MAX_NOTE_LENGTH = 200;
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter CODE_DATE = DateTimeFormatter.ofPattern("yyMMdd");

    private final PartnerLedgerService ledgerService;
    private final PayoutRepository payoutRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final PartnerAuthHelper authHelper;
    private final com.mego.backend.payment.internal.service.UnifiedNotificationService notificationService;

    // ── Báo cáo doanh thu ────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public RevenueReportDto getRevenueReport(Long hotelId, String fromStr, String toStr, Long roomTypeId, String paymentMethod) {
        authHelper.requirePermission(PartnerPermission.FINANCE_REPORT_VIEW);
        Hotel hotel = authHelper.requireOwnedHotel(hotelId);
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        LocalDate today = LocalDate.now();

        LocalDate to = toStr == null || toStr.isBlank() ? today : parseDate(toStr);
        LocalDate from = fromStr == null || fromStr.isBlank() ? to.minusDays(29) : parseDate(fromStr);
        if (from.isAfter(to)) throw new BadRequestException("Khoảng thời gian không hợp lệ.");
        long dayCount = ChronoUnit.DAYS.between(from, to) + 1;
        if (dayCount > MAX_REPORT_DAYS) throw new BadRequestException("Chỉ xem tối đa " + MAX_REPORT_DAYS + " ngày mỗi lần.");
        String method = paymentMethod == null || paymentMethod.isBlank() ? null : paymentMethod.trim().toUpperCase(Locale.ROOT);

        BigDecimal rate = commissionRate(profile);
        Predicate<RevenueTransactionDto> matches = tx ->
                (roomTypeId == null || roomTypeId.equals(tx.getRoomTypeId()))
                        && (method == null || method.equals(tx.getPaymentMethod()));
        List<RevenueTransactionDto> all = ledgerService.transactions(List.of(hotel), rate, today).stream().filter(matches).toList();
        List<RevenueTransactionDto> txs = all.stream().filter(tx -> inRange(tx, from, to)).toList();

        LocalDate prevFrom = from.minusDays(dayCount);
        LocalDate prevTo = from.minusDays(1);
        BigDecimal previousGross = sum(all.stream().filter(tx -> inRange(tx, prevFrom, prevTo)).toList(), RevenueTransactionDto::getGrossAmount);
        BigDecimal gross = sum(txs, RevenueTransactionDto::getGrossAmount);

        List<RevenueTransactionDto> stays = txs.stream().filter(tx -> "STAY".equals(tx.getKind())).toList();
        BigDecimal stayRevenue = sum(stays, RevenueTransactionDto::getGrossAmount);
        long soldNights = stays.stream().mapToLong(RevenueTransactionDto::getNights).sum();

        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(hotel.getId()).stream()
                .filter(rt -> roomTypeId == null || roomTypeId.equals(rt.getId()))
                .sorted(Comparator.comparing(RoomType::getId))
                .toList();
        long availableNights = availableNights(roomTypes, elapsedDays(from, to, today));

        List<RevenueSeriesPoint> byDay = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            LocalDate day = d;
            byDay.add(point(day.toString(), day.format(DAY_MONTH), txs.stream().filter(tx -> tx.getRecognizedOn().equals(day.toString())).toList()));
        }
        List<RevenueSeriesPoint> byWeek = new ArrayList<>();
        for (LocalDate start = weekStart(from); !start.isAfter(to); start = start.plusWeeks(1)) {
            LocalDate ws = start;
            byWeek.add(point(ws.toString(), "Tuần " + (ws.isBefore(from) ? from : ws).format(DAY_MONTH),
                    txs.stream().filter(tx -> weekStart(LocalDate.parse(tx.getRecognizedOn())).equals(ws)).toList()));
        }
        List<RevenueSeriesPoint> byRoomType = roomTypes.stream()
                .map(rt -> point(String.valueOf(rt.getId()), rt.getName(), txs.stream().filter(tx -> rt.getId().equals(tx.getRoomTypeId())).toList()))
                .toList();

        return RevenueReportDto.builder()
                .from(from.toString())
                .to(to.toString())
                .commissionRate(rate)
                .grossAmount(gross)
                .commissionAmount(sum(txs, RevenueTransactionDto::getCommissionAmount))
                .netAmount(sum(txs, RevenueTransactionDto::getNetAmount))
                .surchargeAmount(sum(txs, RevenueTransactionDto::getSurchargeAmount))
                .completedStays(stays.size())
                .adr(adr(stayRevenue, soldNights))
                .revpar(revpar(stayRevenue, availableNights))
                .occupancyPct(availableNights > 0 ? Math.min(100.0, Math.round(soldNights * 1000.0 / availableNights) / 10.0) : 0.0)
                .grossChangePct(previousGross.signum() > 0
                        ? gross.subtract(previousGross).multiply(BigDecimal.valueOf(1000)).divide(previousGross, 0, RoundingMode.HALF_UP).doubleValue() / 10.0
                        : null)
                .byDay(byDay)
                .byWeek(byWeek)
                .byRoomType(byRoomType)
                .transactions(txs)
                .build();
    }

    // ── Ví & rút tiền (chỉ chủ cơ sở: AppConfig chặn PARTNER_STAFF ở /wallet, /payouts/**) ──────────

    @Transactional(readOnly = true)
    public WalletSummaryDto getWalletSummary() {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        return wallet(profile, LocalDate.now());
    }

    /** Tài khoản ngân hàng nhận tiền hiện tại của đối tác (chủ cơ sở). */
    @Transactional(readOnly = true)
    public PayoutAccountDto getPayoutAccount() {
        authHelper.requirePermission(PartnerPermission.FINANCE_PAYOUT);
        return accountOf(authHelper.getCurrentPartnerProfile());
    }

    /**
     * Chủ cơ sở đổi tài khoản nhận tiền. Lệnh chi đã tạo giữ nguyên tài khoản tại thời điểm tạo
     * (đã chụp vào lệnh); các lần MeGo tự chuyển sau đó dùng tài khoản mới.
     */
    @Transactional
    public PayoutAccountDto updatePayoutAccount(PayoutAccountRequest req) {
        authHelper.requirePermission(PartnerPermission.FINANCE_PAYOUT);
        PayoutAccountRequest account = normalizeAccount(req);
        Long profileId = authHelper.getCurrentPartnerProfile().getId();
        PartnerProfile profile = partnerProfileRepository.findByIdForUpdate(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ đối tác."));
        String before = mask(profile.getBankAccountNumber());
        profile.setBankName(account.getBankName());
        profile.setBankAccountNumber(account.getBankAccountNumber());
        profile.setBankAccountHolder(account.getBankAccountHolder());
        partnerProfileRepository.save(profile);
        log.info("[Payout] Đối tác {} đổi tài khoản nhận tiền: {} → {} ({})", profileId, before,
                mask(account.getBankAccountNumber()), account.getBankName());
        return accountOf(profile);
    }

    /** Chuẩn hóa và kiểm tài khoản nhận tiền: số tài khoản chỉ chữ số, tên chủ tài khoản viết hoa. */
    static PayoutAccountRequest normalizeAccount(PayoutAccountRequest req) {
        if (req == null) throw new BadRequestException("Thiếu thông tin tài khoản nhận tiền.");
        String bank = req.getBankName() == null ? "" : req.getBankName().trim();
        String number = req.getBankAccountNumber() == null ? "" : req.getBankAccountNumber().replaceAll("[\\s.\\-]", "");
        String holder = req.getBankAccountHolder() == null ? ""
                : req.getBankAccountHolder().trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        if (bank.isEmpty()) throw new BadRequestException("Vui lòng chọn ngân hàng.");
        if (bank.length() > 100) throw new BadRequestException("Tên ngân hàng tối đa 100 ký tự.");
        if (!number.matches("\\d{6,20}")) throw new BadRequestException("Số tài khoản chỉ gồm chữ số, dài 6–20 ký tự.");
        if (holder.length() < 2) throw new BadRequestException("Vui lòng nhập tên chủ tài khoản.");
        if (holder.length() > 150) throw new BadRequestException("Tên chủ tài khoản tối đa 150 ký tự.");
        return new PayoutAccountRequest(bank, number, holder);
    }

    private static PayoutAccountDto accountOf(PartnerProfile profile) {
        return PayoutAccountDto.builder()
                .bankName(profile.getBankName())
                .bankAccountNumber(profile.getBankAccountNumber())
                .bankAccountHolder(profile.getBankAccountHolder())
                .commissionRate(commissionRate(profile))
                .build();
    }

    @Transactional(readOnly = true)
    public List<PayoutDto> listPayouts() {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        return payoutRepository.findByPartnerProfileIdOrderByRequestedAtDesc(profile.getId()).stream()
                .map(PartnerFinanceService::toPayoutDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public PayoutDto requestPayout(PayoutRequest req) {
        authHelper.requirePermission(PartnerPermission.FINANCE_PAYOUT);
        Long profileId = authHelper.getCurrentPartnerProfile().getId();
        // Khóa hồ sơ: hai lệnh rút song song của cùng đối tác chạy lần lượt nên không rút vượt số dư
        PartnerProfile profile = partnerProfileRepository.findByIdForUpdate(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ đối tác."));
        LocalDate today = LocalDate.now();
        WalletSummaryDto wallet = wallet(profile, today);

        BigDecimal amount = req == null ? null : req.getAmount();
        String note = req == null || req.getNote() == null ? "" : req.getNote().trim();
        validatePayout(amount, note, wallet);

        Payout saved = payoutRepository.save(Payout.builder()
                .code("PO-TMP-" + UUID.randomUUID())
                .partnerProfileId(profile.getId())
                .amount(amount)
                .status(PayoutStatus.PENDING)
                .requestedAt(LocalDateTime.now())
                .bankName(profile.getBankName())
                .bankAccountMasked(mask(profile.getBankAccountNumber()))
                .accountHolder(profile.getBankAccountHolder())
                .note(note.isEmpty() ? null : note)
                .build());
        // Mã theo id → không trùng (trước đây millis % 1e6 có thể trùng)
        saved.setCode("PO-" + today.format(CODE_DATE) + "-" + String.format("%05d", saved.getId()));
        log.info("[Payout] Đối tác {} tạo lệnh rút {} số tiền {}", profile.getId(), saved.getCode(), amount);
        return toPayoutDto(payoutRepository.save(saved));
    }

    @Transactional
    public PayoutDto cancelPayout(Long payoutId) {
        authHelper.requirePermission(PartnerPermission.FINANCE_PAYOUT);
        Payout p = payoutRepository.findById(payoutId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lệnh rút tiền."));
        authHelper.assertSameProfile(p.getPartnerProfileId());
        if (p.getStatus() != PayoutStatus.PENDING) {
            throw new BadRequestException("Chỉ hủy được lệnh đang chờ duyệt.");
        }
        p.setStatus(PayoutStatus.REJECTED);
        p.setProcessedAt(LocalDateTime.now());
        p.setRejectReason("Đối tác đã hủy lệnh.");
        return toPayoutDto(payoutRepository.save(p));
    }

    /** Kiểm lệnh rút theo số dư hiện tại (tách riêng để test). */
    static void validatePayout(BigDecimal amount, String note, WalletSummaryDto wallet) {
        PayoutAccountDto account = wallet.getAccount();
        if (account == null || account.getBankAccountNumber() == null || account.getBankAccountNumber().isBlank()) {
            throw new BadRequestException("Chưa có tài khoản ngân hàng nhận tiền trong hồ sơ đối tác.");
        }
        if (amount == null || amount.stripTrailingZeros().scale() > 0 || amount.compareTo(MIN_PAYOUT) < 0) {
            throw new BadRequestException("Số tiền rút tối thiểu 200.000 ₫ và là số nguyên.");
        }
        if (amount.compareTo(wallet.getAvailableBalance()) > 0) {
            throw new BadRequestException("Số tiền rút vượt số dư khả dụng.");
        }
        if (wallet.getRequestedToday().add(amount).compareTo(DAILY_PAYOUT_LIMIT) > 0) {
            throw new BadRequestException("Vượt hạn mức rút trong ngày (500.000.000 ₫).");
        }
        if (note != null && note.length() > MAX_NOTE_LENGTH) {
            throw new BadRequestException("Ghi chú tối đa " + MAX_NOTE_LENGTH + " ký tự.");
        }
    }

    /** Ví của đối tác: giao dịch mọi khách sạn + lệnh rút. Dùng chung cho admin (đối soát). */
    @Transactional(readOnly = true)
    public WalletSummaryDto wallet(PartnerProfile profile, LocalDate today) {
        BigDecimal rate = commissionRate(profile);
        List<Hotel> hotels = authHelper.hotelsOfProfile(profile.getId());
        List<RevenueTransactionDto> txs = ledgerService.transactions(hotels, rate, today);
        List<Payout> payouts = payoutRepository.findByPartnerProfileIdOrderByRequestedAtDesc(profile.getId());
        return summarize(txs, payouts, profile, today, ledgerService.heldBalance(hotels, rate));
    }

    /**
     * Dòng tiền qua MeGo: khi khách trả phòng, MeGo tự chuyển phần doanh thu (trừ hoa hồng) vào tài khoản ngân hàng
     * của đối tác, không cần đối tác gửi yêu cầu rút. Trả về lệnh chi đã tạo, hoặc empty nếu chưa có gì để chuyển
     * (hoặc đối tác chưa khai báo tài khoản ngân hàng thì tiền vẫn nằm trong ví).
     */
    @Transactional
    public Optional<PayoutDto> autoPayout(Long partnerProfileId) {
        PartnerProfile profile = partnerProfileRepository.findByIdForUpdate(partnerProfileId).orElse(null);
        if (profile == null) return Optional.empty();
        LocalDate today = LocalDate.now();
        BigDecimal amount = autoPayoutAmount(wallet(profile, today), profile);
        if (amount == null) return Optional.empty();

        LocalDateTime now = LocalDateTime.now();
        Payout saved = payoutRepository.save(Payout.builder()
                .code("PO-AUTO-" + UUID.randomUUID())
                .partnerProfileId(profile.getId())
                .amount(amount)
                .status(PayoutStatus.PAID)
                .requestedAt(now)
                .processedAt(now)
                .bankName(profile.getBankName())
                .bankAccountMasked(mask(profile.getBankAccountNumber()))
                .accountHolder(profile.getBankAccountHolder())
                .note("MeGo tự động chuyển tiền sau khi khách trả phòng")
                .build());
        saved.setCode("PO-AUTO-" + today.format(CODE_DATE) + "-" + String.format("%05d", saved.getId()));
        saved.setReferenceCode("MEGO-" + saved.getCode());
        log.info("[Payout] MeGo tự động chuyển {} cho đối tác {} ({})", amount, profile.getId(), saved.getCode());
        try {
            notificationService.notify(
                    com.mego.backend.payment.internal.domain.NotificationRole.PARTNER,
                    profile.getUserId(),
                    "PAYOUT_PAID",
                    "MeGo đã chuyển tiền về tài khoản của bạn",
                    "MeGo đã chuyển " + String.format("%,d", amount.longValue()) + "đ vào " + profile.getBankName() + " "
                            + mask(profile.getBankAccountNumber()) + " (mã " + saved.getCode() + ").",
                    null);
        } catch (Exception e) {
            log.warn("[Payout] Không gửi được thông báo chuyển tiền cho đối tác {}: {}", profile.getId(), e.getMessage());
        }
        return Optional.of(toPayoutDto(payoutRepository.save(saved)));
    }

    /** Số tiền MeGo chuyển tự động: toàn bộ số dư khả dụng; null nếu không có số dư dương hoặc chưa có tài khoản nhận tiền. */
    static BigDecimal autoPayoutAmount(WalletSummaryDto wallet, PartnerProfile profile) {
        if (profile == null || profile.getBankAccountNumber() == null || profile.getBankAccountNumber().isBlank()) return null;
        BigDecimal available = wallet.getAvailableBalance();
        return available != null && available.signum() > 0 ? available : null;
    }

    static WalletSummaryDto summarize(List<RevenueTransactionDto> txs, List<Payout> payouts, PartnerProfile profile, LocalDate today) {
        return summarize(txs, payouts, profile, today, BigDecimal.ZERO);
    }

    static WalletSummaryDto summarize(List<RevenueTransactionDto> txs, List<Payout> payouts, PartnerProfile profile, LocalDate today,
                                      BigDecimal held) {
        BigDecimal settled = sum(txs.stream().filter(tx -> "SETTLED".equals(tx.getSettlementStatus())).toList(), PartnerLedgerService::walletDelta);
        BigDecimal pending = sum(txs.stream().filter(tx -> "PENDING".equals(tx.getSettlementStatus())).toList(), PartnerLedgerService::walletDelta);
        List<Payout> active = payouts.stream().filter(p -> p.getStatus() != PayoutStatus.REJECTED).toList();
        String month = today.toString().substring(0, 7);

        return WalletSummaryDto.builder()
                .availableBalance(settled.subtract(sum(active, Payout::getAmount)))
                .pendingBalance(pending)
                .heldBalance(held)
                .inProgressPayouts(sum(active.stream().filter(p -> p.getStatus() == PayoutStatus.PENDING || p.getStatus() == PayoutStatus.APPROVED).toList(), Payout::getAmount))
                .paidThisMonth(sum(active.stream().filter(p -> p.getStatus() == PayoutStatus.PAID
                        && p.getProcessedAt() != null && p.getProcessedAt().toString().startsWith(month)).toList(), Payout::getAmount))
                .minPayout(MIN_PAYOUT)
                .dailyLimit(DAILY_PAYOUT_LIMIT)
                .requestedToday(sum(active.stream().filter(p -> p.getRequestedAt() != null && p.getRequestedAt().toLocalDate().equals(today)).toList(), Payout::getAmount))
                .account(PayoutAccountDto.builder()
                        .bankName(profile.getBankName())
                        .bankAccountNumber(profile.getBankAccountNumber())
                        .bankAccountHolder(profile.getBankAccountHolder())
                        .commissionRate(commissionRate(profile))
                        .build())
                .build();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Giá phòng bình quân = doanh thu lưu trú / số đêm đã bán. */
    static BigDecimal adr(BigDecimal stayRevenue, long soldNights) {
        return soldNights > 0 ? stayRevenue.divide(BigDecimal.valueOf(soldNights), 0, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    /** Doanh thu trên mỗi phòng sẵn có = doanh thu lưu trú / số đêm phòng có thể bán. */
    static BigDecimal revpar(BigDecimal stayRevenue, long availableNights) {
        return availableNights > 0 ? stayRevenue.divide(BigDecimal.valueOf(availableNights), 0, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    /** Số ngày đã trôi qua trong khoảng (không tính ngày tương lai). */
    static long elapsedDays(LocalDate from, LocalDate to, LocalDate today) {
        return from.isAfter(today) ? 0 : ChronoUnit.DAYS.between(from, to.isAfter(today) ? today : to) + 1;
    }

    /** Số đêm phòng có thể bán = tổng phòng của các hạng đang mở bán x số ngày. */
    static long availableNights(Collection<RoomType> roomTypes, long elapsedDays) {
        return roomTypes.stream().filter(RoomType::isActive).mapToLong(RoomType::getTotalRooms).sum() * elapsedDays;
    }

    static BigDecimal commissionRate(PartnerProfile profile) {
        return profile != null && profile.getCommissionRate() != null ? profile.getCommissionRate() : new BigDecimal("15.00");
    }

    private static boolean inRange(RevenueTransactionDto tx, LocalDate from, LocalDate to) {
        LocalDate d = LocalDate.parse(tx.getRecognizedOn());
        return !d.isBefore(from) && !d.isAfter(to);
    }

    private static LocalDate weekStart(LocalDate d) {
        return d.with(DayOfWeek.MONDAY);
    }

    private static RevenueSeriesPoint point(String key, String label, List<RevenueTransactionDto> items) {
        BigDecimal gross = sum(items, RevenueTransactionDto::getGrossAmount);
        BigDecimal commission = sum(items, RevenueTransactionDto::getCommissionAmount);
        return RevenueSeriesPoint.builder()
                .key(key)
                .label(label)
                .grossAmount(gross)
                .commissionAmount(commission)
                .netAmount(gross.subtract(commission))
                .bookings(items.size())
                .build();
    }

    static <T> BigDecimal sum(Collection<T> items, Function<T, BigDecimal> pick) {
        return items.stream().map(pick).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Ngày không hợp lệ (định dạng yyyy-MM-dd): " + value);
        }
    }

    static String mask(String num) {
        if (num == null || num.length() < 4) return "****";
        return "****" + num.substring(num.length() - 4);
    }

    public static PayoutDto toPayoutDto(Payout p) {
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
