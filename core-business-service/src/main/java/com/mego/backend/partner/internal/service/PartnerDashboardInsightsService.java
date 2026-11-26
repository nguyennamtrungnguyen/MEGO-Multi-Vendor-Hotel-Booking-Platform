package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.inventory.internal.domain.RoomStatus;
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.dto.DashboardInsightsDto;
import com.mego.backend.partner.internal.dto.DashboardInsightsDto.Bucket;
import com.mego.backend.partner.internal.dto.DashboardInsightsDto.ForecastPoint;
import com.mego.backend.partner.internal.dto.DashboardInsightsDto.RoomTypeStat;
import com.mego.backend.partner.internal.dto.RevenueTransactionDto;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.review.ReviewRepository;
import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.review.internal.entity.Review;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Số liệu điều hành cho Tổng quan khách sạn (hôm nay cần làm gì, hiệu suất, khách và đơn, chất lượng).
 * Gom trong bộ nhớ trên toàn bộ đơn của khách sạn như {@link PartnerDashboardService}; khi một khách sạn có hàng chục
 * nghìn đơn thì cần chuyển sang truy vấn tổng hợp theo khoảng ngày.
 */
@Service
@RequiredArgsConstructor
public class PartnerDashboardInsightsService {

    static final int FORECAST_DAYS = 14;
    private static final long REVIEW_REPLY_SLA_HOURS = 48;
    private static final String NO_REASON = "Không nêu lý do";

    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;
    private final ReviewRepository reviewRepository;
    private final PartnerLedgerService ledgerService;
    private final PartnerAuthHelper authHelper;

    @Transactional(readOnly = true)
    public DashboardInsightsDto getInsights(Long hotelId, String period) {
        Hotel hotel = authHelper.requireOwnedHotel(hotelId);
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        boolean canMoney = authHelper.hasPermission(PartnerPermission.FINANCE_REPORT_VIEW);
        boolean canBookings = authHelper.hasPermission(PartnerPermission.BOOKING_VIEW);
        boolean canReviews = authHelper.hasPermission(PartnerPermission.REVIEW_VIEW);

        List<Booking> bookings = bookingRepository.findByHotelIdInOrderByCreatedAtDesc(PartnerAuthHelper.bookingHotelKeys(hotel));
        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(hotelId);
        List<Long> typeIds = roomTypes.stream().map(RoomType::getId).toList();
        List<Room> rooms = typeIds.isEmpty() ? List.of() : roomRepository.findByRoomTypeIdIn(typeIds);
        List<Review> reviews = canReviews
                ? reviewRepository.findByHotelIdOrderByCreatedAtDesc(hotelId).stream()
                .filter(r -> r.getStatus() == ReviewStatus.VISIBLE).toList()
                : List.of();
        List<RevenueTransactionDto> ledger = canMoney
                ? ledgerService.transactions(List.of(hotel), PartnerFinanceService.commissionRate(profile), today)
                : List.of();

        DashboardWindow window = DashboardWindow.of(period, today);
        DashboardWindow sample = DashboardWindow.sampleOf(period, today);
        int activeRooms = activeRoomCount(roomTypes);

        return DashboardInsightsDto.builder()
                .period(period == null ? "THIS_MONTH" : period.trim().toUpperCase(Locale.ROOT))
                .today(today.toString())
                .todayBoard(todayBoard(bookings, rooms, reviews, activeRooms, today, now))
                .performance(canMoney ? performance(ledger, bookings, roomTypes, window, today) : null)
                .demand(canBookings ? demand(bookings, roomTypes, ledger, canMoney, sample, today, DashboardWindow.isToday(period)) : null)
                .quality(canReviews ? quality(hotel, reviews, bookings, sample, today, now, DashboardWindow.isToday(period)) : null)
                .build();
    }

    // ── 1. Hôm nay cần làm gì ────────────────────────────────────────────────

