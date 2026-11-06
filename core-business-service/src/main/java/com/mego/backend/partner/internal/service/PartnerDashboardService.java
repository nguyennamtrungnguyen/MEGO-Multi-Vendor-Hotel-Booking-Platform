package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.entity.HotelPolicy;
import com.mego.backend.hotel.internal.repository.HotelPolicyRepository;
import com.mego.backend.inventory.internal.domain.RoomStatus;
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.entity.PartnerNotification;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerNotificationRepository;
import com.mego.backend.review.ReviewRepository;
import com.mego.backend.review.internal.domain.ReviewStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Trang Tổng quan đối tác. Quy tắc tính giống bản mock ở frontend
 * ({@code frontend/src/modules/partner/services/partnerApi.ts}) để hai chế độ ra cùng số.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerDashboardService {

    /** Mục tiêu công suất hiển thị trên dashboard. Tạm cố định, chưa có cấu hình theo khách sạn. */
    private static final double OCCUPANCY_TARGET_PCT = 80.0;
    private static final int TREND_DAYS = 14;
    /** Đánh giá chưa phản hồi quá số giờ này bị coi là quá hạn. */
    private static final long REVIEW_REPLY_SLA_HOURS = 48;

    /** Thứ tự trên bảng "đơn gần nhất": trả phòng hôm nay → đến hôm nay → đang ở → sắp đến. */
    private static final Map<String, Integer> RECENT_ORDER = Map.of(
            "DEPARTING", 0, "ARRIVING", 1, "IN_HOUSE", 2, "CONFIRMED", 3);

    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;
    private final HotelPolicyRepository hotelPolicyRepository;
    private final ReviewRepository reviewRepository;
    private final PartnerNotificationRepository notificationRepository;
    private final PartnerAuthHelper authHelper;

    @Transactional(readOnly = true)
    public PartnerDashboardDataDto getDashboard(Long hotelId, String period) {
        Hotel hotel = authHelper.requireOwnedHotel(hotelId);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        List<Booking> bookings = bookingRepository.findByHotelIdInOrderByCreatedAtDesc(PartnerAuthHelper.bookingHotelKeys(hotel));
        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(hotelId);
        List<Long> typeIds = roomTypes.stream().map(RoomType::getId).toList();
        List<Room> rooms = typeIds.isEmpty() ? List.of() : roomRepository.findByRoomTypeIdIn(typeIds);
        int totalRooms = roomTypes.stream().mapToInt(RoomType::getTotalRooms).sum();

        // ── Kỳ đang xem và kỳ trước cùng độ dài ──────────────────────────────
        LocalDate from = switch (period == null ? "" : period.toUpperCase()) {
            case "TODAY" -> today;
            case "LAST_7_DAYS" -> today.minusDays(6);
            default -> today.withDayOfMonth(1); // THIS_MONTH
        };
        long days = ChronoUnit.DAYS.between(from, today) + 1;
        LocalDate prevFrom = from.minusDays(days);
        LocalDate prevTo = from.minusDays(1);

        BigDecimal revenue = revenueBetween(bookings, from, today);
        BigDecimal prevRevenue = revenueBetween(bookings, prevFrom, prevTo);
        Double revenueChangePct = prevRevenue.signum() == 0 ? null
                : round1(revenue.subtract(prevRevenue).multiply(BigDecimal.valueOf(100))
                        .divide(prevRevenue, 4, RoundingMode.HALF_UP).doubleValue());

        double occupancyPct = averageOccupancy(bookings, from, today, totalRooms);
        double prevOccupancy = averageOccupancy(bookings, prevFrom, prevTo, totalRooms);

        int bookingsInPeriod = (int) bookings.stream()
                .filter(b -> b.getCreatedAt() != null)
                .filter(b -> inRange(b.getCreatedAt().toLocalDate(), from, today))
                .count();
        int newBookings24h = (int) bookings.stream()
                .filter(b -> b.getCreatedAt() != null && !b.getCreatedAt().isBefore(now.minusHours(24)))
                .count();
        // Tính cả đơn đã nhận / đã trả phòng trong ngày, để con số không tụt khi lễ tân xử lý xong
        int checkInsToday = (int) bookings.stream()
                .filter(b -> (b.getStatus() == BookingStatus.CONFIRMED && today.equals(b.getCheckInDate()))
                        || sameDay(b.getCheckedInAt(), today))
                .count();
        int checkOutsToday = (int) bookings.stream()
                .filter(b -> (b.getStatus() == BookingStatus.CHECKED_IN && today.equals(b.getCheckOutDate()))
                        || sameDay(b.getCheckedOutAt(), today))
                .count();

        PartnerDashboardDataDto.DashboardKpis kpis = PartnerDashboardDataDto.DashboardKpis.builder()
                .revenue(revenue)
                .revenueChangePct(revenueChangePct)
                .occupancyPct(occupancyPct)
                .occupancyChangePct(round1(occupancyPct - prevOccupancy))
                .occupancyTargetPct(OCCUPANCY_TARGET_PCT)
                .bookings(bookingsInPeriod)
                .newBookings24h(newBookings24h)
                .checkInsToday(checkInsToday)
                .checkOutsToday(checkOutsToday)
                .build();

        // ── Xu hướng 14 ngày ─────────────────────────────────────────────────
        List<PartnerDashboardDataDto.DailyTrendPoint> trend = new ArrayList<>();
        for (LocalDate d = today.minusDays(TREND_DAYS - 1L); !d.isAfter(today); d = d.plusDays(1)) {
            trend.add(PartnerDashboardDataDto.DailyTrendPoint.builder()
                    .date(d.toString())
                    .revenue(revenueBetween(bookings, d, d))
                    .occupancyPct(occupancyOn(bookings, d, totalRooms))
                    .build());
        }

        // ── Tình trạng phòng (inventory_rooms) ───────────────────────────────
        PartnerDashboardDataDto.RoomStatusSummary roomSummary = PartnerDashboardDataDto.RoomStatusSummary.builder()
                .occupied(countRooms(rooms, RoomStatus.OCCUPIED))
                .vacantReady(countRooms(rooms, RoomStatus.AVAILABLE))
                .cleaning(countRooms(rooms, RoomStatus.CLEANING))
                .maintenance(countRooms(rooms, RoomStatus.MAINTENANCE))
                .build();

        // ── Việc cần xử lý ───────────────────────────────────────────────────
        int pendingCancellations = (int) bookings.stream()
                .filter(b -> "PENDING".equalsIgnoreCase(b.getCancellationStatus())).count();
        int overdueArrivals = (int) bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED && b.getCheckInDate() != null && b.getCheckInDate().isBefore(today))
                .count();
        int arrivingNotCheckedIn = (int) bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED && today.equals(b.getCheckInDate()))
                .count();
        LocalDateTime reviewDeadline = now.minusHours(REVIEW_REPLY_SLA_HOURS);
        int overdueReviews = (int) reviewRepository.findByHotelIdOrderByCreatedAtDesc(hotelId).stream()
                .filter(r -> r.getStatus() == ReviewStatus.VISIBLE)
                .filter(r -> r.getReplyContent() == null || r.getReplyContent().isBlank())
                .filter(r -> r.getCreatedAt() != null && r.getCreatedAt().isBefore(reviewDeadline))
                .count();

        List<PartnerDashboardDataDto.UrgentTask> tasks = new ArrayList<>();
        addTask(tasks, "cancellations", "yêu cầu hủy chờ duyệt", pendingCancellations, "/partner/cancellations");
        addTask(tasks, "overdue", "đơn quá giờ nhận phòng", overdueArrivals, "/partner/cancellations?tab=overdue");
        addTask(tasks, "arrivals", "khách đến hôm nay chưa nhận phòng", arrivingNotCheckedIn, "/partner/bookings?quick=ARRIVING_TODAY");
        addTask(tasks, "reviews", "đánh giá quá hạn phản hồi", overdueReviews, "/partner/reviews");

        // ── Đơn gần nhất: đang ở / sắp đến trong 3 ngày ──────────────────────
        Optional<HotelPolicy> policy = hotelPolicyRepository.findByHotelId(hotelId);
        String checkInFrom = hhmm(policy.map(HotelPolicy::getCheckInFrom).orElse(null), "14:00");
        String checkOutUntil = hhmm(policy.map(HotelPolicy::getCheckOutUntil).orElse(null), "12:00");
        Map<Long, RoomType> typeById = roomTypes.stream().collect(Collectors.toMap(RoomType::getId, Function.identity()));

        List<PartnerDashboardDataDto.RecentBooking> recents = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CHECKED_IN || b.getStatus() == BookingStatus.CONFIRMED)
                .filter(b -> b.getCheckInDate() != null && b.getCheckOutDate() != null)
                .filter(b -> !b.getCheckInDate().isAfter(today.plusDays(3)) && !b.getCheckOutDate().isBefore(today))
                .map(b -> toRecent(b, today, checkInFrom, checkOutUntil,
                        typeById.get(PartnerAuthHelper.parseNumericId(b.getRoomTypeId()))))
                .sorted(Comparator.comparing((PartnerDashboardDataDto.RecentBooking r) -> RECENT_ORDER.get(r.getStayStatus()))
                        .thenComparing(PartnerDashboardDataDto.RecentBooking::getCheckIn))
                .toList();

        return PartnerDashboardDataDto.builder()
                .syncedAt(OffsetDateTime.now().toString())
                .today(today.toString())
                .kpis(kpis)
                .trend(trend)
                .roomStatus(roomSummary)
                .urgentTasks(tasks)
                .recentBookings(recents)
                .totalBookings(bookings.size())
                .build();
    }

    @Transactional(readOnly = true)
    public List<PartnerNotificationDto> getNotifications(Long hotelId) {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        if (hotelId != null) authHelper.assertOwnsHotel(hotelId);
        List<PartnerNotification> list = hotelId != null
                ? notificationRepository.findByPartnerProfileIdAndHotelIdOrderByCreatedAtDesc(profile.getId(), hotelId)
                : notificationRepository.findByPartnerProfileIdOrderByCreatedAtDesc(profile.getId());

        return list.stream().map(n -> PartnerNotificationDto.builder()
                .id(n.getId())
                .title(n.getTitle())
                .description(n.getDescription())
                .time(n.getTimeLabel() != null ? n.getTimeLabel() : "Gần đây")
                .unread(!n.isRead())
                .to(n.getToUrl())
                .build()
        ).collect(Collectors.toList());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Doanh thu = tổng tiền đơn đã hoàn tất, ghi nhận theo ngày trả phòng. */
    private static BigDecimal revenueBetween(List<Booking> bookings, LocalDate from, LocalDate to) {
        return bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.COMPLETED && inRange(b.getCheckOutDate(), from, to))
                .map(b -> b.getTotal() != null ? b.getTotal() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Công suất ngày d = số phòng có khách đêm d (đang ở / đã ở) / tổng phòng mở bán. */
    private static double occupancyOn(List<Booking> bookings, LocalDate d, int totalRooms) {
        if (totalRooms <= 0) return 0;
        int occupied = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CHECKED_IN || b.getStatus() == BookingStatus.COMPLETED)
                .filter(b -> b.getCheckInDate() != null && b.getCheckOutDate() != null)
                .filter(b -> !b.getCheckInDate().isAfter(d) && b.getCheckOutDate().isAfter(d))
                .mapToInt(b -> Math.max(1, b.getNumberOfRooms()))
                .sum();
        return Math.min(100.0, round1(occupied * 100.0 / totalRooms));
    }

    private static double averageOccupancy(List<Booking> bookings, LocalDate from, LocalDate to, int totalRooms) {
        double sum = 0;
        int n = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            sum += occupancyOn(bookings, d, totalRooms);
            n++;
        }
        return n == 0 ? 0 : round1(sum / n);
    }

    private static PartnerDashboardDataDto.RecentBooking toRecent(Booking b, LocalDate today, String checkInFrom,
                                                                  String checkOutUntil, RoomType roomType) {
        boolean departing = b.getStatus() == BookingStatus.CHECKED_IN && today.equals(b.getCheckOutDate());
        String stayStatus = departing ? "DEPARTING"
                : b.getStatus() == BookingStatus.CHECKED_IN ? "IN_HOUSE"
                : today.equals(b.getCheckInDate()) ? "ARRIVING"
                : "CONFIRMED";

        BigDecimal total = b.getTotal() != null ? b.getTotal() : BigDecimal.ZERO;
        BigDecimal paid = b.getPaidAmount() != null ? b.getPaidAmount() : BigDecimal.ZERO;
        boolean fullyPaid = "PAID".equalsIgnoreCase(b.getPaymentStatus()) || (total.signum() > 0 && paid.compareTo(total) >= 0);
        String paymentStatus = fullyPaid ? "PAID" : b.isPayAtHotel() ? "PAY_AT_HOTEL" : "CARD_GUARANTEE";

        String expectedTime = switch (stayStatus) {
            case "ARRIVING" -> b.getExpectedArrival() != null && !b.getExpectedArrival().isBlank() ? b.getExpectedArrival() : checkInFrom;
            case "DEPARTING" -> checkOutUntil;
            default -> null;
        };
        int guests = b.getAdults() + b.getChildren();

        return PartnerDashboardDataDto.RecentBooking.builder()
                .id(b.getId())
                .code(b.getBookingCode())
                .guestName(b.getGuestName() != null && !b.getGuestName().isBlank() ? b.getGuestName() : b.getContactName())
                .guestNote(b.getSpecialRequest() != null ? b.getSpecialRequest() : "")
                .roomType(roomType != null ? roomType.getName() : (b.getRoomName() != null ? b.getRoomName() : ""))
                .roomNumber(b.getRoomNumber() != null ? b.getRoomNumber() : "chưa gán")
                .bedInfo(roomType != null && roomType.getBedType() != null ? roomType.getBedType() : "")
                .checkIn(b.getCheckInDate().toString())
                .checkOut(b.getCheckOutDate().toString())
                .guests(guests > 0 ? guests : b.getNumberOfGuests())
                .totalAmount(total)
                .paymentMethod(b.isPayAtHotel() ? "Thanh toán tại khách sạn"
                        : (b.getPaymentMethod() != null ? b.getPaymentMethod() : ""))
                .paymentStatus(paymentStatus)
                .stayStatus(stayStatus)
                .expectedTime(expectedTime)
                .build();
    }

    private static void addTask(List<PartnerDashboardDataDto.UrgentTask> tasks, String id, String label, int count, String to) {
        if (count > 0) {
            tasks.add(PartnerDashboardDataDto.UrgentTask.builder().id(id).label(label).count(count).to(to).build());
        }
    }

    private static int countRooms(List<Room> rooms, RoomStatus status) {
        return (int) rooms.stream().filter(r -> r.getStatus() == status).count();
    }

    private static boolean inRange(LocalDate d, LocalDate from, LocalDate to) {
        return d != null && !d.isBefore(from) && !d.isAfter(to);
    }

    private static boolean sameDay(LocalDateTime t, LocalDate d) {
        return t != null && t.toLocalDate().equals(d);
    }

    private static String hhmm(LocalTime t, String fallback) {
        return t == null ? fallback : String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
