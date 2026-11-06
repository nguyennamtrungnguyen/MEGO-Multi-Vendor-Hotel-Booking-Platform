package com.mego.backend.shared.internalapi;

import com.mego.backend.shared.outbox.OutboxEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ cung cấp dữ liệu nội bộ (`/internal/api/**`) trên `core-business-service`
 * để `ai-service` lấy dữ liệu khách sạn, tồn kho & giá theo thời gian thực (`VERIFIED_CONTEXT`),
 * và thực hiện đặt phòng từ khung Chatbox.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InternalCoreService {

    private final JdbcTemplate jdbcTemplate;
    private final OutboxEventService outboxEventService;

    private static final String DEFAULT_ROOM_IMAGE =
            "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=80";

    public record HotelRow(
            Long id,
            String name,
            String slug,
            String destinationName,
            String province,
            String address,
            int starRating,
            BigDecimal avgRating,
            int reviewCount,
            String checkInTime,
            String checkOutTime,
            BigDecimal distanceToCenterKm,
            String description,
            Integer freeCancelHours,
            BigDecimal cancelFeePercent,
            Boolean refundable,
            Boolean allowPayAtHotel,
            String childPolicy,
            String petPolicy
    ) {}

    public record RoomRow(
            Long id,
            Long hotelId,
            String name,
            String description,
            BigDecimal areaM2,
            int maxAdults,
            int maxChildren,
            String bedType,
            BigDecimal basePrice,
            int totalRooms,
            int availableRooms,
            int heldRooms
    ) {
        public String frontendRoomId() {
            if (description != null && description.contains("|")) {
                return description.split("\\|", 2)[0].trim();
            }
            return "room-" + id;
        }

        public String imageUrl() {
            if (description != null && description.contains("|")) {
                String url = description.split("\\|", 2)[1].trim();
                if (url.startsWith("http")) return url;
            }
            return DEFAULT_ROOM_IMAGE;
        }
    }

    public record MemberTierRow(
            String name,
            int minPoints,
            BigDecimal discountPercent,
            String benefits
    ) {}

    public record SystemStats(
            long totalHotels,
            long approvedHotels,
            long pendingHotels,
            long totalRoomTypes,
            long totalPhysicalRooms,
            long totalAvailableToday,
            long totalPartners,
            long pendingPartners,
            long totalUsers
    ) {}

    @Transactional(readOnly = true)
    public List<InternalHotelDetailDto> getInternalHotels() {
        List<HotelRow> hotels = queryHotelsFromDb(List.of());
        Map<Long, List<RoomRow>> roomsByHotel = queryRoomsByHotelFromDb();
        List<String> amenities = queryAmenitiesFromDb();
        return hotels.stream()
                .map(h -> toInternalHotelDto(h, roomsByHotel.getOrDefault(h.id(), List.of()), amenities))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<InternalHotelDetailDto> getInternalHotelById(Long id) {
        List<HotelRow> hotels = queryHotelsFromDb(List.of(id));
        Map<Long, List<RoomRow>> roomsByHotel = queryRoomsByHotelFromDb();
        List<String> amenities = queryAmenitiesFromDb();
        return hotels.stream()
                .filter(h -> h.id().equals(id))
                .findFirst()
                .map(h -> toInternalHotelDto(h, roomsByHotel.getOrDefault(h.id(), List.of()), amenities));
    }

    @Transactional(readOnly = true)
    public InternalRealtimeContextResponse buildRealtimeContext(InternalRealtimeContextRequest req) {
        List<Long> hotelIds = (req != null && req.getHotelIds() != null) ? req.getHotelIds() : List.of();
        String role = (req != null && req.getRole() != null && !req.getRole().isBlank()) ? req.getRole() : "CUSTOMER";

        List<HotelRow> hotels = queryHotelsFromDb(hotelIds);
        Map<Long, List<RoomRow>> roomsByHotel = queryRoomsByHotelFromDb();
        List<MemberTierRow> memberTiers = queryMemberTiersFromDb();
        List<String> amenities = queryAmenitiesFromDb();
        SystemStats stats = querySystemStatsFromDb();

        String verifiedContext = buildDatabaseContextSnapshot(hotels, roomsByHotel, memberTiers, amenities, stats, role);
        List<InternalHotelDetailDto> hotelDtos = hotels.stream()
                .map(h -> toInternalHotelDto(h, roomsByHotel.getOrDefault(h.id(), List.of()), amenities))
                .toList();

        return InternalRealtimeContextResponse.builder()
                .verifiedContext(verifiedContext)
                .hotels(hotelDtos)
                .build();
    }

    @Transactional
    public ChatBookingResponseDto createBookingFromChat(ChatBookingRequestDto request, Long headerUserId) {
        LocalDate checkInDate;
        LocalDate checkOutDate;
        try {
            checkInDate = LocalDate.parse(request.getCheckIn());
            checkOutDate = LocalDate.parse(request.getCheckOut());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Ngày nhận và trả phòng không hợp lệ.");
        }

        long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        if (nights < 1) {
            throw new IllegalArgumentException("Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 đêm.");
        }

        List<HotelRow> hotels = queryHotelsFromDb(List.of());
        Map<Long, List<RoomRow>> roomsByHotel = queryRoomsByHotelFromDb();

        HotelRow matchedHotel = hotels.stream()
                .filter(h -> h.slug().equalsIgnoreCase(request.getHotelId()) || String.valueOf(h.id()).equals(request.getHotelId()))
                .findFirst()
                .orElse(hotels.isEmpty() ? null : hotels.getFirst());

        if (matchedHotel == null) {
            throw new IllegalArgumentException("Không tìm thấy khách sạn trong hệ thống.");
        }

        List<RoomRow> hotelRooms = roomsByHotel.getOrDefault(matchedHotel.id(), List.of());
        RoomRow matchedRoom = hotelRooms.stream()
                .filter(r -> (request.getRoomDbId() != null && r.id().equals(request.getRoomDbId()))
                        || r.frontendRoomId().equalsIgnoreCase(request.getRoomId()))
                .findFirst()
                .orElse(hotelRooms.isEmpty() ? null : hotelRooms.getFirst());

        if (matchedRoom == null) {
            throw new IllegalArgumentException("Không tìm thấy hạng phòng trong hệ thống.");
        }

        if (request.getRooms() > matchedRoom.availableRooms()) {
            throw new IllegalArgumentException(
                    "Hiện chỉ còn " + matchedRoom.availableRooms() + " phòng trống cho hạng phòng này.");
        }

        int updated = jdbcTemplate.update("""
                UPDATE inventory_room_inventories
                SET available_rooms = GREATEST(available_rooms - ?, 0),
                    held_rooms = held_rooms + ?,
                    version = version + 1,
                    updated_at = NOW()
                WHERE room_type_id = ? AND date = CURDATE() AND available_rooms >= ?
                """,
                request.getRooms(), request.getRooms(), matchedRoom.id(), request.getRooms());

        int remainingRooms = Math.max(0, matchedRoom.availableRooms() - request.getRooms());
        if (updated == 0 && matchedRoom.availableRooms() < request.getRooms()) {
            throw new IllegalArgumentException("Hạng phòng này vừa hết chỗ trống. Quý khách vui lòng chọn hạng phòng khác.");
        }

        BigDecimal subtotal = matchedRoom.basePrice()
                .multiply(BigDecimal.valueOf(nights))
                .multiply(BigDecimal.valueOf(request.getRooms()));
        BigDecimal tax = subtotal.multiply(new BigDecimal("0.10"));
        BigDecimal totalAmount = subtotal.add(tax);

        String bookingCode = "MEGO-" + LocalDate.now().getYear() + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

        Long resolvedUserId = headerUserId;
        if (resolvedUserId == null) {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getDetails() instanceof Long uid) {
                resolvedUserId = uid;
            }
        }
        if (outboxEventService != null) {
            outboxEventService.recordBookingConfirmed(
                    null,
                    bookingCode,
                    resolvedUserId,
                    matchedHotel.id(),
                    matchedRoom.id(),
                    totalAmount
            );
        }

        return ChatBookingResponseDto.builder()
                .success(true)
                .bookingCode(bookingCode)
                .message("Đặt phòng thành công.")
                .hotelId(matchedHotel.slug())
                .hotelName(matchedHotel.name())
                .roomId(matchedRoom.frontendRoomId())
                .roomName(matchedRoom.name())
                .checkIn(request.getCheckIn())
                .checkOut(request.getCheckOut())
                .nights((int) nights)
                .rooms(request.getRooms())
                .pricePerNight(matchedRoom.basePrice())
                .totalAmount(totalAmount)
                .remainingAvailableRooms(remainingRooms)
                .build();
    }

    private InternalHotelDetailDto toInternalHotelDto(
            HotelRow h, List<RoomRow> rooms, List<String> amenities) {
        return InternalHotelDetailDto.builder()
                .id(h.id())
                .name(h.name())
                .slug(h.slug())
                .destinationName(h.destinationName())
                .province(h.province())
                .address(h.address())
                .starRating(h.starRating())
                .avgRating(h.avgRating())
                .reviewCount(h.reviewCount())
                .checkInTime(h.checkInTime())
                .checkOutTime(h.checkOutTime())
                .distanceToCenterKm(h.distanceToCenterKm())
                .description(h.description())
                .freeCancelHours(h.freeCancelHours())
                .cancelFeePercent(h.cancelFeePercent())
                .refundable(h.refundable())
                .allowPayAtHotel(h.allowPayAtHotel())
                .childPolicy(h.childPolicy())
                .petPolicy(h.petPolicy())
                .amenities(amenities)
                .rooms(rooms)
                .build();
    }

    private List<HotelRow> queryHotelsFromDb(List<Long> matchedHotelIds) {
        try {
            if (matchedHotelIds == null || matchedHotelIds.isEmpty()) {
                return jdbcTemplate.query("""
                        SELECT h.id, h.name, h.slug,
                               d.name AS destination_name, d.province,
                               h.address, h.star_rating, h.avg_rating, h.review_count,
                               h.check_in_time, h.check_out_time, h.distance_to_center_km, h.description,
                               p.free_cancel_before_hours, p.cancellation_fee_percent,
                               p.refundable, p.allow_pay_at_hotel, p.child_policy, p.pet_policy
                        FROM hotel_hotels h
                        LEFT JOIN hotel_destinations d ON h.destination_id = d.id
                        LEFT JOIN hotel_policies p ON p.hotel_id = h.id
                        WHERE h.active = true AND h.approval_status = 'APPROVED'
                        ORDER BY h.star_rating DESC, h.avg_rating DESC
                        LIMIT 20
                        """,
                        (rs, rowNum) -> new HotelRow(
                                rs.getLong("id"),
                                rs.getString("name"),
                                rs.getString("slug"),
                                rs.getString("destination_name"),
                                rs.getString("province"),
                                rs.getString("address"),
                                rs.getInt("star_rating"),
                                rs.getBigDecimal("avg_rating"),
                                rs.getInt("review_count"),
                                rs.getString("check_in_time"),
                                rs.getString("check_out_time"),
                                rs.getBigDecimal("distance_to_center_km"),
                                rs.getString("description"),
                                (Integer) rs.getObject("free_cancel_before_hours"),
                                rs.getBigDecimal("cancellation_fee_percent"),
                                (Boolean) rs.getObject("refundable"),
                                (Boolean) rs.getObject("allow_pay_at_hotel"),
                                rs.getString("child_policy"),
                                rs.getString("pet_policy")
                        ));
            }

            String inSql = String.join(",", Collections.nCopies(matchedHotelIds.size(), "?"));
            String sql = String.format("""
                    SELECT h.id, h.name, h.slug,
                           d.name AS destination_name, d.province,
                           h.address, h.star_rating, h.avg_rating, h.review_count,
                           h.check_in_time, h.check_out_time, h.distance_to_center_km, h.description,
                           p.free_cancel_before_hours, p.cancellation_fee_percent,
                           p.refundable, p.allow_pay_at_hotel, p.child_policy, p.pet_policy
                    FROM hotel_hotels h
                    LEFT JOIN hotel_destinations d ON h.destination_id = d.id
                    LEFT JOIN hotel_policies p ON p.hotel_id = h.id
                    WHERE h.active = true AND h.approval_status = 'APPROVED' AND h.id IN (%s)
                    """, inSql);

            return jdbcTemplate.query(sql, (rs, rowNum) -> new HotelRow(
                    rs.getLong("id"),
                    rs.getString("name"),
                    rs.getString("slug"),
                    rs.getString("destination_name"),
                    rs.getString("province"),
                    rs.getString("address"),
                    rs.getInt("star_rating"),
                    rs.getBigDecimal("avg_rating"),
                    rs.getInt("review_count"),
                    rs.getString("check_in_time"),
                    rs.getString("check_out_time"),
                    rs.getBigDecimal("distance_to_center_km"),
                    rs.getString("description"),
                    (Integer) rs.getObject("free_cancel_before_hours"),
                    rs.getBigDecimal("cancellation_fee_percent"),
                    (Boolean) rs.getObject("refundable"),
                    (Boolean) rs.getObject("allow_pay_at_hotel"),
                    rs.getString("child_policy"),
                    rs.getString("pet_policy")
            ), matchedHotelIds.toArray());
        } catch (Exception ex) {
            log.warn("[InternalCoreService] Không thể truy vấn bảng hotel_hotels: {}", ex.getMessage());
            return List.of();
        }
    }

    private Map<Long, List<RoomRow>> queryRoomsByHotelFromDb() {
        try {
            List<RoomRow> rows = jdbcTemplate.query("""
                    SELECT rt.id, rt.hotel_id, rt.name, rt.description, rt.area_m2,
                           rt.max_adults, rt.max_children, rt.bed_type,
                           COALESCE(ri.price, rt.base_price) AS effective_price,
                           rt.total_rooms,
                           COALESCE(ri.available_rooms, rt.total_rooms) AS available_rooms,
                           COALESCE(ri.held_rooms, 0) AS held_rooms
                    FROM inventory_room_types rt
                    LEFT JOIN inventory_room_inventories ri
                           ON ri.room_type_id = rt.id AND ri.date = CURDATE()
                    WHERE rt.active = true
                    ORDER BY effective_price ASC
                    """,
                    (rs, rowNum) -> new RoomRow(
                            rs.getLong("id"),
                            rs.getLong("hotel_id"),
                            rs.getString("name"),
                            rs.getString("description"),
                            rs.getBigDecimal("area_m2"),
                            rs.getInt("max_adults"),
                            rs.getInt("max_children"),
                            rs.getString("bed_type"),
                            rs.getBigDecimal("effective_price"),
                            rs.getInt("total_rooms"),
                            rs.getInt("available_rooms"),
                            rs.getInt("held_rooms")
                    ));
            return rows.stream().collect(Collectors.groupingBy(RoomRow::hotelId));
        } catch (Exception ex) {
            log.warn("[InternalCoreService] Không thể truy vấn bảng inventory_room_types: {}", ex.getMessage());
            return Map.of();
        }
    }

    private List<MemberTierRow> queryMemberTiersFromDb() {
        try {
            return jdbcTemplate.query("""
                    SELECT name, min_points, discount_percent, benefits
                    FROM promotion_member_tiers
                    ORDER BY min_points ASC
                    """,
                    (rs, rowNum) -> new MemberTierRow(
                            rs.getString("name"),
                            rs.getInt("min_points"),
                            rs.getBigDecimal("discount_percent"),
                            rs.getString("benefits")
                    ));
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<String> queryAmenitiesFromDb() {
        try {
            return jdbcTemplate.query(
                    "SELECT name FROM hotel_catalog_amenities ORDER BY scope, id",
                    (rs, rowNum) -> rs.getString(1));
        } catch (Exception ex) {
            return List.of();
        }
    }

    private SystemStats querySystemStatsFromDb() {
        long totalHotels = safeCount("SELECT COUNT(*) FROM hotel_hotels");
        long approvedHotels = safeCount("SELECT COUNT(*) FROM hotel_hotels WHERE approval_status = 'APPROVED'");
        long pendingHotels = safeCount("SELECT COUNT(*) FROM hotel_hotels WHERE approval_status = 'PENDING'");
        long totalRoomTypes = safeCount("SELECT COUNT(*) FROM inventory_room_types WHERE active = true");
        long totalPhysicalRooms = safeCount("SELECT COALESCE(SUM(total_rooms), 0) FROM inventory_room_types WHERE active = true");
        long totalAvailableToday = safeCount("SELECT COALESCE(SUM(available_rooms), 0) FROM inventory_room_inventories WHERE date = CURDATE()");
        long totalPartners = safeCount("SELECT COUNT(*) FROM partner_profiles");
        long pendingPartners = safeCount("SELECT COUNT(*) FROM partner_profiles WHERE approval_status = 'PENDING'");
        long totalUsers = safeCount("SELECT COUNT(*) FROM auth_users");

        return new SystemStats(
                totalHotels,
                approvedHotels,
                pendingHotels,
                totalRoomTypes,
                totalPhysicalRooms,
                totalAvailableToday,
                totalPartners,
                pendingPartners,
                totalUsers
        );
    }

    private long safeCount(String sql) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    private String buildDatabaseContextSnapshot(
            List<HotelRow> hotels,
            Map<Long, List<RoomRow>> roomsByHotel,
            List<MemberTierRow> tiers,
            List<String> amenities,
            SystemStats stats,
            String role
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("DỮ LIỆU THỰC TẾ TRONG HỆ THỐNG MEGO:\n");
        sb.append(String.format(
                "Thống kê: %d khách sạn (%d đang hoạt động, %d chờ duyệt), %d hạng phòng, tổng %d phòng, hôm nay còn trống %d phòng, %d đối tác, %d người dùng.\n\n",
                stats.totalHotels(), stats.approvedHotels(), stats.pendingHotels(),
                stats.totalRoomTypes(), stats.totalPhysicalRooms(), stats.totalAvailableToday(),
                stats.totalPartners(), stats.totalUsers()
        ));

        for (HotelRow h : hotels) {
            sb.append(String.format(
                    "- %s (%d sao, %s) tại %s. Nhận phòng %s, trả phòng %s. Hủy miễn phí trước %d giờ.\n",
                    h.name(), h.starRating(), h.destinationName(), h.address(),
                    h.checkInTime(), h.checkOutTime(),
                    h.freeCancelHours() != null ? h.freeCancelHours() : 24
            ));
            if (h.childPolicy() != null) {
                sb.append("  Chính sách trẻ em: ").append(h.childPolicy()).append("\n");
            }
            if (h.petPolicy() != null) {
                sb.append("  Chính sách thú cưng: ").append(h.petPolicy()).append("\n");
            }

            List<RoomRow> rooms = roomsByHotel.getOrDefault(h.id(), List.of());
            for (RoomRow r : rooms) {
                sb.append(String.format(
                        "  + Hạng phòng %s: %sm², %s, tối đa %d người lớn, giá %s VNĐ/đêm, còn trống %d phòng.\n",
                        r.name(), r.areaM2(), r.bedType(), r.maxAdults(),
                        formatVnd(r.basePrice()), r.availableRooms()
                ));
            }
            sb.append("\n");
        }

        if (!tiers.isEmpty()) {
            sb.append("Hạng thẻ hội viên MeGo Club:\n");
            for (MemberTierRow t : tiers) {
                sb.append(String.format("- Hạng %s (từ %d điểm): Giảm %s%%. %s\n",
                        t.name(), t.minPoints(), t.discountPercent(), t.benefits()));
            }
        }
        return sb.toString();
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0";
        return NumberFormat.getInstance(Locale.of("vi", "VN")).format(amount.longValue());
    }
}