    static DashboardInsightsDto.Today todayBoard(List<Booking> bookings, List<Room> rooms, List<Review> reviews,
                                                 int activeRooms, LocalDate today, LocalDateTime now) {
        LocalDate tomorrow = today.plusDays(1);
        int arrivalsPending = count(bookings, b -> b.getStatus() == BookingStatus.CONFIRMED && today.equals(b.getCheckInDate()));
        int checkedInToday = count(bookings, b -> sameDay(b.getCheckedInAt(), today));
        int departuresPending = count(bookings, b -> b.getStatus() == BookingStatus.CHECKED_IN
                && b.getCheckOutDate() != null && !b.getCheckOutDate().isAfter(today));
        int checkedOutToday = count(bookings, b -> sameDay(b.getCheckedOutAt(), today));
        int bookedTonight = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED || b.getStatus() == BookingStatus.CHECKED_IN)
                .filter(b -> covers(b, today))
                .mapToInt(PartnerDashboardInsightsService::roomsOf).sum();
        int maintenance = (int) rooms.stream().filter(r -> r.getStatus() == RoomStatus.MAINTENANCE).count();
        LocalDateTime deadline = now.minusHours(REVIEW_REPLY_SLA_HOURS);
        int overdueReviews = (int) reviews.stream()
                .filter(r -> r.getReplyContent() == null || r.getReplyContent().isBlank())
                .filter(r -> r.getCreatedAt() != null && r.getCreatedAt().isBefore(deadline))
                .count();

