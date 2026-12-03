package com.mego.backend.shared.internalapi;

import com.mego.backend.shared.outbox.OutboxEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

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
            int heldRooms,
            String primaryImageUrl
    ) {
        /**
         * Tách mã định danh hạng phòng dùng cho Frontend từ trường mô tả hoặc trả về `room-{id}`.
         */
        public String frontendRoomId() {
            if (description != null && description.contains("|")) {
                return description.split("\\|", 2)[0].trim();
            }
            return "room-" + id;
        }

        /**
         * Lấy đường dẫn ảnh đại diện của hạng phòng (ưu tiên ảnh chính trong bảng ảnh phòng/khách sạn, sau đó đến ảnh mặc định).
         */
        public String imageUrl() {
            if (primaryImageUrl != null && !primaryImageUrl.isBlank()) {
                return primaryImageUrl.trim();
            }
            if (description != null && description.contains("|")) {
                String url = description.split("\\|", 2)[1].trim();
                if (url.startsWith("http") || url.startsWith("/")) return url;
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

    /**
     * Truy vấn toàn bộ danh sách khách sạn đang hoạt động kèm các hạng phòng và tiện nghi để phục vụ đồng bộ Vector.
     */
    @Transactional(readOnly = true)
    public List<InternalHotelDetailDto> getInternalHotels() {
        List<HotelRow> hotels = queryHotelsFromDb(List.of(), 500);
        Map<Long, List<RoomRow>> roomsByHotel = queryRoomsByHotelFromDb();
        List<String> amenities = queryAmenitiesFromDb();
        return hotels.stream()
                .map(h -> toInternalHotelDto(h, roomsByHotel.getOrDefault(h.id(), List.of()), amenities))
                .toList();
    }

    /**
     * Truy vấn chi tiết một khách sạn đang hoạt động theo `id` kèm danh sách phòng và tiện nghi.
     */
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

    /**
     * Xây dựng khối dữ liệu tồn kho phòng trống, giá thực tế hôm nay và chính sách hạng thẻ thành viên cho luồng RAG Customer.
     */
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

    private static final int MAX_CONTEXT_ITEMS = 20;
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * READ-ONLY: Lấy dữ liệu ngữ cảnh thực tế của ĐÚNG các khách sạn thuộc {@code partnerId}.
     * Kiểm tra {@code partnerId} có tồn tại trong {@code partner_profiles} (theo {@code id} hoặc {@code user_id}),
     * giới hạn tối đa 20 bản ghi mỗi nhóm và loại bỏ hoàn toàn các trường nhạy cảm.
     */
    @Transactional(readOnly = true)
    public InternalPartnerChatContextResponse buildPartnerChatContext(
            Long partnerId,
            InternalChatContextFilterRequest req
    ) {
        if (partnerId == null || partnerId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "partnerId không hợp lệ");
        }

        // 1. Xác thực partnerId có thật trong bảng partner_profiles (hỗ trợ cả profile.id hoặc profile.user_id)
        record PartnerProfileRow(Long id, String businessName, String approvalStatus) {}
        List<PartnerProfileRow> profiles = jdbcTemplate.query("""
                SELECT id, business_name, approval_status
                FROM partner_profiles
                WHERE id = ? OR user_id = ?
                ORDER BY CASE WHEN id = ? THEN 0 ELSE 1 END
                LIMIT 1
                """,
                (rs, rowNum) -> new PartnerProfileRow(
                        rs.getLong("id"),
                        rs.getString("business_name"),
                        rs.getString("approval_status")
                ),
                partnerId, partnerId, partnerId
        );

        if (profiles.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Không tìm thấy hồ sơ đối tác với partnerId=" + partnerId
            );
        }

        PartnerProfileRow partner = profiles.getFirst();
        Long resolvedPartnerId = partner.id();

        LocalDate toDate = parseDateOrDefault(req != null ? req.getTo() : null, LocalDate.now());
        LocalDate fromDate = parseDateOrDefault(req != null ? req.getFrom() : null, toDate.minusDays(30));
        if (fromDate.isAfter(toDate)) {
            LocalDate tmp = fromDate;
            fromDate = toDate;
            toDate = tmp;
        }
        int limit = clampLimit(req != null ? req.getLimit() : null);

        // 2. Lấy danh sách khách sạn thuộc ĐÚNG resolvedPartnerId
        List<InternalPartnerChatContextResponse.PartnerHotelSummary> partnerHotels = jdbcTemplate.query("""
                SELECT id, name, slug, star_rating, approval_status, active
                FROM hotel_hotels
                WHERE partner_profile_id = ?
                ORDER BY id ASC
                LIMIT ?
                """,
                (rs, rowNum) -> InternalPartnerChatContextResponse.PartnerHotelSummary.builder()
                        .hotelId(rs.getLong("id"))
                        .hotelName(rs.getString("name"))
                        .slug(rs.getString("slug"))
                        .starRating(rs.getInt("star_rating"))
                        .approvalStatus(rs.getString("approval_status"))
                        .active(rs.getBoolean("active"))
                        .build(),
                resolvedPartnerId, limit
        );

        List<Long> ownedHotelIds = partnerHotels.stream()
                .map(InternalPartnerChatContextResponse.PartnerHotelSummary::getHotelId)
                .toList();
        Map<String, Long> hotelKeyToId = new LinkedHashMap<>();
        for (var h : partnerHotels) {
            hotelKeyToId.put(String.valueOf(h.getHotelId()), h.getHotelId());
            if (h.getSlug() != null && !h.getSlug().isBlank()) {
                hotelKeyToId.put(h.getSlug(), h.getHotelId());
            }
        }
        List<String> ownedHotelKeys = new ArrayList<>(hotelKeyToId.keySet());

        List<InternalPartnerChatContextResponse.PendingBookingItem> pendingBookings = new ArrayList<>();
        List<InternalPartnerChatContextResponse.ConfirmedBookingItem> recentConfirmed = new ArrayList<>();
        List<InternalPartnerChatContextResponse.DailyRoomInventoryItem> roomInventories = new ArrayList<>();
        List<InternalPartnerChatContextResponse.CustomerReportItem> customerReports = new ArrayList<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;
        int confirmedCountInRange = 0;

        if (!ownedHotelKeys.isEmpty()) {
            String keyPlaceholders = String.join(",", Collections.nCopies(ownedHotelKeys.size(), "?"));

            // 3. Đơn đang chờ xác nhận thanh toán (sắp xếp theo thời điểm gửi ASC)
            List<Object> pendingArgs = new ArrayList<>(ownedHotelKeys);
            pendingArgs.add(limit);
            String pendingSql = String.format("""
                    SELECT booking_code, hotel_id, hotel_name, room_name,
                           COALESCE(guest_name, contact_name) AS guest_name,
                           check_in_date, check_out_date, number_of_rooms, total,
                           status, payment_status,
                           COALESCE(claimed_at, payment_proof_at, created_at) AS submitted_at,
                           partner_respond_by
                    FROM booking_bookings
                    WHERE hotel_id IN (%s)
                      AND status IN ('AWAITING_PARTNER_CONFIRM', 'PENDING_PAYMENT', 'PAYMENT_DISPUTED')
                    ORDER BY COALESCE(claimed_at, payment_proof_at, created_at) ASC
                    LIMIT ?
                    """, keyPlaceholders);
            pendingBookings = jdbcTemplate.query(pendingSql, (rs, rowNum) -> {
                String hKey = rs.getString("hotel_id");
                return InternalPartnerChatContextResponse.PendingBookingItem.builder()
                        .bookingCode(rs.getString("booking_code"))
                        .hotelId(hotelKeyToId.getOrDefault(hKey, parseLongOrNull(hKey)))
                        .hotelName(rs.getString("hotel_name"))
                        .roomName(rs.getString("room_name"))
                        .guestName(rs.getString("guest_name"))
                        .checkInDate(formatDateObj(rs.getObject("check_in_date")))
                        .checkOutDate(formatDateObj(rs.getObject("check_out_date")))
                        .rooms(rs.getInt("number_of_rooms"))
                        .totalAmount(rs.getBigDecimal("total"))
                        .status(rs.getString("status"))
                        .paymentStatus(rs.getString("payment_status"))
                        .submittedAt(formatTimestamp(rs.getTimestamp("submitted_at")))
                        .respondBy(formatTimestamp(rs.getTimestamp("partner_respond_by")))
                        .build();
            }, pendingArgs.toArray());

            // 4. Đơn đã xác nhận gần đây (DESC)
            List<Object> confirmedArgs = new ArrayList<>(ownedHotelKeys);
            confirmedArgs.add(limit);
            String confirmedSql = String.format("""
                    SELECT booking_code, hotel_id, hotel_name, room_name,
                           COALESCE(guest_name, contact_name) AS guest_name,
                           check_in_date, check_out_date, number_of_rooms, total,
                           status, COALESCE(confirmed_at, created_at) AS confirmed_time
                    FROM booking_bookings
                    WHERE hotel_id IN (%s)
                      AND status IN ('CONFIRMED', 'CHECKED_IN', 'COMPLETED')
                    ORDER BY COALESCE(confirmed_at, created_at) DESC
                    LIMIT ?
                    """, keyPlaceholders);
            recentConfirmed = jdbcTemplate.query(confirmedSql, (rs, rowNum) -> {
                String hKey = rs.getString("hotel_id");
                return InternalPartnerChatContextResponse.ConfirmedBookingItem.builder()
                        .bookingCode(rs.getString("booking_code"))
                        .hotelId(hotelKeyToId.getOrDefault(hKey, parseLongOrNull(hKey)))
                        .hotelName(rs.getString("hotel_name"))
                        .roomName(rs.getString("room_name"))
                        .guestName(rs.getString("guest_name"))
                        .checkInDate(formatDateObj(rs.getObject("check_in_date")))
                        .checkOutDate(formatDateObj(rs.getObject("check_out_date")))
                        .rooms(rs.getInt("number_of_rooms"))
                        .totalAmount(rs.getBigDecimal("total"))
                        .status(rs.getString("status"))
                        .confirmedAt(formatTimestamp(rs.getTimestamp("confirmed_time")))
                        .build();
            }, confirmedArgs.toArray());

            // 5. Tổng doanh thu của đúng các khách sạn thuộc Partner trong khoảng [fromDate, toDate]
            List<Object> revArgs = new ArrayList<>(ownedHotelKeys);
            revArgs.add(java.sql.Date.valueOf(fromDate));
            revArgs.add(java.sql.Date.valueOf(toDate));
            String revSql = String.format("""
                    SELECT COUNT(*) AS cnt, COALESCE(SUM(total), 0) AS rev
                    FROM booking_bookings
                    WHERE hotel_id IN (%s)
                      AND status IN ('CONFIRMED', 'CHECKED_IN', 'COMPLETED')
                      AND CAST(COALESCE(confirmed_at, created_at) AS DATE) BETWEEN ? AND ?
                    """, keyPlaceholders);
            record RevRow(int count, BigDecimal sum) {}
            List<RevRow> revRows = jdbcTemplate.query(revSql, (rs, rowNum) -> new RevRow(
                    rs.getInt("cnt"),
                    rs.getBigDecimal("rev") != null ? rs.getBigDecimal("rev") : BigDecimal.ZERO
            ), revArgs.toArray());
            if (!revRows.isEmpty()) {
                confirmedCountInRange = revRows.getFirst().count();
                totalRevenue = revRows.getFirst().sum();
            }
        }

        if (!ownedHotelIds.isEmpty()) {
            String idPlaceholders = String.join(",", Collections.nCopies(ownedHotelIds.size(), "?"));

            // 6. Phòng trống / đang giữ chỗ theo ngày của các khách sạn thuộc Partner
            List<Object> invArgs = new ArrayList<>();
            invArgs.add(java.sql.Date.valueOf(fromDate));
            invArgs.add(java.sql.Date.valueOf(toDate));
            invArgs.addAll(ownedHotelIds);
            invArgs.add(limit);
            String invSql = String.format("""
                    SELECT h.id AS hotel_id, h.name AS hotel_name,
                           rt.id AS room_type_id, rt.name AS room_name,
                           COALESCE(ri.date, CURRENT_DATE) AS inv_date,
                           COALESCE(ri.total_rooms, rt.total_rooms) AS total_rooms,
                           COALESCE(ri.available_rooms, rt.total_rooms) AS available_rooms,
                           COALESCE(ri.held_rooms, 0) AS held_rooms,
                           COALESCE(ri.price, rt.base_price) AS effective_price,
                           COALESCE(ri.closed, false) AS closed
                    FROM inventory_room_types rt
                    JOIN hotel_hotels h ON h.id = rt.hotel_id
                    LEFT JOIN inventory_room_inventories ri
                           ON ri.room_type_id = rt.id AND ri.date BETWEEN ? AND ?
                    WHERE rt.hotel_id IN (%s) AND rt.active = true
                    ORDER BY inv_date ASC, rt.id ASC
                    LIMIT ?
                    """, idPlaceholders);
            roomInventories = jdbcTemplate.query(invSql, (rs, rowNum) ->
                    InternalPartnerChatContextResponse.DailyRoomInventoryItem.builder()
                            .hotelId(rs.getLong("hotel_id"))
                            .hotelName(rs.getString("hotel_name"))
                            .roomTypeId(rs.getLong("room_type_id"))
                            .roomName(rs.getString("room_name"))
                            .date(formatDateObj(rs.getObject("inv_date")))
                            .totalRooms(rs.getInt("total_rooms"))
                            .availableRooms(rs.getInt("available_rooms"))
                            .heldRooms(rs.getInt("held_rooms"))
                            .effectivePrice(rs.getBigDecimal("effective_price"))
                            .closed(rs.getBoolean("closed"))
                            .build(),
                    invArgs.toArray()
            );

            // 7. Các báo cáo khiếu nại khách gửi liên quan khách sạn thuộc Partner (không trả evidence_url gốc)
            List<Object> repArgs = new ArrayList<>(ownedHotelIds);
            repArgs.add(limit);
            String repSql = String.format("""
                    SELECT pr.id, b.booking_code, pr.hotel_id,
                           COALESCE(h.name, b.hotel_name) AS hotel_name,
                           COALESCE(u.full_name, b.guest_name, b.contact_name) AS customer_name,
                           pr.status, pr.description, pr.created_at
                    FROM payment_reports pr
                    LEFT JOIN booking_bookings b ON b.id = pr.booking_id
                    LEFT JOIN hotel_hotels h ON h.id = pr.hotel_id
                    LEFT JOIN auth_users u ON u.id = pr.customer_id
                    WHERE pr.hotel_id IN (%s)
                    ORDER BY pr.created_at DESC
                    LIMIT ?
                    """, idPlaceholders);
            customerReports = jdbcTemplate.query(repSql, (rs, rowNum) ->
                    InternalPartnerChatContextResponse.CustomerReportItem.builder()
                            .reportId(rs.getLong("id"))
                            .bookingCode(rs.getString("booking_code"))
                            .hotelId(rs.getLong("hotel_id"))
                            .hotelName(rs.getString("hotel_name"))
                            .customerName(rs.getString("customer_name"))
                            .status(rs.getString("status"))
                            .description(rs.getString("description"))
                            .createdAt(formatTimestamp(rs.getTimestamp("created_at")))
                            .build(),
                    repArgs.toArray()
            );
        }

        String verifiedText = formatPartnerVerifiedContext(
                resolvedPartnerId,
                partner.businessName(),
                partner.approvalStatus(),
                fromDate,
                toDate,
                totalRevenue,
                confirmedCountInRange,
                partnerHotels,
                pendingBookings,
                recentConfirmed,
                roomInventories,
                customerReports
        );

        return InternalPartnerChatContextResponse.builder()
                .partnerId(resolvedPartnerId)
                .businessName(partner.businessName())
                .approvalStatus(partner.approvalStatus())
                .fromDate(fromDate.toString())
                .toDate(toDate.toString())
                .totalRevenue(totalRevenue)
                .confirmedBookingCountInRange(confirmedCountInRange)
                .hotels(partnerHotels)
                .pendingConfirmBookings(pendingBookings)
                .recentConfirmedBookings(recentConfirmed)
                .roomInventories(roomInventories)
                .customerReports(customerReports)
                .verifiedContext(verifiedText)
                .build();
    }

    /**
     * READ-ONLY: Lấy dữ liệu ngữ cảnh điều hành toàn sàn cho Admin:
     * - Danh sách Partner đang chờ duyệt kèm trạng thái giấy tờ pháp lý (không trả ảnh giấy tờ gốc hay STK đầy đủ).
     * - Các báo cáo khiếu nại (khách đã chuyển tiền nhưng Partner không xác nhận trong 10 phút).
     * - Thống kê tổng quan (số khách sạn, số đơn, doanh thu theo khoảng thời gian).
     */
    @Transactional(readOnly = true)
    public InternalAdminChatContextResponse buildAdminChatContext(InternalChatContextFilterRequest req) {
        LocalDate toDate = parseDateOrDefault(req != null ? req.getTo() : null, LocalDate.now());
        LocalDate fromDate = parseDateOrDefault(req != null ? req.getFrom() : null, toDate.minusDays(30));
        if (fromDate.isAfter(toDate)) {
            LocalDate tmp = fromDate;
            fromDate = toDate;
            toDate = tmp;
        }
        int limit = clampLimit(req != null ? req.getLimit() : null);

        // 1. Thống kê tổng quan
        SystemStats sysStats = querySystemStatsFromDb();
        long totalBookingsInRange = 0L;
        long confirmedBookingsInRange = 0L;
        BigDecimal totalRevenueInRange = BigDecimal.ZERO;
        long disputedBookingsCount = safeCount(
                "SELECT COUNT(*) FROM booking_bookings WHERE status = 'PAYMENT_DISPUTED'"
        );

        try {
            record RangeBookingStats(long totalCnt, long confirmedCnt, BigDecimal rev) {}
            List<RangeBookingStats> rangeRows = jdbcTemplate.query("""
                    SELECT COUNT(*) AS total_cnt,
                           COALESCE(SUM(CASE WHEN status IN ('CONFIRMED', 'CHECKED_IN', 'COMPLETED') THEN 1 ELSE 0 END), 0) AS confirmed_cnt,
                           COALESCE(SUM(CASE WHEN status IN ('CONFIRMED', 'CHECKED_IN', 'COMPLETED') THEN total ELSE 0 END), 0) AS rev
                    FROM booking_bookings
                    WHERE CAST(COALESCE(confirmed_at, created_at) AS DATE) BETWEEN ? AND ?
                    """,
                    (rs, rowNum) -> new RangeBookingStats(
                            rs.getLong("total_cnt"),
                            rs.getLong("confirmed_cnt"),
                            rs.getBigDecimal("rev") != null ? rs.getBigDecimal("rev") : BigDecimal.ZERO
                    ),
                    java.sql.Date.valueOf(fromDate), java.sql.Date.valueOf(toDate)
            );
            if (!rangeRows.isEmpty()) {
                totalBookingsInRange = rangeRows.getFirst().totalCnt();
                confirmedBookingsInRange = rangeRows.getFirst().confirmedCnt();
                totalRevenueInRange = rangeRows.getFirst().rev();
            }
        } catch (Exception ex) {
            log.warn("[InternalCoreService] Không thể thống kê booking_bookings theo khoảng ngày: {}", ex.getMessage());
        }

        InternalAdminChatContextResponse.OverviewStats overview = InternalAdminChatContextResponse.OverviewStats.builder()
                .totalHotels(sysStats.totalHotels())
                .approvedHotels(sysStats.approvedHotels())
                .pendingHotels(sysStats.pendingHotels())
                .totalPartners(sysStats.totalPartners())
                .pendingPartnersCount(sysStats.pendingPartners())
                .totalBookingsInRange(totalBookingsInRange)
                .confirmedBookingsInRange(confirmedBookingsInRange)
                .disputedBookingsCount(disputedBookingsCount)
                .totalRevenueInRange(totalRevenueInRange)
                .build();

        // 2. Danh sách Partner đang chờ duyệt (kèm trạng thái giấy tờ, không trả URL ảnh giấy tờ gốc)
        List<InternalAdminChatContextResponse.PendingPartnerItem> pendingPartners = new ArrayList<>();
        try {
            pendingPartners = jdbcTemplate.query("""
                    SELECT id, code, property_name, representative_name, hotel_category,
                           total_rooms, status, submitted_at, sla_due_at, reject_reason, documents_json
                    FROM partner_applications
                    WHERE status IN ('PENDING', 'SUSPENDED')
                    ORDER BY COALESCE(submitted_at, created_at) ASC
                    LIMIT ?
                    """,
                    (rs, rowNum) -> {
                        String rawStatus = rs.getString("status");
                        String rejectReason = rs.getString("reject_reason");
                        String effectiveStatus = (rejectReason != null && !rejectReason.isBlank())
                                ? "NEEDS_REVISION"
                                : (rawStatus != null ? rawStatus : "PENDING");
                        Timestamp slaTs = rs.getTimestamp("sla_due_at");
                        boolean overdue = slaTs != null && slaTs.toLocalDateTime().isBefore(LocalDateTime.now());
                        List<String> docStatuses = buildSanitizedDocumentStatuses(
                                rs.getString("documents_json"),
                                effectiveStatus
                        );
                        return InternalAdminChatContextResponse.PendingPartnerItem.builder()
                                .applicationId(rs.getLong("id"))
                                .applicationCode(rs.getString("code"))
                                .propertyName(rs.getString("property_name"))
                                .representativeName(rs.getString("representative_name"))
                                .hotelCategory(rs.getString("hotel_category"))
                                .totalRooms(rs.getInt("total_rooms"))
                                .status(effectiveStatus)
                                .submittedAt(formatTimestamp(rs.getTimestamp("submitted_at")))
                                .slaDueAt(formatTimestamp(slaTs))
                                .overdue(overdue)
                                .documentSummary(docStatuses.size() + "/4 giấy tờ pháp lý")
                                .documentStatuses(docStatuses)
                                .reviewNote(rejectReason)
                                .build();
                    },
                    limit
            );
        } catch (Exception ex) {
            log.warn("[InternalCoreService] Không thể truy vấn partner_applications: {}", ex.getMessage());
        }

        // 3. Các báo cáo khiếu nại (khách đã chuyển tiền nhưng Partner không xác nhận trong 10 phút)
        List<InternalAdminChatContextResponse.DisputedPaymentReportItem> disputeReports = new ArrayList<>();
        try {
            disputeReports = jdbcTemplate.query("""
                    SELECT pr.id AS report_id, pr.booking_id, b.booking_code, pr.hotel_id,
                           COALESCE(h.name, b.hotel_name) AS hotel_name,
                           COALESCE(u.full_name, b.guest_name, b.contact_name) AS customer_name,
                           COALESCE(b.total, 0) AS amount,
                           b.status AS booking_status, pr.status AS report_status,
                           pr.description, b.claimed_at, b.partner_respond_by,
                           pr.created_at, pr.resolved_at
                    FROM payment_reports pr
                    LEFT JOIN booking_bookings b ON b.id = pr.booking_id
                    LEFT JOIN hotel_hotels h ON h.id = pr.hotel_id
                    LEFT JOIN auth_users u ON u.id = pr.customer_id
                    ORDER BY CASE WHEN pr.status = 'OPEN' THEN 0 WHEN pr.status = 'IN_PROGRESS' THEN 1 ELSE 2 END,
                             pr.created_at DESC
                    LIMIT ?
                    """,
                    (rs, rowNum) -> {
                        Timestamp claimedTs = rs.getTimestamp("claimed_at");
                        Timestamp respondByTs = rs.getTimestamp("partner_respond_by");
                        Timestamp resolvedTs = rs.getTimestamp("resolved_at");
                        LocalDateTime refEnd = resolvedTs != null ? resolvedTs.toLocalDateTime() : LocalDateTime.now();
                        long overdueMins = 0L;
                        if (respondByTs != null && refEnd.isAfter(respondByTs.toLocalDateTime())) {
                            overdueMins = Duration.between(respondByTs.toLocalDateTime(), refEnd).toMinutes();
                        } else if (claimedTs != null && refEnd.isAfter(claimedTs.toLocalDateTime().plusMinutes(10))) {
                            overdueMins = Duration.between(claimedTs.toLocalDateTime().plusMinutes(10), refEnd).toMinutes();
                        }
                        return InternalAdminChatContextResponse.DisputedPaymentReportItem.builder()
                                .reportId(rs.getLong("report_id"))
                                .bookingId(rs.getLong("booking_id"))
                                .bookingCode(rs.getString("booking_code"))
                                .hotelId(rs.getLong("hotel_id"))
                                .hotelName(rs.getString("hotel_name"))
                                .customerName(rs.getString("customer_name"))
                                .amount(rs.getBigDecimal("amount"))
                                .bookingStatus(rs.getString("booking_status"))
                                .reportStatus(rs.getString("report_status"))
                                .description(rs.getString("description"))
                                .claimedAt(formatTimestamp(claimedTs))
                                .partnerRespondBy(formatTimestamp(respondByTs))
                                .overdueMinutes(Math.max(0L, overdueMins))
                                .createdAt(formatTimestamp(rs.getTimestamp("created_at")))
                                .build();
                    },
                    limit
            );
        } catch (Exception ex) {
            log.warn("[InternalCoreService] Không thể truy vấn payment_reports: {}", ex.getMessage());
        }

        String verifiedText = formatAdminVerifiedContext(fromDate, toDate, overview, pendingPartners, disputeReports);

        return InternalAdminChatContextResponse.builder()
                .fromDate(fromDate.toString())
                .toDate(toDate.toString())
                .overview(overview)
                .pendingPartners(pendingPartners)
                .paymentDisputeReports(disputeReports)
                .verifiedContext(verifiedText)
                .build();
    }

    /**
     * Trích xuất danh sách trạng thái các loại giấy tờ pháp lý đã khử thông tin nhạy cảm (không trả đường dẫn ảnh gốc).
     */
    private List<String> buildSanitizedDocumentStatuses(String documentsJson, String effectiveStatus) {
        String defaultDocState = "NEEDS_REVISION".equalsIgnoreCase(effectiveStatus) ? "NEEDS_REVISION" : "UNCHECKED";
        List<String> standardCategories = List.of(
                "BUSINESS_LICENSE (Giấy phép ĐKKD): " + ("NEEDS_REVISION".equals(defaultDocState) ? "VALID" : defaultDocState),
                "ID_FRONT (CCCD mặt trước): " + ("NEEDS_REVISION".equals(defaultDocState) ? "VALID" : defaultDocState),
                "ID_BACK (CCCD mặt sau): " + ("NEEDS_REVISION".equals(defaultDocState) ? "VALID" : defaultDocState),
                "FIRE_SAFETY (Chứng nhận PCCC): " + defaultDocState
        );
        if (documentsJson == null || documentsJson.isBlank()) {
            return standardCategories;
        }
        List<String> extracted = new ArrayList<>();
        for (String cat : List.of("BUSINESS_LICENSE", "ID_FRONT", "ID_BACK", "FIRE_SAFETY", "TAX_CERTIFICATE", "SECURITY_CERTIFICATE")) {
            if (documentsJson.contains(cat)) {
                extracted.add(cat + ": " + defaultDocState);
            }
        }
        return extracted.isEmpty() ? standardCategories : extracted;
    }

    /**
     * Định dạng toàn bộ số liệu vận hành của đối tác thành khối văn bản `VERIFIED_CONTEXT` có cấu trúc cho AI đọc.
     */
    private String formatPartnerVerifiedContext(
            Long partnerId,
            String businessName,
            String approvalStatus,
            LocalDate fromDate,
            LocalDate toDate,
            BigDecimal totalRevenue,
            int confirmedCountInRange,
            List<InternalPartnerChatContextResponse.PartnerHotelSummary> hotels,
            List<InternalPartnerChatContextResponse.PendingBookingItem> pendingBookings,
            List<InternalPartnerChatContextResponse.ConfirmedBookingItem> recentConfirmed,
            List<InternalPartnerChatContextResponse.DailyRoomInventoryItem> inventories,
            List<InternalPartnerChatContextResponse.CustomerReportItem> reports
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== [VERIFIED_CONTEXT - DỮ LIỆU VẬN HÀNH ĐỐI TÁC MEGO] ===\n");
        sb.append(String.format("Đối tác #%d: %s (Trạng thái hồ sơ: %s)\n",
                partnerId,
                businessName != null ? businessName : "Đối tác MeGo",
                approvalStatus != null ? approvalStatus : "APPROVED"));
        sb.append(String.format("Doanh thu từ %s đến %s: %s VNĐ (%d đơn đã xác nhận/hoàn tất).\n\n",
                fromDate, toDate, formatVnd(totalRevenue), confirmedCountInRange));

        sb.append("1. Cơ sở lưu trú thuộc quyền quản lý (").append(hotels.size()).append("):\n");
        for (var h : hotels) {
            sb.append(String.format("   - [Hotel #%d] %s (%d sao, trạng thái: %s, đang mở: %s)\n",
                    h.getHotelId(), h.getHotelName(), h.getStarRating(), h.getApprovalStatus(), h.isActive()));
        }

        sb.append("\n2. Đơn đang chờ xác nhận thanh toán (").append(pendingBookings.size()).append("):\n");
        for (var b : pendingBookings) {
            sb.append(String.format("   - Mã đơn %s | Khách: %s | %s (%s) | Nhận: %s -> Trả: %s | Tổng: %s VNĐ | Gửi lúc: %s | Hạn xác nhận: %s | Trạng thái: %s\n",
                    b.getBookingCode(), b.getGuestName(), b.getHotelName(), b.getRoomName(),
                    b.getCheckInDate(), b.getCheckOutDate(), formatVnd(b.getTotalAmount()),
                    b.getSubmittedAt(), b.getRespondBy(), b.getStatus()));
        }

        sb.append("\n3. Đơn đã xác nhận gần đây (").append(recentConfirmed.size()).append("):\n");
        for (var b : recentConfirmed) {
            sb.append(String.format("   - Mã đơn %s | Khách: %s | %s (%s) | %s -> %s | Tổng: %s VNĐ | Xác nhận lúc: %s\n",
                    b.getBookingCode(), b.getGuestName(), b.getHotelName(), b.getRoomName(),
                    b.getCheckInDate(), b.getCheckOutDate(), formatVnd(b.getTotalAmount()), b.getConfirmedAt()));
        }

        sb.append("\n4. Tồn kho phòng trống / đang giữ chỗ theo ngày (").append(inventories.size()).append("):\n");
        for (var inv : inventories) {
            sb.append(String.format("   - Ngày %s | %s - %s: Trống %d/%d phòng, Đang giữ chỗ: %d, Giá: %s VNĐ/đêm%s\n",
                    inv.getDate(), inv.getHotelName(), inv.getRoomName(),
                    inv.getAvailableRooms(), inv.getTotalRooms(), inv.getHeldRooms(),
                    formatVnd(inv.getEffectivePrice()), inv.isClosed() ? " (ĐÃ ĐÓNG BÁN)" : ""));
        }

        sb.append("\n5. Báo cáo / khiếu nại từ khách hàng liên quan (").append(reports.size()).append("):\n");
        for (var r : reports) {
            sb.append(String.format("   - Báo cáo #%d | Đơn %s | Khách: %s | Trạng thái: %s | Nội dung: %s (%s)\n",
                    r.getReportId(), r.getBookingCode(), r.getCustomerName(),
                    r.getStatus(), r.getDescription(), r.getCreatedAt()));
        }
        return sb.toString();
    }

    /**
     * Định dạng số liệu điều hành toàn sàn (hồ sơ chờ duyệt, khiếu nại quá hạn, doanh thu) thành khối `VERIFIED_CONTEXT` cho Admin.
     */
    private String formatAdminVerifiedContext(
            LocalDate fromDate,
            LocalDate toDate,
            InternalAdminChatContextResponse.OverviewStats overview,
            List<InternalAdminChatContextResponse.PendingPartnerItem> pendingPartners,
            List<InternalAdminChatContextResponse.DisputedPaymentReportItem> disputeReports
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== [VERIFIED_CONTEXT - DỮ LIỆU ĐIỀU HÀNH TOÀN SÀN ADMIN MEGO] ===\n");
        sb.append(String.format("Khoảng thời gian thống kê: %s đến %s\n", fromDate, toDate));
        sb.append(String.format(
                "Tổng quan: %d khách sạn (%d đã duyệt, %d chờ duyệt) | %d đối tác (%d chờ duyệt) | %d đơn trong kỳ (%d đơn đã xác nhận, %d đơn đang khiếu nại thanh toán) | Tổng doanh thu trong kỳ: %s VNĐ.\n\n",
                overview.getTotalHotels(), overview.getApprovedHotels(), overview.getPendingHotels(),
                overview.getTotalPartners(), overview.getPendingPartnersCount(),
                overview.getTotalBookingsInRange(), overview.getConfirmedBookingsInRange(),
                overview.getDisputedBookingsCount(), formatVnd(overview.getTotalRevenueInRange())
        ));

        sb.append("1. Danh sách Partner đang chờ duyệt hồ sơ (").append(pendingPartners.size()).append("):\n");
        for (var p : pendingPartners) {
            sb.append(String.format("   - Hồ sơ %s (%s) | Đại diện: %s | Loại: %s (%d phòng) | Trạng thái: %s%s | Giấy tờ (%s): %s%s\n",
                    p.getApplicationCode(), p.getPropertyName(), p.getRepresentativeName(),
                    p.getHotelCategory(), p.getTotalRooms(), p.getStatus(),
                    p.isOverdue() ? " [QUÁ HẠN SLA]" : "",
                    p.getDocumentSummary(),
                    String.join(", ", p.getDocumentStatuses()),
                    (p.getReviewNote() != null && !p.getReviewNote().isBlank()) ? " | Ghi chú: " + p.getReviewNote() : ""));
        }

        sb.append("\n2. Báo cáo khiếu nại thanh toán (khách đã chuyển tiền nhưng Partner không xác nhận trong 10 phút) (")
                .append(disputeReports.size()).append("):\n");
        for (var r : disputeReports) {
            sb.append(String.format("   - Khiếu nại #%d | Đơn %s | Khách sạn: %s | Khách: %s | Số tiền: %s VNĐ | Trạng thái báo cáo: %s (Đơn: %s) | Quá hạn xác nhận: %d phút | Nội dung: %s\n",
                    r.getReportId(), r.getBookingCode(), r.getHotelName(), r.getCustomerName(),
                    formatVnd(r.getAmount()), r.getReportStatus(), r.getBookingStatus(),
                    r.getOverdueMinutes(), r.getDescription()));
        }
        return sb.toString();
    }

    /**
     * Phân tích chuỗi ngày `yyyy-MM-dd` sang kiểu `LocalDate`, nếu rỗng hoặc sai định dạng thì trả về ngày mặc định.
     */
    private LocalDate parseDateOrDefault(String raw, LocalDate defaultDate) {
        if (raw == null || raw.isBlank()) {
            return defaultDate;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception ex) {
            return defaultDate;
        }
    }

    /**
     * Giới hạn số lượng bản ghi truy vấn tối đa trong ngưỡng an toàn `MAX_CONTEXT_ITEMS` (20 bản ghi).
     */
    private int clampLimit(Integer requestedLimit) {
        if (requestedLimit == null || requestedLimit <= 0) {
            return MAX_CONTEXT_ITEMS;
        }
        return Math.min(MAX_CONTEXT_ITEMS, requestedLimit);
    }

    /**
     * Định dạng đối tượng `Timestamp` SQL sang chuỗi thời gian `yyyy-MM-dd HH:mm`.
     */
    private String formatTimestamp(Timestamp ts) {
        if (ts == null) return null;
        return ts.toLocalDateTime().format(DT_FMT);
    }

    /**
     * Chuyển đổi đối tượng ngày lấy từ ResultSet sang chuỗi ký tự an toàn với giá trị null.
     */
    private String formatDateObj(Object dateObj) {
        if (dateObj == null) return null;
        return dateObj.toString();
    }

    /**
     * Chuyển chuỗi số sang kiểu `Long`, trả về `null` nếu chuỗi rỗng hoặc không phải là số hợp lệ.
     */
    private Long parseLongOrNull(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return Long.parseLong(val.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * Kiểm tra điều kiện, khóa dòng tồn kho (`FOR UPDATE`), trừ phòng trống, lưu đơn đặt phòng từ AI Chatbox và phát sự kiện Outbox.
     */
    @Transactional
    public ChatBookingResponseDto createBookingFromChat(ChatBookingRequestDto request, Long headerUserId) {
        LocalDate checkInDate;
        LocalDate checkOutDate;
        try {
            checkInDate = LocalDate.parse(request.getCheckIn());
            checkOutDate = LocalDate.parse(request.getCheckOut());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Ngày nhận và trả phòng không hợp lệ (định dạng yyyy-MM-dd).");
        }

        if (checkInDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Ngày nhận phòng không được ở trong quá khứ.");
        }

        long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        if (nights < 1) {
            throw new IllegalArgumentException("Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 đêm.");
        }
        if (nights > 30) {
            throw new IllegalArgumentException("Mỗi đơn đặt phòng tối đa 30 đêm.");
        }
        int roomsQty = request.getRooms();
        if (roomsQty < 1 || roomsQty > 10) {
            throw new IllegalArgumentException("Số lượng phòng phải từ 1 đến 10 phòng.");
        }

        Long resolvedUserId = headerUserId;
        if (resolvedUserId == null) {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getDetails() instanceof Long uid) {
                resolvedUserId = uid;
            }
        }
        if (resolvedUserId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để đặt phòng.");
        }

        List<HotelRow> hotels = queryHotelsFromDb(List.of());
        Map<Long, List<RoomRow>> roomsByHotel = queryRoomsByHotelFromDb();

        HotelRow matchedHotel = hotels.stream()
                .filter(h -> h.slug().equalsIgnoreCase(request.getHotelId()) || String.valueOf(h.id()).equals(request.getHotelId()))
                .findFirst()
                .orElse(hotels.isEmpty() ? null : hotels.getFirst());

        if (matchedHotel == null) {
            throw new IllegalArgumentException("Không tìm thấy khách sạn đang hoạt động trong hệ thống.");
        }

        List<RoomRow> hotelRooms = roomsByHotel.getOrDefault(matchedHotel.id(), List.of());
        RoomRow matchedRoom = hotelRooms.stream()
                .filter(r -> (request.getRoomDbId() != null && r.id().equals(request.getRoomDbId()))
                        || String.valueOf(r.id()).equalsIgnoreCase(request.getRoomId())
                        || ("room-" + r.id()).equalsIgnoreCase(request.getRoomId())
                        || r.frontendRoomId().equalsIgnoreCase(request.getRoomId()))
                .findFirst()
                .orElse(hotelRooms.isEmpty() ? null : hotelRooms.getFirst());

        if (matchedRoom == null) {
            throw new IllegalArgumentException("Không tìm thấy hạng phòng khả dụng tại khách sạn đã chọn.");
        }

        if (request.getAdults() > matchedRoom.maxAdults() * roomsQty) {
            throw new IllegalArgumentException("Hạng phòng " + matchedRoom.name() + " tối đa "
                    + matchedRoom.maxAdults() + " người lớn/phòng.");
        }
        if (request.getChildren() > matchedRoom.maxChildren() * roomsQty) {
            throw new IllegalArgumentException("Số trẻ em vượt quá sức chứa của " + roomsQty + " phòng.");
        }

        // 1. Kiểm tra chống đặt trùng đơn ĐÃ XÁC NHẬN (CONFIRMED / CHECKED_IN / AWAITING_PARTNER_CONFIRM / PAYMENT_DISPUTED).
        //    Nếu khách có đơn nháp PENDING_PAYMENT (chưa chuyển khoản) trùng khách sạn + hạng phòng + ngày thì tự động hủy đơn nháp cũ và giải phóng tồn kho HELD để khách đặt lại thuận tiện.
        List<Long> staleDraftIds = jdbcTemplate.query("""
                SELECT id, number_of_rooms
                FROM booking_bookings
                WHERE user_id = ?
                  AND hotel_id IN (?, ?)
                  AND room_type_id IN (?, ?)
                  AND status = 'PENDING_PAYMENT'
                  AND check_in_date < ?
                  AND check_out_date > ?
                """,
                (rs, rowNum) -> {
                    long draftId = rs.getLong("id");
                    int draftRooms = rs.getInt("number_of_rooms");
                    jdbcTemplate.update("""
                            UPDATE inventory_room_inventories
                            SET available_rooms = LEAST(total_rooms, available_rooms + ?),
                                held_rooms = GREATEST(0, held_rooms - ?),
                                updated_at = NOW()
                            WHERE room_type_id = ? AND date >= ? AND date < ?
                            """,
                            draftRooms, draftRooms, matchedRoom.id(),
                            java.sql.Date.valueOf(checkInDate), java.sql.Date.valueOf(checkOutDate)
                    );
                    return draftId;
                },
                resolvedUserId,
                String.valueOf(matchedHotel.id()), matchedHotel.slug(),
                String.valueOf(matchedRoom.id()), "room-" + matchedRoom.id(),
                java.sql.Date.valueOf(checkOutDate),
                java.sql.Date.valueOf(checkInDate)
        );
        if (!staleDraftIds.isEmpty()) {
            String draftPlaceholders = String.join(",", Collections.nCopies(staleDraftIds.size(), "?"));
            jdbcTemplate.update(
                    "UPDATE booking_bookings SET status = 'CANCELLED', inventory_state = 'RELEASED', cancellation_reason = 'Thay thế bởi đơn đặt phòng mới trên MeGo AI Chat', updated_at = NOW() WHERE id IN (" + draftPlaceholders + ")",
                    staleDraftIds.toArray()
            );
        }

        Long overlappingConfirmedCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM booking_bookings
                WHERE user_id = ?
                  AND hotel_id IN (?, ?)
                  AND room_type_id IN (?, ?)
                  AND status IN ('AWAITING_PARTNER_CONFIRM', 'CONFIRMED', 'CHECKED_IN', 'PAYMENT_DISPUTED')
                  AND check_in_date < ?
                  AND check_out_date > ?
                """,
                Long.class,
                resolvedUserId,
                String.valueOf(matchedHotel.id()), matchedHotel.slug(),
                String.valueOf(matchedRoom.id()), "room-" + matchedRoom.id(),
                java.sql.Date.valueOf(checkOutDate),
                java.sql.Date.valueOf(checkInDate)
        );
        if (overlappingConfirmedCount != null && overlappingConfirmedCount > 0) {
            throw new IllegalArgumentException("Bạn đã có đơn đặt phòng " + matchedRoom.name() + " tại "
                    + matchedHotel.name() + " trong khoảng ngày " + checkInDate + " đến " + checkOutDate
                    + " đã được xác nhận. Vui lòng kiểm tra Đơn đặt phòng của tôi hoặc chọn ngày khác.");
        }

        // 2. Xác định hình thức thanh toán:
        //    - Chuyển khoản ngân hàng / Quét mã QR (BANK_TRANSFER) -> giữ phòng 10 phút (PENDING_PAYMENT + UNPAID + HELD)
        //      để hiển thị mã VietQR và vòng xoay giả lập tự động kiểm tra giao dịch chuyển khoản (AutoConfirmTransferJob tự xác nhận sau 15s hoặc khách xác nhận ngay).
        //    - Ví MoMo -> thanh toán qua nền tảng MeGo xác nhận ngay (CONFIRMED + PAID + SOLD)
        String rawMethod = request.getPaymentMethod() != null ? request.getPaymentMethod().trim() : "Ví điện tử MoMo";
        String lowerMethod = rawMethod.toLowerCase(Locale.ROOT);
        boolean isBankTransfer = lowerMethod.contains("chuyển khoản")
                || lowerMethod.contains("chuyen khoan")
                || lowerMethod.contains("bank_transfer")
                || lowerMethod.contains("transfer")
                || lowerMethod.contains("qr");

        // 3. Khóa và kiểm tra tồn kho trên TẤT CẢ các đêm trong khoảng [checkInDate, checkOutDate)
        BigDecimal stayPricePerRoom = BigDecimal.ZERO;
        int minRemainingAfterBook = Integer.MAX_VALUE;

        for (LocalDate d = checkInDate; d.isBefore(checkOutDate); d = d.plusDays(1)) {
            java.sql.Date sqlDate = java.sql.Date.valueOf(d);
            // Tự động khởi tạo dòng inventory cho ngày tương lai nếu chưa có (giống InventoryReservationService.lockNights)
            Long rowExists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM inventory_room_inventories WHERE room_type_id = ? AND date = ?",
                    Long.class, matchedRoom.id(), sqlDate
            );
            if (rowExists == null || rowExists == 0) {
                jdbcTemplate.update("""
                        INSERT INTO inventory_room_inventories
                            (room_type_id, date, total_rooms, available_rooms, held_rooms, price, closed, version, created_at, updated_at)
                        VALUES (?, ?, ?, ?, 0, NULL, false, 0, NOW(), NOW())
                        """,
                        matchedRoom.id(), sqlDate, matchedRoom.totalRooms(), matchedRoom.totalRooms()
                );
            }

            record NightInvRow(int available, boolean closed, BigDecimal nightPrice) {}
            List<NightInvRow> nightRows = jdbcTemplate.query("""
                    SELECT available_rooms, closed, COALESCE(price, ?) AS eff_price
                    FROM inventory_room_inventories
                    WHERE room_type_id = ? AND date = ?
                    FOR UPDATE
                    """,
                    (rs, rowNum) -> new NightInvRow(
                            rs.getInt("available_rooms"),
                            rs.getBoolean("closed"),
                            rs.getBigDecimal("eff_price")
                    ),
                    matchedRoom.basePrice(), matchedRoom.id(), sqlDate
            );

            if (nightRows.isEmpty()) {
                throw new IllegalArgumentException("Không thể kiểm tra tồn kho ngày " + d);
            }
            NightInvRow night = nightRows.getFirst();
            if (night.closed()) {
                throw new IllegalArgumentException("Hạng phòng đã ngừng bán đêm " + d + ". Vui lòng chọn ngày khác.");
            }
            if (night.available() < roomsQty) {
                throw new IllegalArgumentException("Đêm " + d + " chỉ còn " + night.available()
                        + " phòng trống. Vui lòng đổi ngày hoặc số lượng phòng.");
            }

            int updated;
            if (isBankTransfer) {
                updated = jdbcTemplate.update("""
                        UPDATE inventory_room_inventories
                        SET available_rooms = available_rooms - ?,
                            held_rooms = held_rooms + ?,
                            version = version + 1,
                            updated_at = NOW()
                        WHERE room_type_id = ? AND date = ? AND available_rooms >= ? AND closed = false
                        """,
                        roomsQty, roomsQty, matchedRoom.id(), sqlDate, roomsQty
                );
            } else {
                updated = jdbcTemplate.update("""
                        UPDATE inventory_room_inventories
                        SET available_rooms = available_rooms - ?,
                            version = version + 1,
                            updated_at = NOW()
                        WHERE room_type_id = ? AND date = ? AND available_rooms >= ? AND closed = false
                        """,
                        roomsQty, matchedRoom.id(), sqlDate, roomsQty
                );
            }
            if (updated == 0) {
                throw new IllegalArgumentException("Hạng phòng vừa hết chỗ trống cho đêm " + d + ". Vui lòng chọn hạng phòng khác.");
            }
            stayPricePerRoom = stayPricePerRoom.add(night.nightPrice());
            minRemainingAfterBook = Math.min(minRemainingAfterBook, Math.max(0, night.available() - roomsQty));
        }

        if (minRemainingAfterBook == Integer.MAX_VALUE) {
            minRemainingAfterBook = Math.max(0, matchedRoom.availableRooms() - roomsQty);
        }

        // 4. Tính tiền phòng + thuế 10% theo đúng giá từng đêm
        BigDecimal subtotal = stayPricePerRoom.multiply(BigDecimal.valueOf(roomsQty)).setScale(0, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(new BigDecimal("0.10")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subtotal.add(tax);
        BigDecimal avgPricePerNight = stayPricePerRoom.divide(BigDecimal.valueOf(nights), 0, RoundingMode.HALF_UP);

        String bookingCode = "MEGO-" + LocalDate.now().getYear() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);

        String bookingStatus = isBankTransfer ? "PENDING_PAYMENT" : "CONFIRMED";
        String paymentStatus = isBankTransfer ? "UNPAID" : "PAID";
        String normalizedPaymentMethod = isBankTransfer ? "BANK_TRANSFER" : rawMethod;
        String inventoryState = isBankTransfer ? "HELD" : "SOLD";
        BigDecimal paidAmount = isBankTransfer ? null : totalAmount;
        LocalDateTime now = LocalDateTime.now();
        Timestamp holdExpiresTs = isBankTransfer ? Timestamp.valueOf(now.plusMinutes(10)) : null;
        Timestamp confirmedTs = isBankTransfer ? null : Timestamp.valueOf(now);
        String policyText = Boolean.TRUE.equals(matchedHotel.refundable())
                ? "Miễn phí hủy trước " + (matchedHotel.freeCancelHours() != null ? matchedHotel.freeCancelHours() : 24) + " giờ; hoàn theo chính sách khách sạn."
                : "Miễn phí hủy trước 3 ngày nhận phòng; sau đó áp dụng phí hủy theo quy định.";

        // 5. Lưu bản ghi đơn đặt phòng thật vào bảng booking_bookings
        final Long finalUserId = resolvedUserId;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO booking_bookings (
                        booking_code, user_id, hotel_id, hotel_name, hotel_address, hotel_image_url,
                        room_type_id, room_name, status, payment_status, payment_method,
                        check_in_date, check_out_date, number_of_nights, number_of_rooms, number_of_guests,
                        adults, children, price_per_night, subtotal, taxes, discount, total, paid_amount,
                        hold_until, hold_expires_at, confirmed_at, inventory_state,
                        reviewed, pay_at_hotel, partner_overdue_notified,
                        contact_name, contact_email, contact_phone, guest_name, special_request,
                        cancellation_policy, channel,
                        bank_code, bank_name, account_no, account_name,
                        version, created_at, updated_at
                    ) VALUES (
                        ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, 0, ?, ?,
                        ?, ?, ?, ?,
                        false, false, false,
                        ?, ?, ?, ?, ?,
                        ?, 'MEGO_AI_CHAT',
                        'VCB', 'Vietcombank (MeGo)', '1903000000001', 'CONG TY MEGO',
                        0, NOW(), NOW()
                    )
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, bookingCode);
            ps.setLong(2, finalUserId);
            ps.setString(3, String.valueOf(matchedHotel.id()));
            ps.setString(4, matchedHotel.name());
            ps.setString(5, matchedHotel.address());
            ps.setString(6, matchedRoom.imageUrl());
            ps.setString(7, String.valueOf(matchedRoom.id()));
            ps.setString(8, matchedRoom.name());
            ps.setString(9, bookingStatus);
            ps.setString(10, paymentStatus);
            ps.setString(11, normalizedPaymentMethod);
            ps.setDate(12, java.sql.Date.valueOf(checkInDate));
            ps.setDate(13, java.sql.Date.valueOf(checkOutDate));
            ps.setInt(14, (int) nights);
            ps.setInt(15, roomsQty);
            ps.setInt(16, request.getAdults() + request.getChildren());
            ps.setInt(17, request.getAdults());
            ps.setInt(18, request.getChildren());
            ps.setBigDecimal(19, avgPricePerNight);
            ps.setBigDecimal(20, subtotal);
            ps.setBigDecimal(21, tax);
            ps.setBigDecimal(22, totalAmount);
            ps.setBigDecimal(23, paidAmount);
            ps.setTimestamp(24, holdExpiresTs);
            ps.setTimestamp(25, holdExpiresTs);
            ps.setTimestamp(26, confirmedTs);
            ps.setString(27, inventoryState);
            ps.setString(28, request.getFullName().trim());
            ps.setString(29, request.getEmail().trim());
            ps.setString(30, request.getPhone().trim());
            ps.setString(31, request.getFullName().trim());
            ps.setString(32, request.getSpecialRequest());
            ps.setString(33, policyText);
            return ps;
        }, keyHolder);

        Long bookingId = keyHolder.getKey() != null ? keyHolder.getKey().longValue() : null;

        // 6. Tạo thông báo chuông đồng bộ cho Customer & Partner + tích điểm MeGo Club (nếu đã thanh toán PAID)
        recordBookingNotificationsAndLoyalty(
                bookingId,
                bookingCode,
                resolvedUserId,
                matchedHotel,
                matchedRoom,
                request.getFullName().trim(),
                checkInDate,
                checkOutDate,
                totalAmount,
                isBankTransfer
        );

        // 7. Ghi sự kiện Outbox
        if (outboxEventService != null) {
            outboxEventService.recordBookingConfirmed(
                    bookingId,
                    bookingCode,
                    resolvedUserId,
                    matchedHotel.id(),
                    matchedRoom.id(),
                    totalAmount
            );
        }

        return ChatBookingResponseDto.builder()
                .success(true)
                .bookingId(bookingId)
                .bookingCode(bookingCode)
                .status(bookingStatus)
                .paymentStatus(paymentStatus)
                .message(isBankTransfer
                        ? "Đã giữ phòng 10 phút. Vui lòng hoàn tất chuyển khoản VietQR."
                        : "Đặt phòng và thanh toán thành công.")
                .hotelId(matchedHotel.slug())
                .hotelName(matchedHotel.name())
                .roomId(matchedRoom.frontendRoomId())
                .roomName(matchedRoom.name())
                .checkIn(request.getCheckIn())
                .checkOut(request.getCheckOut())
                .nights((int) nights)
                .rooms(roomsQty)
                .pricePerNight(avgPricePerNight)
                .totalAmount(totalAmount)
                .remainingAvailableRooms(minRemainingAfterBook)
                .build();
    }

    /**
     * Ghi thông báo chuông cho cả Khách hàng & Đối tác sở hữu khách sạn, đồng thời cộng điểm hội viên MeGo Club nếu đơn đã thanh toán.
     */
    private void recordBookingNotificationsAndLoyalty(
            Long bookingId,
            String bookingCode,
            Long userId,
            HotelRow hotel,
            RoomRow room,
            String guestName,
            LocalDate checkIn,
            LocalDate checkOut,
            BigDecimal totalAmount,
            boolean isBankTransfer
    ) {
        try {
            String custTitle = isBankTransfer
                    ? "Đã tạo đơn giữ phòng #" + bookingCode
                    : "Đặt phòng đã được xác nhận";
            String custBody = isBankTransfer
                    ? "Đơn đặt phòng " + hotel.name() + " (Mã: " + bookingCode + ") đang được giữ chỗ 10 phút chờ bạn xác nhận chuyển khoản."
                    : "Đơn #" + bookingCode + " tại " + hotel.name() + " đã được xác nhận. MeGo đã nhận thanh toán của bạn.";

            jdbcTemplate.update("""
                    INSERT INTO customer_notifications (user_id, title, content, time_label, type, is_read, to_url, created_at, updated_at)
                    VALUES (?, ?, ?, 'Vừa xong', 'booking', false, '/customer/mybookings', NOW(), NOW())
                    """,
                    userId, custTitle, custBody
            );
            jdbcTemplate.update("""
                    INSERT INTO payment_notifications (role, target_id, type, title, body, booking_id, is_read, created_at, updated_at)
                    VALUES ('CUSTOMER', ?, 'BOOKING_CONFIRMED', ?, ?, ?, false, NOW(), NOW())
                    """,
                    userId, custTitle, custBody, bookingId
            );

            // Cộng điểm MeGo Club khi thanh toán hoàn tất (1 điểm / 10.000đ giống PlatformPaymentService.awardLoyaltyPoints)
            if (!isBankTransfer && totalAmount != null) {
                int earnedPoints = (int) (totalAmount.longValue() / 10_000L);
                if (earnedPoints > 0) {
                    jdbcTemplate.update(
                            "UPDATE auth_users SET loyalty_points = COALESCE(loyalty_points, 0) + ? WHERE id = ?",
                            earnedPoints, userId
                    );
                    jdbcTemplate.update("""
                            INSERT INTO customer_point_histories (user_id, points, reason, booking_code, created_at, updated_at)
                            VALUES (?, ?, ?, ?, NOW(), NOW())
                            """,
                            userId, earnedPoints, "Tích điểm đặt phòng " + hotel.name(), bookingCode
                    );
                }
            }

            // Thông báo cho Partner sở hữu khách sạn
            List<Long> partnerProfileIds = jdbcTemplate.query(
                    "SELECT partner_profile_id FROM hotel_hotels WHERE id = ? AND partner_profile_id IS NOT NULL",
                    (rs, rowNum) -> rs.getLong("partner_profile_id"),
                    hotel.id()
            );
            if (!partnerProfileIds.isEmpty()) {
                Long partnerProfileId = partnerProfileIds.getFirst();
                String partnerTitle = isBankTransfer
                        ? "Đơn đặt phòng mới #" + bookingCode
                        : "Đơn mới #" + bookingCode + " đã thanh toán qua MeGo";
                String partnerDesc = isBankTransfer
                        ? "Khách hàng " + guestName + " vừa đặt giữ phòng " + room.name() + " (" + checkIn + " - " + checkOut + ") qua MeGo AI."
                        : "Khách hàng " + guestName + " đã thanh toán đơn " + bookingCode + " qua MeGo. MeGo đang giữ tiền và sẽ đối soát sau khi khách trả phòng.";

                jdbcTemplate.update("""
                        INSERT INTO partner_notifications (partner_profile_id, hotel_id, title, description, time_label, is_read, to_url, created_at, updated_at)
                        VALUES (?, ?, ?, ?, 'Vừa xong', false, '/partner/bookings', NOW(), NOW())
                        """,
                        partnerProfileId, hotel.id(), partnerTitle, partnerDesc
                );

                List<Long> partnerUserIds = jdbcTemplate.query(
                        "SELECT user_id FROM partner_profiles WHERE id = ? AND user_id IS NOT NULL",
                        (rs, rowNum) -> rs.getLong("user_id"),
                        partnerProfileId
                );
                if (!partnerUserIds.isEmpty()) {
                    jdbcTemplate.update("""
                            INSERT INTO payment_notifications (role, target_id, type, title, body, booking_id, is_read, created_at, updated_at)
                            VALUES ('PARTNER', ?, 'BOOKING_PAID', ?, ?, ?, false, NOW(), NOW())
                            """,
                            partnerUserIds.getFirst(), partnerTitle, partnerDesc, bookingId
                    );
                }
            }
        } catch (Exception ex) {
            log.warn("[InternalCoreService] Không thể ghi thông báo/điểm thưởng phụ trợ cho đơn {}: {}", bookingCode, ex.getMessage());
        }
    }

    /**
     * Ánh xạ bản ghi khách sạn (`HotelRow`) cùng danh sách phòng và tiện nghi sang `InternalHotelDetailDto`.
     */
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

    /**
     * Hàm nạp chồng truy vấn danh sách khách sạn đang hoạt động theo tập ID (mặc định lấy tối đa 20 khách sạn nếu tập ID rỗng).
     */
    private List<HotelRow> queryHotelsFromDb(List<Long> matchedHotelIds) {
        return queryHotelsFromDb(matchedHotelIds, 20);
    }

    /**
     * Truy vấn thông tin khách sạn kèm địa danh và chính sách hủy từ MariaDB cho các khách sạn đang hoạt động và đã duyệt.
     */
    private List<HotelRow> queryHotelsFromDb(List<Long> matchedHotelIds, int emptyFilterLimit) {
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
                        LIMIT ?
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
                        ), Math.max(1, emptyFilterLimit));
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

    /**
     * Truy vấn toàn bộ các hạng phòng đang mở bán kèm giá thực tế hôm nay, số phòng trống hôm nay và ảnh đại diện gom nhóm theo `hotelId`.
     */
    private Map<Long, List<RoomRow>> queryRoomsByHotelFromDb() {
        try {
            List<RoomRow> rows = jdbcTemplate.query("""
                    SELECT rt.id, rt.hotel_id, rt.name, rt.description, rt.area_m2,
                           rt.max_adults, rt.max_children, rt.bed_type,
                           COALESCE(ri.price, rt.base_price) AS effective_price,
                           rt.total_rooms,
                           COALESCE(ri.available_rooms, rt.total_rooms) AS available_rooms,
                           COALESCE(ri.held_rooms, 0) AS held_rooms,
                           COALESCE(
                               (SELECT rti.url FROM inventory_room_type_images rti
                                WHERE rti.room_type_id = rt.id
                                ORDER BY rti.sort_order ASC, rti.id ASC LIMIT 1),
                               (SELECT hi.url FROM hotel_images hi
                                WHERE hi.hotel_id = rt.hotel_id
                                ORDER BY hi.is_primary DESC, hi.sort_order ASC, hi.id ASC LIMIT 1)
                           ) AS primary_image_url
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
                            rs.getInt("held_rooms"),
                            rs.getString("primary_image_url")
                    ));
            return rows.stream().collect(Collectors.groupingBy(RoomRow::hotelId));
        } catch (Exception ex) {
            log.warn("[InternalCoreService] Không thể truy vấn bảng inventory_room_types: {}", ex.getMessage());
            return Map.of();
        }
    }

    /**
     * Truy vấn danh sách cấu hình các hạng thẻ thành viên MeGo Club từ bảng `promotion_member_tiers`.
     */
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

    /**
     * Truy vấn danh sách tên các tiện ích chung từ bảng `hotel_catalog_amenities`.
     */
    private List<String> queryAmenitiesFromDb() {
        try {
            return jdbcTemplate.query(
                    "SELECT name FROM hotel_catalog_amenities ORDER BY scope, id",
                    (rs, rowNum) -> rs.getString(1));
        } catch (Exception ex) {
            return List.of();
        }
    }

    /**
     * Tổng hợp các chỉ số đếm toàn hệ thống (số khách sạn, hạng phòng, tổng phòng trống hôm nay, đối tác, người dùng).
     */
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

    /**
     * Thực thi câu lệnh SQL `COUNT`/`SUM` một cách an toàn (trả về 0 nếu có ngoại lệ hoặc giá trị null).
     */
    private long safeCount(String sql) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    /**
     * Kết xuất bản chụp văn bản dữ liệu thực tế của các khách sạn, phòng trống và hạng hội viên để nạp vào ngữ cảnh RAG.
     */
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

    /**
     * Định dạng số tiền `BigDecimal` sang chuỗi tiền tệ VNĐ có dấu chấm phân cách hàng nghìn.
     */
    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0";
        return NumberFormat.getInstance(Locale.of("vi", "VN")).format(amount.longValue());
    }
}

