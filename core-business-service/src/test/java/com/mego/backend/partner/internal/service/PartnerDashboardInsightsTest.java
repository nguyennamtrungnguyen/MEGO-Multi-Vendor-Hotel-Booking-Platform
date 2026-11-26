package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.partner.internal.dto.DashboardInsightsDto;
import com.mego.backend.partner.internal.dto.DashboardInsightsDto.Bucket;
import com.mego.backend.partner.internal.dto.RevenueTransactionDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Quy tắc tính của các khối số liệu điều hành trên Tổng quan khách sạn. */
class PartnerDashboardInsightsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 26);

    private static Booking booking(BookingStatus status, LocalDate createdOn, LocalDate checkIn, int nights) {
        Booking b = Booking.builder()
                .bookingCode("MG-" + status + "-" + createdOn + "-" + checkIn)
                .hotelId("1")
                .roomTypeId("room-7")
                .roomName("Deluxe")
                .status(status)
                .checkInDate(checkIn)
                .checkOutDate(checkIn.plusDays(nights))
                .numberOfNights(nights)
                .numberOfRooms(1)
                .adults(2)
                .total(new BigDecimal("1000000"))
                .build();
        b.setCreatedAt(createdOn.atTime(10, 0));
        return b;
    }

    private static RoomType type(long id, String name, int rooms, boolean active) {
        RoomType t = RoomType.builder().hotelId(1L).name(name).totalRooms(rooms).active(active)
                .maxAdults(2).maxChildren(1).basePrice(BigDecimal.valueOf(1000000)).build();
        t.setId(id);
        return t;
    }

    @Test
    void thisMonthIsComparedWithTheSameFirstDaysOfThePreviousMonth() {
        DashboardWindow w = DashboardWindow.of("THIS_MONTH", TODAY);
        assertThat(w.from()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(w.prevFrom()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(w.prevTo()).isEqualTo(LocalDate.of(2026, 10, 26));
        assertThat(w.days()).isEqualTo(w.prevDays());

        // Ngày 31 so với tháng trước chỉ có 28 ngày: không tràn sang tháng sau
        DashboardWindow march = DashboardWindow.of("THIS_MONTH", LocalDate.of(2026, 3, 31));
        assertThat(march.prevFrom()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(march.prevTo()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void rollingPeriodsCompareWithTheEqualSpanRightBefore() {
        DashboardWindow week = DashboardWindow.of("LAST_7_DAYS", TODAY);
        assertThat(week.from()).isEqualTo(TODAY.minusDays(6));
        assertThat(week.prevTo()).isEqualTo(TODAY.minusDays(7));
        assertThat(week.prevDays()).isEqualTo(7);

        DashboardWindow day = DashboardWindow.of("TODAY", TODAY);
        assertThat(day.from()).isEqualTo(TODAY);
        assertThat(day.prevFrom()).isEqualTo(TODAY.minusDays(1));

        // Hành vi khách và đánh giá cần đủ mẫu: "Hôm nay" mở rộng ra 30 ngày
        assertThat(DashboardWindow.sampleOf("TODAY", TODAY).days()).isEqualTo(30);
        assertThat(DashboardWindow.sampleOf("LAST_7_DAYS", TODAY).days()).isEqualTo(7);
    }

    @Test
    void onlyConfirmedOrPaidBookingsCountAsRealBookings() {
        assertThat(PartnerDashboardInsightsService.isReal(booking(BookingStatus.CONFIRMED, TODAY, TODAY, 1))).isTrue();
        assertThat(PartnerDashboardInsightsService.isReal(booking(BookingStatus.NO_SHOW, TODAY, TODAY, 1))).isTrue();
        assertThat(PartnerDashboardInsightsService.isReal(booking(BookingStatus.PENDING_PAYMENT, TODAY, TODAY, 1))).isFalse();
        assertThat(PartnerDashboardInsightsService.isReal(booking(BookingStatus.REJECTED, TODAY, TODAY, 1))).isFalse();

        // Giữ chỗ hết hạn / khách bỏ khi chưa trả tiền: không phải hủy thật
        assertThat(PartnerDashboardInsightsService.isReal(booking(BookingStatus.CANCELLED, TODAY, TODAY, 1))).isFalse();
        Booking paidThenCancelled = booking(BookingStatus.CANCELLED, TODAY, TODAY, 1);
        paidThenCancelled.setConfirmedAt(LocalDateTime.now());
        assertThat(PartnerDashboardInsightsService.isReal(paidThenCancelled)).isTrue();
        Booking approved = booking(BookingStatus.CANCELLED, TODAY, TODAY, 1);
        approved.setCancellationStatus("APPROVED");
        assertThat(PartnerDashboardInsightsService.isReal(approved)).isTrue();
    }

    @Test
    void cancellationAndNoShowRatesIgnoreExpiredHolds() {
        DashboardWindow w = DashboardWindow.rolling(TODAY, 30);
        Booking cancelled = booking(BookingStatus.CANCELLED, TODAY.minusDays(5), TODAY.plusDays(10), 2);
        cancelled.setConfirmedAt(LocalDateTime.now());
        cancelled.setCancellationReason("Đổi lịch");
        Booking cancelled2 = booking(BookingStatus.CANCELLED, TODAY.minusDays(4), TODAY.plusDays(12), 2);
        cancelled2.setCancellationStatus("APPROVED");
        cancelled2.setCancellationReason("Đổi lịch");
        Booking expiredHold = booking(BookingStatus.CANCELLED, TODAY.minusDays(3), TODAY.plusDays(9), 2); // chưa từng trả tiền
        List<Booking> all = List.of(
                booking(BookingStatus.COMPLETED, TODAY.minusDays(20), TODAY.minusDays(15), 2),
                booking(BookingStatus.COMPLETED, TODAY.minusDays(18), TODAY.minusDays(12), 3),
                booking(BookingStatus.NO_SHOW, TODAY.minusDays(14), TODAY.minusDays(8), 1),
                booking(BookingStatus.CONFIRMED, TODAY.minusDays(2), TODAY.plusDays(5), 2),
                cancelled, cancelled2, expiredHold);

        DashboardInsightsDto.Demand d = PartnerDashboardInsightsService.demand(all, List.of(type(7, "Deluxe", 5, true)), List.of(), false, w, TODAY, false);

        assertThat(d.getBookings()).isEqualTo(6); // 7 đơn trừ giữ chỗ hết hạn
        assertThat(d.getCancellationRatePct()).isEqualTo(33.3); // 2 hủy thật / 6 đơn
        assertThat(d.getNoShowRatePct()).isEqualTo(33.3); // 1 không đến / 3 đơn đã tới hạn
        assertThat(d.getCancelReasons()).hasSize(1);
        assertThat(d.getCancelReasons().get(0).getLabel()).isEqualTo("Đổi lịch");
        assertThat(d.getCancelReasons().get(0).getCount()).isEqualTo(2);
        assertThat(d.getDiscountTotal()).as("không có quyền tiền thì không lộ tiền giảm giá").isNull();
        assertThat(d.getTopRoomTypes().get(0).getRevenue()).as("không có quyền tiền thì không lộ doanh thu hạng phòng").isNull();
    }

    @Test
    void leadTimeAndStayLengthBucketsHaveCorrectBoundaries() {
        List<Booking> kept = List.of(
                booking(BookingStatus.CONFIRMED, TODAY, TODAY, 1),               // đặt trước 0 ngày, 1 đêm
                booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(1), 2),   // 1 ngày, 2 đêm
                booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(2), 3),   // 2 ngày, 3 đêm
                booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(7), 4),   // 7 ngày, 4 đêm
                booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(8), 5),   // 8 ngày, 5 đêm
                booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(30), 9),  // 30 ngày, 9 đêm
                booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(31), 1)); // 31 ngày, 1 đêm

        assertThat(counts(PartnerDashboardInsightsService.leadBuckets(kept))).containsExactly(2, 2, 2, 1);
        assertThat(counts(PartnerDashboardInsightsService.stayBuckets(kept))).containsExactly(2, 1, 2, 2);
    }

    private static List<Integer> counts(List<Bucket> buckets) {
        return buckets.stream().map(Bucket::getCount).toList();
    }

    @Test
    void forecastCountsConfirmedRoomsPerNightAgainstActiveRoomsOnly() {
        Booking twoRooms = booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(1), 2); // đêm +1 và +2
        twoRooms.setNumberOfRooms(2);
        List<Booking> all = List.of(
                twoRooms,
                booking(BookingStatus.CONFIRMED, TODAY, TODAY.plusDays(2), 1),      // đêm +2
                booking(BookingStatus.PENDING_PAYMENT, TODAY, TODAY.plusDays(1), 1), // chưa trả tiền: không giữ phòng
                booking(BookingStatus.CANCELLED, TODAY, TODAY.plusDays(1), 1));

        var points = PartnerDashboardInsightsService.forecast(all, 4, TODAY, 14);

        assertThat(points).hasSize(14);
        assertThat(points.get(0).getRoomsBooked()).isZero();
        assertThat(points.get(1).getRoomsBooked()).isEqualTo(2);
        assertThat(points.get(1).getOccupancyPct()).isEqualTo(50.0);
        assertThat(points.get(2).getRoomsBooked()).isEqualTo(3);
        assertThat(points.get(2).getOccupancyPct()).isEqualTo(75.0);
        assertThat(points.get(3).getRoomsBooked()).isZero();
    }

    @Test
    void performanceUsesTheSameAdrAndRevparFormulaAsTheRevenueReport() {
        DashboardWindow w = DashboardWindow.rolling(TODAY, 7);
        RevenueTransactionDto stay = RevenueTransactionDto.builder().bookingId(1L).kind("STAY").recognizedOn(TODAY.minusDays(1).toString())
                .nights(2).grossAmount(new BigDecimal("2000000")).roomTypeId(7L).build();
        RevenueTransactionDto fee = RevenueTransactionDto.builder().bookingId(2L).kind("CANCELLATION_FEE").recognizedOn(TODAY.toString())
                .nights(0).grossAmount(new BigDecimal("500000")).roomTypeId(7L).build();
        RevenueTransactionDto previousStay = RevenueTransactionDto.builder().bookingId(3L).kind("STAY").recognizedOn(TODAY.minusDays(9).toString())
                .nights(1).grossAmount(new BigDecimal("1000000")).roomTypeId(7L).build();

        var p = PartnerDashboardInsightsService.performance(List.of(stay, fee, previousStay), List.of(),
                List.of(type(7, "Deluxe", 5, true), type(8, "Cũ", 10, false)), w, TODAY);

        assertThat(p.getRevenue()).as("doanh thu gồm cả phí hủy, như trang Doanh thu").isEqualByComparingTo("2500000");
        assertThat(p.getRevenueChangePct()).isEqualTo(150.0); // 2,5tr so với 1tr kỳ trước
        assertThat(p.getAdr()).isEqualByComparingTo("1000000"); // 2tr / 2 đêm, phí hủy không tính vào ADR
        assertThat(p.getAdrChangePct()).isEqualTo(0.0);
        // RevPAR: 2tr / (5 phòng đang mở bán x 7 ngày); hạng phòng đã tắt không nằm trong mẫu số
        assertThat(p.getRevpar()).isEqualByComparingTo(PartnerFinanceService.revpar(new BigDecimal("2000000"), 35));
        assertThat(p.getStays()).isEqualTo(1);
        assertThat(p.getForecast()).hasSize(14);
    }

    @Test
    void changeIsNotComputedAgainstAZeroPreviousPeriod() {
        assertThat(PartnerDashboardInsightsService.pctChange(new BigDecimal("100"), BigDecimal.ZERO)).isNull();
        assertThat(PartnerDashboardInsightsService.pctChange(new BigDecimal("150"), new BigDecimal("100"))).isEqualTo(50.0);
        assertThat(PartnerDashboardInsightsService.pctChange(new BigDecimal("50"), new BigDecimal("100"))).isEqualTo(-50.0);
        assertThat(PartnerDashboardInsightsService.rate(1, 0)).isNull();
    }
}
