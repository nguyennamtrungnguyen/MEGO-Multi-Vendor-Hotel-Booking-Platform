package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.PayoutApprovalRequest;
import com.mego.backend.admin.internal.dto.SettlementPartnerDto;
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

        Map<String, List<Booking>> hotelBookings = allBookings.stream()
                .filter(b -> b.getHotelId() != null)
                .collect(Collectors.groupingBy(Booking::getHotelId));

        List<SettlementPartnerDto> results = new ArrayList<>();

        for (Hotel hotel : hotels) {
            // Đơn mới lưu id số; đơn cũ có thể còn lưu slug → gộp cả hai
            List<Booking> bookings = new ArrayList<>(hotelBookings.getOrDefault(String.valueOf(hotel.getId()), Collections.emptyList()));
            if (hotel.getSlug() != null) {
                bookings.addAll(hotelBookings.getOrDefault(hotel.getSlug(), Collections.emptyList()));
            }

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

            String hotelLoc = hotel.getAddress() != null ? hotel.getAddress() : "Toàn quốc";

            SettlementPartnerDto dto = SettlementPartnerDto.builder()
                    .id(partnerKey)
                    .code(code)
                    .name(hotel.getName() != null ? hotel.getName() : "Khách sạn #" + hotel.getId())
                    .hotelCode("#HTL-" + String.format("%04d", hotel.getId()))
                    .location(hotelLoc)
                    .orderCount(orderCount)
                    .totalGmv(totalGmv.doubleValue())
                    .commissionRate(commissionRate)
                    .commissionAmount(commissionAmount.doubleValue())
                    .netPayout(netPayout.doubleValue())
                    .status(currentStatus)
                    .statusLabel(statusLabel)
                    .build();

            // Lọc theo search & location
            boolean matchSearch = search == null || search.trim().isEmpty()
                    || dto.getName().toLowerCase().contains(search.toLowerCase())
                    || dto.getHotelCode().toLowerCase().contains(search.toLowerCase())
                    || dto.getLocation().toLowerCase().contains(search.toLowerCase());

            boolean matchLocation = location == null || location.equalsIgnoreCase("all")
                    || dto.getLocation().toLowerCase().contains(location.toLowerCase());

            if (matchSearch && matchLocation) {
                results.add(dto);
            }
        }

        return results;
    }

    @Transactional
    public SettlementPartnerDto approvePayout(String partnerId, PayoutApprovalRequest request, String adminEmail) {
        payoutStatusMap.put(partnerId, "paid");

        String note = request != null && request.getNote() != null ? request.getNote() : "";
        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "Phê duyệt Payout",
                "PAYOUT",
                partnerId,
                "Đã duyệt lệnh chuyển khoản hoa hồng đối tác " + partnerId + (note.isEmpty() ? "" : " (Ghi chú: " + note + ")")
        );

        // Trả về dữ liệu cập nhật
        Long hotelId = 1L;
        try {
            hotelId = Long.parseLong(partnerId.replace("p-", ""));
        } catch (Exception ignored) {}

        Hotel hotel = hotelRepository.findById(hotelId).orElse(null);
        String name = hotel != null ? hotel.getName() : "Đối tác " + partnerId;
        String loc = hotel != null && hotel.getAddress() != null ? hotel.getAddress() : "Toàn quốc";
        double amount = request != null && request.getAmount() != null ? request.getAmount().doubleValue() : 0.0;

        return SettlementPartnerDto.builder()
                .id(partnerId)
                .code("PD")
                .name(name)
                .hotelCode("#HTL-" + hotelId)
                .location(loc)
                .orderCount(0)
                .totalGmv(amount)
                .commissionRate(15.0)
                .commissionAmount(0.0)
                .netPayout(amount)
                .status("paid")
                .statusLabel("Đã chi trả Payout")
                .build();
    }
}
