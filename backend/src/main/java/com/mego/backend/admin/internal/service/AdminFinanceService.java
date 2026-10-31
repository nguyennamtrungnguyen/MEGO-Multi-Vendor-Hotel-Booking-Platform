package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.PayoutApprovalRequest;
import com.mego.backend.admin.internal.dto.SettlementPartnerDto;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminFinanceService {

    private final BookingRepository bookingRepository;
    private final HotelRepository hotelRepository;
    private final AdminAuditLogService auditLogService;

    // Giữ trạng thái approval của payout trong runtime / cache
    private final Map<String, String> payoutStatusMap = new HashMap<>();

    @Transactional(readOnly = true)
    public List<SettlementPartnerDto> getSettlementPartners(String period, String location, String search) {
        List<Hotel> hotels = hotelRepository.findAll();
        List<Booking> allBookings = bookingRepository.findAll();

        Map<Long, List<Booking>> hotelBookings = allBookings.stream()
                .filter(b -> b.getHotelId() != null)
                .collect(Collectors.groupingBy(Booking::getHotelId));

        List<SettlementPartnerDto> results = new ArrayList<>();

        for (Hotel hotel : hotels) {
            List<Booking> bookings = hotelBookings.getOrDefault(hotel.getId(), Collections.emptyList());

            int orderCount = bookings.size();
            BigDecimal totalGmv = bookings.stream()
                    .map(Booking::getTotal)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Mặc định hoa hồng sàn 15% nếu chưa cấu hình
            double commissionRate = 15.0;
            BigDecimal commissionAmount = totalGmv.multiply(BigDecimal.valueOf(commissionRate / 100.0))
                    .setScale(0, RoundingMode.HALF_UP);
            BigDecimal netPayout = totalGmv.subtract(commissionAmount);

            String partnerKey = "p-" + hotel.getId();
            String currentStatus = payoutStatusMap.getOrDefault(partnerKey, orderCount > 0 ? "pending_w4" : "paid");
            String statusLabel = "paid".equals(currentStatus) ? "Đã chi trả Payout"
                    : "pending_w4".equals(currentStatus) ? "Chờ duyệt lệnh Payout"
                    : "Đang đối soát ngân hàng";

            String code = hotel.getName() != null && hotel.getName().length() >= 2
                    ? hotel.getName().substring(0, 2).toUpperCase()
                    : "HT";

            SettlementPartnerDto dto = SettlementPartnerDto.builder()
                    .id(partnerKey)
                    .code(code)
                    .name(hotel.getName() != null ? hotel.getName() : "Khách sạn #" + hotel.getId())
                    .hotelCode("#HTL-" + String.format("%04d", hotel.getId()))
                    .location(hotel.getCity() != null ? hotel.getCity() : "Toàn quốc")
                    .orderCount(orderCount)
                    .totalGmv(totalGmv)
                    .commissionRate(commissionRate)
                    .commissionAmount(commissionAmount)
                    .netPayout(netPayout)
                    .status(currentStatus)
                    .statusLabel(statusLabel)
                    .build();

            // Lọc theo search & location
            boolean matchSearch = search == null || search.trim().isEmpty()
                    || dto.getName().toLowerCase().contains(search.toLowerCase())
                    || dto.getHotelCode().toLowerCase().contains(search.toLowerCase())
                    || dto.getLocation().toLowerCase().contains(search.toLowerCase());

            boolean matchLocation = location == null || location.equalsIgnoreCase("all")
                    || dto.getLocation().equalsIgnoreCase(location);

            if (matchSearch && matchLocation) {
                results.add(dto);
            }
        }

        return results;
    }

    @Transactional
    public SettlementPartnerDto approvePayout(String partnerId, PayoutApprovalRequest request, String adminEmail) {
        payoutStatusMap.put(partnerId, "paid");

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "Phê duyệt Payout",
                "PAYOUT",
                partnerId,
                "Đã duyệt lệnh chuyển khoản hoa hồng đối tác " + partnerId + " (Ghi chú: " + request.getNote() + ")"
        );

        // Trả về dữ liệu cập nhật
        Long hotelId = 1L;
        try {
            hotelId = Long.parseLong(partnerId.replace("p-", ""));
        } catch (Exception ignored) {}

        Hotel hotel = hotelRepository.findById(hotelId).orElse(null);
        String name = hotel != null ? hotel.getName() : "Đối tác " + partnerId;

        return SettlementPartnerDto.builder()
                .id(partnerId)
                .code("PD")
                .name(name)
                .hotelCode("#HTL-" + hotelId)
                .location(hotel != null && hotel.getCity() != null ? hotel.getCity() : "Toàn quốc")
                .orderCount(0)
                .totalGmv(request.getAmount() != null ? request.getAmount() : BigDecimal.ZERO)
                .commissionRate(15.0)
                .commissionAmount(BigDecimal.ZERO)
                .netPayout(request.getAmount() != null ? request.getAmount() : BigDecimal.ZERO)
                .status("paid")
                .statusLabel("Đã chi trả Payout")
                .build();
    }
}