        return DashboardInsightsDto.Today.builder()
                .arrivalsToday(arrivalsPending + checkedInToday)
                .arrivalsPending(arrivalsPending)
                .departuresToday(count(bookings, b -> b.getStatus() == BookingStatus.CHECKED_IN && today.equals(b.getCheckOutDate())) + checkedOutToday)
                .departuresPending(departuresPending)
                .inHouse(count(bookings, b -> b.getStatus() == BookingStatus.CHECKED_IN))
                .arrivalsTomorrow(count(bookings, b -> b.getStatus() == BookingStatus.CONFIRMED && tomorrow.equals(b.getCheckInDate())))
                .roomsToClean((int) rooms.stream().filter(r -> r.getStatus() == RoomStatus.CLEANING).count())
                .roomsInMaintenance(maintenance)
                .sellableTonight(Math.max(0, activeRooms - bookedTonight - maintenance))
                .paymentDisputes(count(bookings, b -> b.getStatus() == BookingStatus.PAYMENT_DISPUTED))
                .pendingCancellations(count(bookings, b -> "PENDING".equalsIgnoreCase(b.getCancellationStatus())))
                .overdueArrivals(count(bookings, b -> b.getStatus() == BookingStatus.CONFIRMED
                        && b.getCheckInDate() != null && b.getCheckInDate().isBefore(today)))
                .overdueReviews(overdueReviews)
                .build();
    }

    // ── 2. Hiệu suất kinh doanh ──────────────────────────────────────────────

    static DashboardInsightsDto.Performance performance(List<RevenueTransactionDto> ledger, List<Booking> bookings,
                                                        List<RoomType> roomTypes, DashboardWindow w, LocalDate today) {
        BigDecimal revenue = gross(ledger, w.from(), w.to());
        BigDecimal prevRevenue = gross(ledger, w.prevFrom(), w.prevTo());

        List<RevenueTransactionDto> stays = stays(ledger, w.from(), w.to());
        List<RevenueTransactionDto> prevStays = stays(ledger, w.prevFrom(), w.prevTo());
        BigDecimal stayRevenue = sumGross(stays);
        BigDecimal prevStayRevenue = sumGross(prevStays);
        long soldNights = stays.stream().mapToLong(RevenueTransactionDto::getNights).sum();
        long prevSoldNights = prevStays.stream().mapToLong(RevenueTransactionDto::getNights).sum();

        BigDecimal adr = PartnerFinanceService.adr(stayRevenue, soldNights);
        BigDecimal prevAdr = PartnerFinanceService.adr(prevStayRevenue, prevSoldNights);
        BigDecimal revpar = PartnerFinanceService.revpar(stayRevenue,
                PartnerFinanceService.availableNights(roomTypes, PartnerFinanceService.elapsedDays(w.from(), w.to(), today)));
        BigDecimal prevRevpar = PartnerFinanceService.revpar(prevStayRevenue,
                PartnerFinanceService.availableNights(roomTypes, PartnerFinanceService.elapsedDays(w.prevFrom(), w.prevTo(), today)));

        List<Booking> onBooks = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED && b.getCheckInDate() != null && !b.getCheckInDate().isBefore(today))
                .toList();
        int newBookings = count(bookings, b -> isReal(b) && createdIn(b, w.from(), w.to()));
        int prevNewBookings = count(bookings, b -> isReal(b) && createdIn(b, w.prevFrom(), w.prevTo()));

        return DashboardInsightsDto.Performance.builder()
                .from(w.from().toString())
                .to(w.to().toString())
                .revenue(revenue)
                .revenueChangePct(pctChange(revenue, prevRevenue))
                .adr(adr)
                .adrChangePct(pctChange(adr, prevAdr))
                .revpar(revpar)
                .revparChangePct(pctChange(revpar, prevRevpar))
                .stays(stays.size())
                .onTheBooks(onBooks.stream().map(b -> nz(b.getTotal())).reduce(BigDecimal.ZERO, BigDecimal::add))
                .futureBookings(onBooks.size())
                .newBookings(newBookings)
                .newBookingsChangePct(pctChange(BigDecimal.valueOf(newBookings), BigDecimal.valueOf(prevNewBookings)))
                .forecast(forecast(bookings, activeRoomCount(roomTypes), today, FORECAST_DAYS))
                .build();
    }

    /** Công suất dự kiến các ngày tới = số phòng đã có đơn xác nhận / số phòng đang mở bán. */
    static List<ForecastPoint> forecast(List<Booking> bookings, int activeRooms, LocalDate from, int days) {
        List<ForecastPoint> points = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = from.plusDays(i);
            int booked = bookings.stream()
                    .filter(b -> b.getStatus() == BookingStatus.CONFIRMED || b.getStatus() == BookingStatus.CHECKED_IN)
                    .filter(b -> covers(b, d))
                    .mapToInt(PartnerDashboardInsightsService::roomsOf).sum();
            points.add(ForecastPoint.builder()
                    .date(d.toString())
                    .roomsBooked(booked)
                    .totalRooms(activeRooms)
                    .occupancyPct(activeRooms > 0 ? Math.min(100.0, round1(booked * 100.0 / activeRooms)) : 0.0)
                    .build());
        }
        return points;
    }

    // ── 3. Khách và đơn ──────────────────────────────────────────────────────

    static DashboardInsightsDto.Demand demand(List<Booking> bookings, List<RoomType> roomTypes, List<RevenueTransactionDto> ledger,
                                              boolean canMoney, DashboardWindow w, LocalDate today, boolean widened) {
        List<Booking> created = bookings.stream().filter(b -> isReal(b) && createdIn(b, w.from(), w.to())).toList();
        List<Booking> cancelled = created.stream().filter(b -> b.getStatus() == BookingStatus.CANCELLED).toList();
        List<Booking> kept = created.stream().filter(b -> b.getStatus() != BookingStatus.CANCELLED).toList();

        LocalDate dueTo = w.to().isAfter(today) ? today : w.to();
        List<Booking> due = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.CHECKED_IN
                        || b.getStatus() == BookingStatus.NO_SHOW)
                .filter(b -> b.getCheckInDate() != null && !b.getCheckInDate().isBefore(w.from()) && !b.getCheckInDate().isAfter(dueTo))
                .toList();

        Map<Long, RoomType> typeById = roomTypes.stream().collect(Collectors.toMap(RoomType::getId, t -> t, (a, b) -> a));

        return DashboardInsightsDto.Demand.builder()
                .from(w.from().toString())
                .to(w.to().toString())
                .widened(widened)
                .bookings(created.size())
                .statusMix(statusMix(created))
                .cancellationRatePct(rate(cancelled.size(), created.size()))
                .noShowRatePct(rate(count(due, b -> b.getStatus() == BookingStatus.NO_SHOW), due.size()))
                .cancelReasons(topReasons(cancelled, 3))
                .avgNights(kept.isEmpty() ? null : round1(kept.stream().mapToInt(PartnerDashboardInsightsService::nightsOf).average().orElse(0)))
                .avgLeadDays(kept.isEmpty() ? null : round1(kept.stream().mapToLong(PartnerDashboardInsightsService::leadDays).average().orElse(0)))
                .leadTime(leadBuckets(kept))
                .stayLength(stayBuckets(kept))
                .avgGuests(kept.isEmpty() ? null : round1(kept.stream().mapToInt(PartnerDashboardInsightsService::guestsOf).average().orElse(0)))
                .childrenSharePct(rate(count(kept, b -> b.getChildren() > 0), kept.size()))
                .topRoomTypes(topRoomTypes(kept, typeById, canMoney ? ledger : List.of(), canMoney, w, 5))
                .voucherSharePct(rate(count(kept, b -> hasText(b.getVoucherCode())), kept.size()))
                .discountTotal(canMoney ? kept.stream().filter(b -> hasText(b.getVoucherCode()))
                        .map(b -> nz(b.getDiscount())).reduce(BigDecimal.ZERO, BigDecimal::add) : null)
                .memberMix(memberMix(kept))
                .build();
    }

    static List<Bucket> statusMix(List<Booking> created) {
        String[][] order = {
                {"CONFIRMED", "Đã xác nhận"}, {"CHECKED_IN", "Đang ở"}, {"COMPLETED", "Hoàn tất"},
                {"CANCELLED", "Đã hủy"}, {"NO_SHOW", "Không đến"}};
        List<Bucket> out = new ArrayList<>();
        for (String[] o : order) {
            out.add(Bucket.builder().key(o[0]).label(o[1])
                    .count(count(created, b -> b.getStatus() != null && o[0].equals(b.getStatus().name()))).build());
        }
        return out;
    }

    /** Đặt trước bao lâu: 0–1 / 2–7 / 8–30 / trên 30 ngày. */
    static List<Bucket> leadBuckets(List<Booking> kept) {
        int[] n = new int[4];
        for (Booking b : kept) {
            long d = leadDays(b);
            n[d <= 1 ? 0 : d <= 7 ? 1 : d <= 30 ? 2 : 3]++;
        }
        return List.of(
                Bucket.builder().key("0-1").label("0–1 ngày").count(n[0]).build(),
                Bucket.builder().key("2-7").label("2–7 ngày").count(n[1]).build(),
                Bucket.builder().key("8-30").label("8–30 ngày").count(n[2]).build(),
                Bucket.builder().key("30+").label("Trên 30 ngày").count(n[3]).build());
    }

    /** Số đêm ở: 1 / 2 / 3–4 / từ 5 đêm. */
    static List<Bucket> stayBuckets(List<Booking> kept) {
        int[] n = new int[4];
        for (Booking b : kept) {
            int nights = nightsOf(b);
            n[nights <= 1 ? 0 : nights == 2 ? 1 : nights <= 4 ? 2 : 3]++;
        }
        return List.of(
                Bucket.builder().key("1").label("1 đêm").count(n[0]).build(),
                Bucket.builder().key("2").label("2 đêm").count(n[1]).build(),
                Bucket.builder().key("3-4").label("3–4 đêm").count(n[2]).build(),
                Bucket.builder().key("5+").label("Từ 5 đêm").count(n[3]).build());
    }

    static List<Bucket> topReasons(List<Booking> cancelled, int limit) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Booking b : cancelled) {
            String reason = hasText(b.getCancellationReason()) ? b.getCancellationReason().trim()
                    : hasText(b.getCancelReason()) ? b.getCancelReason().trim() : NO_REASON;
            counts.merge(reason, 1, Integer::sum);
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(e -> Bucket.builder().key(e.getKey()).label(e.getKey()).count(e.getValue()).build())
                .toList();
    }

    static List<Bucket> memberMix(List<Booking> kept) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Booking b : kept) {
            if (hasText(b.getMemberTier())) counts.merge(b.getMemberTier().trim(), 1, Integer::sum);
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(e -> Bucket.builder().key(e.getKey()).label(e.getKey()).count(e.getValue()).build())
                .toList();
    }

    static List<RoomTypeStat> topRoomTypes(List<Booking> kept, Map<Long, RoomType> typeById, List<RevenueTransactionDto> ledger,
                                           boolean canMoney, DashboardWindow w, int limit) {
        Map<String, List<Booking>> groups = new LinkedHashMap<>();
        for (Booking b : kept) {
            Long id = PartnerAuthHelper.parseNumericId(b.getRoomTypeId());
            String key = id != null ? "id:" + id : "name:" + (b.getRoomName() == null ? "" : b.getRoomName());
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(b);
        }
        List<RoomTypeStat> stats = new ArrayList<>();
        for (List<Booking> group : groups.values()) {
            Booking first = group.get(0);
            Long id = PartnerAuthHelper.parseNumericId(first.getRoomTypeId());
            RoomType type = id != null ? typeById.get(id) : null;
            BigDecimal revenue = null;
            if (canMoney) {
                revenue = stays(ledger, w.from(), w.to()).stream()
                        .filter(tx -> id != null && id.equals(tx.getRoomTypeId()))
                        .map(tx -> nz(tx.getGrossAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            }
            stats.add(RoomTypeStat.builder()
                    .roomTypeId(id)
                    .name(type != null ? type.getName() : hasText(first.getRoomName()) ? first.getRoomName() : "Không rõ hạng phòng")
                    .bookings(group.size())
                    .roomNights(group.stream().mapToLong(b -> (long) nightsOf(b) * roomsOf(b)).sum())
                    .revenue(revenue)
                    .build());
        }
        stats.sort(Comparator.comparingLong(RoomTypeStat::getRoomNights).reversed().thenComparing(RoomTypeStat::getBookings, Comparator.reverseOrder()));
        return stats.size() > limit ? new ArrayList<>(stats.subList(0, limit)) : stats;
    }

    // ── 4. Chất lượng và danh tiếng ──────────────────────────────────────────

    static DashboardInsightsDto.Quality quality(Hotel hotel, List<Review> reviews, List<Booking> bookings, DashboardWindow w,
                                                LocalDate today, LocalDateTime now, boolean widened) {
        List<Review> current = reviews.stream().filter(r -> reviewIn(r, w.from(), w.to())).toList();
        List<Review> previous = reviews.stream().filter(r -> reviewIn(r, w.prevFrom(), w.prevTo())).toList();
        int checkouts = count(bookings, b -> b.getStatus() == BookingStatus.COMPLETED
                && b.getCheckOutDate() != null && !b.getCheckOutDate().isBefore(w.from()) && !b.getCheckOutDate().isAfter(w.to()));
        return DashboardInsightsDto.Quality.builder()
                .from(w.from().toString())
                .to(w.to().toString())
                .widened(widened)
                .summary(PartnerReviewService.summarize(hotel, current, now))
                .previousAverage(previous.isEmpty() ? null : round1(previous.stream().mapToInt(Review::getRating).average().orElse(0)))
                .previousCount(previous.size())
                .reviewRatePct(checkouts == 0 ? null : Math.min(100.0, round1(current.size() * 100.0 / checkouts)))
                .negativeUnreplied((int) current.stream().filter(r -> r.getRating() < 3)
                        .filter(r -> r.getReplyContent() == null || r.getReplyContent().isBlank()).count())
                .build();
    }

    // ── Quy tắc dùng chung (package-private để test) ─────────────────────────

    /**
     * Đơn "thật": đã xác nhận (đang giữ hoặc đã ở), hoặc đã được thanh toán rồi mới hủy. Đơn giữ chỗ hết hạn,
     * bị từ chối hay khách tự bỏ khi chưa trả tiền không tính vào tỷ lệ hủy hay số đơn.
     */
    static boolean isReal(Booking b) {
        BookingStatus s = b.getStatus();
        if (s == null) return false;
        return switch (s) {
            case CONFIRMED, CHECKED_IN, COMPLETED, NO_SHOW -> true;
            case CANCELLED -> b.getConfirmedAt() != null
                    || "APPROVED".equalsIgnoreCase(b.getCancellationStatus())
                    || (b.getPaidAmount() != null && b.getPaidAmount().signum() > 0);
            default -> false;
        };
    }

    /** % thay đổi so với kỳ trước, làm tròn 1 chữ số; null khi kỳ trước bằng 0 (không so được). */
    static Double pctChange(BigDecimal current, BigDecimal previous) {
        if (current == null || previous == null || previous.signum() <= 0) return null;
        return round1(current.subtract(previous).multiply(BigDecimal.valueOf(100))
                .divide(previous, 4, java.math.RoundingMode.HALF_UP).doubleValue());
    }

    static Double rate(int part, int whole) {
        return whole <= 0 ? null : round1(part * 100.0 / whole);
    }

    static long leadDays(Booking b) {
        if (b.getCreatedAt() == null || b.getCheckInDate() == null) return 0;
        return Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(b.getCreatedAt().toLocalDate(), b.getCheckInDate()));
    }

    static int nightsOf(Booking b) {
        return Math.max(1, b.getNumberOfNights());
    }

    static int roomsOf(Booking b) {
        return Math.max(1, b.getNumberOfRooms());
    }

    private static int guestsOf(Booking b) {
        int guests = b.getAdults() + b.getChildren();
        return guests > 0 ? guests : Math.max(1, b.getNumberOfGuests());
    }

    private static boolean covers(Booking b, LocalDate d) {
        return b.getCheckInDate() != null && b.getCheckOutDate() != null
                && !b.getCheckInDate().isAfter(d) && b.getCheckOutDate().isAfter(d);
    }

    private static boolean createdIn(Booking b, LocalDate from, LocalDate to) {
        if (b.getCreatedAt() == null) return false;
        LocalDate d = b.getCreatedAt().toLocalDate();
        return !d.isBefore(from) && !d.isAfter(to);
    }

    private static boolean reviewIn(Review r, LocalDate from, LocalDate to) {
        if (r.getCreatedAt() == null) return false;
        LocalDate d = r.getCreatedAt().toLocalDate();
        return !d.isBefore(from) && !d.isAfter(to);
    }

    private static boolean sameDay(LocalDateTime t, LocalDate d) {
        return t != null && t.toLocalDate().equals(d);
    }

    private static int count(List<Booking> list, java.util.function.Predicate<Booking> p) {
        return (int) list.stream().filter(p).count();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static int activeRoomCount(List<RoomType> roomTypes) {
        return roomTypes.stream().filter(RoomType::isActive).mapToInt(RoomType::getTotalRooms).sum();
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    /** Doanh thu ghi nhận trong khoảng ngày, cùng cách tính với trang Doanh thu. */
    static BigDecimal gross(List<RevenueTransactionDto> ledger, LocalDate from, LocalDate to) {
        return sumGross(ledger.stream().filter(tx -> recognizedIn(tx, from, to)).toList());
    }

    private static List<RevenueTransactionDto> stays(List<RevenueTransactionDto> ledger, LocalDate from, LocalDate to) {
        return ledger.stream().filter(tx -> "STAY".equals(tx.getKind()) && recognizedIn(tx, from, to)).toList();
    }

    private static boolean recognizedIn(RevenueTransactionDto tx, LocalDate from, LocalDate to) {
        LocalDate d = LocalDate.parse(tx.getRecognizedOn());
        return !d.isBefore(from) && !d.isAfter(to);
    }

    private static BigDecimal sumGross(List<RevenueTransactionDto> txs) {
        return txs.stream().map(tx -> nz(tx.getGrossAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
