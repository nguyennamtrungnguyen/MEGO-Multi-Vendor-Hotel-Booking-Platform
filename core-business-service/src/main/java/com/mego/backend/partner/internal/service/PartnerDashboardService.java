package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.inventory.internal.domain.RoomStatus;
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.entity.PartnerNotification;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerNotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerDashboardService {

    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;
    private final PartnerNotificationRepository notificationRepository;
    private final PartnerAuthHelper authHelper;

    @Transactional(readOnly = true)
    public PartnerDashboardDataDto getDashboard(Long hotelId, String period) {
        String today = LocalDate.now().toString();

        List<Booking> bookings = bookingRepository.findByHotelIdOrderByCreatedAtDesc(hotelId.toString());
        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(hotelId);
        List<Long> typeIds = roomTypes.stream().map(RoomType::getId).collect(Collectors.toList());
        List<Room> rooms = typeIds.isEmpty() ? List.of() : roomRepository.findByRoomTypeIdIn(typeIds);

        int totalRooms = roomTypes.stream().mapToInt(RoomType::getTotalRooms).sum();

        // KPIs
        BigDecimal revenue = bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.COMPLETED)
                .map(b -> b.getTotal() != null ? b.getTotal() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int checkInsToday = (int) bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED && today.equals(b.getCheckInDate() != null ? b.getCheckInDate().toString() : ""))
                .count();

        int checkOutsToday = (int) bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CHECKED_IN && today.equals(b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : ""))
                .count();

        PartnerDashboardDataDto.DashboardKpis kpis = PartnerDashboardDataDto.DashboardKpis.builder()
                .revenue(revenue)
                .revenueGrowth(8.5)
                .occupancyRate(72.0)
                .occupancyGrowth(3.2)
                .totalBookings(bookings.size())
                .bookingsGrowth(12)
                .checkInsToday(checkInsToday)
                .checkOutsToday(checkOutsToday)
                .build();

        // Room Status
        int occupied = (int) rooms.stream().filter(r -> r.getStatus() == RoomStatus.OCCUPIED).count();
        int vacantReady = (int) rooms.stream().filter(r -> r.getStatus() == RoomStatus.AVAILABLE).count();
        int cleaning = (int) rooms.stream().filter(r -> r.getStatus() == RoomStatus.CLEANING).count();
        int maintenance = (int) rooms.stream().filter(r -> r.getStatus() == RoomStatus.MAINTENANCE).count();

        PartnerDashboardDataDto.RoomStatusSummary roomSummary = PartnerDashboardDataDto.RoomStatusSummary.builder()
                .occupied(occupied)
                .vacantReady(vacantReady)
                .cleaning(cleaning)
                .maintenance(maintenance)
                .build();

        // Urgent Tasks
        int pendingCancellations = (int) bookings.stream().filter(b -> "PENDING".equalsIgnoreCase(b.getCancellationStatus())).count();
        int overdueArrivals = (int) bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED && b.getCheckInDate() != null && b.getCheckInDate().toString().compareTo(today) < 0)
                .count();

        List<PartnerDashboardDataDto.UrgentTask> tasks = new ArrayList<>();
        if (pendingCancellations > 0) {
            tasks.add(PartnerDashboardDataDto.UrgentTask.builder()
                    .id("cancellations")
                    .label("yêu cầu hủy chờ duyệt")
                    .count(pendingCancellations)
                    .to("/partner/cancellations")
                    .build());
        }
        if (overdueArrivals > 0) {
            tasks.add(PartnerDashboardDataDto.UrgentTask.builder()
                    .id("overdue")
                    .label("đơn quá giờ nhận phòng")
                    .count(overdueArrivals)
                    .to("/partner/cancellations?tab=overdue")
                    .build());
        }
        if (checkInsToday > 0) {
            tasks.add(PartnerDashboardDataDto.UrgentTask.builder()
                    .id("arrivals")
                    .label("khách đến hôm nay chưa nhận phòng")
                    .count(checkInsToday)
                    .to("/partner/bookings?quick=ARRIVING_TODAY")
                    .build());
        }

        // Recent Bookings
        List<PartnerDashboardDataDto.RecentBooking> recents = bookings.stream().limit(6).map(b -> {
            String stayStatus = "CONFIRMED";
            if (b.getStatus() == BookingStatus.CHECKED_IN) {
                stayStatus = today.equals(b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : "") ? "DEPARTING" : "IN_HOUSE";
            } else if (today.equals(b.getCheckInDate() != null ? b.getCheckInDate().toString() : "")) {
                stayStatus = "ARRIVING";
            }

            return PartnerDashboardDataDto.RecentBooking.builder()
                    .id(b.getId())
                    .code(b.getBookingCode())
                    .guestName(b.getGuestName() != null ? b.getGuestName() : b.getContactName())
                    .guestNote(b.getSpecialRequest() != null ? b.getSpecialRequest() : "")
                    .roomType(b.getRoomName() != null ? b.getRoomName() : "Hạng phòng tiêu chuẩn")
                    .roomNumber(b.getRoomNumber() != null ? b.getRoomNumber() : "chưa gán")
                    .bedInfo("1 giường King")
                    .checkIn(b.getCheckInDate() != null ? b.getCheckInDate().toString() : today)
                    .checkOut(b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : today)
                    .guests(b.getNumberOfGuests() > 0 ? b.getNumberOfGuests() : 2)
                    .totalAmount(b.getTotal() != null ? b.getTotal() : BigDecimal.ZERO)
                    .paymentMethod(b.getPaymentMethod() != null ? b.getPaymentMethod() : "PAY_AT_HOTEL")
                    .paymentStatus("PAID")
                    .stayStatus(stayStatus)
                    .expectedTime(b.getExpectedArrival() != null ? b.getExpectedArrival() : "14:00")
                    .build();
        }).collect(Collectors.toList());

        // Chart
        List<String> labels = List.of("T2", "T3", "T4", "T5", "T6", "T7", "CN");
        List<BigDecimal> current = List.of(
                new BigDecimal("5200000"), new BigDecimal("6100000"), new BigDecimal("4800000"),
                new BigDecimal("7200000"), new BigDecimal("8500000"), new BigDecimal("11200000"), new BigDecimal("9800000")
        );
        List<BigDecimal> previous = List.of(
                new BigDecimal("4800000"), new BigDecimal("5500000"), new BigDecimal("4200000"),
                new BigDecimal("6800000"), new BigDecimal("7900000"), new BigDecimal("9500000"), new BigDecimal("8900000")
        );

        PartnerDashboardDataDto.RevenueSeries chart = PartnerDashboardDataDto.RevenueSeries.builder()
                .labels(labels)
                .current(current)
                .previous(previous)
                .build();

        PartnerDashboardDataDto.OccupancySeries occChart = PartnerDashboardDataDto.OccupancySeries.builder()
                .dates(labels)
                .rates(List.of(65.0, 70.0, 62.0, 75.0, 85.0, 92.0, 80.0))
                .target(75.0)
                .build();

        return PartnerDashboardDataDto.builder()
                .syncedAt(LocalDateTime.now().toString())
                .today(today)
                .kpis(kpis)
                .roomStatus(roomSummary)
                .urgentTasks(tasks)
                .recentBookings(recents)
                .chart(chart)
                .occupancyChart(occChart)
                .build();
    }

    @Transactional(readOnly = true)
    public List<PartnerNotificationDto> getNotifications(Long hotelId) {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        List<PartnerNotification> list = hotelId != null
                ? notificationRepository.findByPartnerProfileIdAndHotelIdOrderByCreatedAtDesc(profile.getId(), hotelId)
                : notificationRepository.findByPartnerProfileIdOrderByCreatedAtDesc(profile.getId());

        if (list.isEmpty()) {
            return List.of(
                    PartnerNotificationDto.builder()
                            .id(1L)
                            .title("Đơn đặt phòng mới #MG-982314")
                            .description("Khách hàng Nguyễn Văn An vừa hoàn tất đặt phòng Deluxe Sea View.")
                            .time("15 phút trước")
                            .unread(true)
                            .to("/partner/bookings")
                            .build(),
                    PartnerNotificationDto.builder()
                            .id(2L)
                            .title("Yêu cầu hủy phòng #MG-458129")
                            .description("Khách yêu cầu hủy đơn do thay đổi lịch trình. Cần duyệt.")
                            .time("1 giờ trước")
                            .unread(true)
                            .to("/partner/cancellations")
                            .build()
            );
        }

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
}

