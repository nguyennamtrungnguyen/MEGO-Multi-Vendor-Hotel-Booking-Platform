package com.mego.backend.shared.internalapi;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Đồng bộ dữ liệu mẫu (Tài khoản CUSTOMER/PARTNER/ADMIN, Điểm đến, Khách sạn, Hạng phòng, Tồn kho)
 * và dọn dẹp bảng vector cũ `hotel_embeddings` khỏi MariaDB của `core-business-service`
 * (bởi Vector Embeddings đã được chuyển hoàn toàn sang PostgreSQL pgvector trên `ai-service`).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CoreDataSeeder implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    /**
     * false: KHÔNG tạo tài khoản và dữ liệu mẫu (đặt ở production). Dữ liệu tham chiếu mà ứng dụng cần để chạy
     * (hạng thành viên, tiện ích, điểm đến) luôn được tạo nếu chưa có. Mặc định true để máy dev chạy như trước.
     */
    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;

    /**
     * Tùy chọn: nếu đặt thì dùng làm mật khẩu của MỌI tài khoản mẫu được tạo mới, thay cho mật khẩu viết cứng
     * (công khai) trong mã nguồn. Để trống thì giữ các mật khẩu mẫu quen thuộc.
     */
    @Value("${app.seed.demo-password:}")
    private String demoPassword;

    /**
     * Chạy tuần tự các bước khởi tạo dữ liệu tham chiếu và đồng bộ dữ liệu mẫu ngay sau khi ứng dụng khởi động.
     */
    @Override
    public void run(ApplicationArguments args) {
        // Dữ liệu tham chiếu ứng dụng cần để chạy: luôn tạo nếu chưa có
        runStep("xóa bảng vector cũ", this::dropLegacyHotelEmbeddingsTable);
        runStep("tạo hạng thành viên", this::seedMemberTiersIfEmpty);
        runStep("tạo tiện ích", this::seedAmenitiesIfEmpty);
        runStep("tạo điểm đến", this::seedDestinations);

        if (!seedEnabled) {
            log.info("[CoreDataSeeder] app.seed.enabled=false: không tạo tài khoản và dữ liệu mẫu");
            return;
        }
        if (environment.acceptsProfiles(Profiles.of("prod")) && (demoPassword == null || demoPassword.isBlank())) {
            // Không chặn: bản test công khai cần các tài khoản mẫu quen thuộc. Chỉ nhắc để không quên tắt khi dùng dữ liệu thật.
            log.warn("[CoreDataSeeder] Đang chạy production với tài khoản mẫu dùng MẬT KHẨU CÔNG KHAI trong mã nguồn "
                    + "(admin@mego.vn, partner@mego.vn, customer@mego.vn...). Dùng cho bản test; trước khi nhập dữ liệu thật "
                    + "hãy đặt SEED_DEMO_DATA=false (hoặc SEED_DEMO_PASSWORD để đổi mật khẩu chung).");
        }
        try {
            seedTestUsersAndPartners();
            syncWebHotelsAndRooms();
        } catch (Exception ex) {
            log.warn("[CoreDataSeeder] Bỏ qua đồng bộ dữ liệu mẫu: {}", ex.getMessage());
        }
        // Các bước sửa / bổ sung dữ liệu mẫu chạy cả trên DB đã có dữ liệu; chạy lại nhiều lần không sao
        runStep("sửa chủ sở hữu khách sạn mẫu", this::fixSeedHotelOwnership);
        runStep("tạo phòng vật lý", this::seedPhysicalRoomsIfMissing);
        runStep("tạo nhân viên mẫu", this::seedPartnerStaff);
        runStep("tạo hồ sơ đăng ký mẫu", this::seedPartnerApplications);
    }

    /**
     * Thực thi an toàn một bước khởi tạo dữ liệu và ghi log cảnh báo nếu bước đó gặp lỗi để không làm dừng ứng dụng.
     */
    private void runStep(String name, Runnable step) {
        try {
            step.run();
        } catch (Exception ex) {
            log.warn("[CoreDataSeeder] Bỏ qua bước {}: {}", name, ex.getMessage());
        }
    }

    // -----------------------------------------------------------------------
    // Sửa / bổ sung dữ liệu mẫu cho luồng đối tác
    // -----------------------------------------------------------------------

    /** Chủ sở hữu đúng của các khách sạn mẫu (theo email đối tác, không dùng id viết cứng). */
    private static final java.util.Map<String, String> SEED_HOTEL_OWNERS = java.util.Map.of(
            "grand-sunrise-boutique-hotel-da-nang", "partner@sunrise-danang.vn",
            "jw-marriott-phu-quoc", "partner@sunrise-danang.vn",
            "vinpearl-resort-spa-nha-trang", "partner@sunrise-danang.vn",
            "furama-resort-da-nang", "partner@mego.vn",
            "intercontinental-danang-sun-peninsula", "partner@mego.vn",
            "dalat-edensee-lake-resort", "partner@mego.vn",
            "the-imperial-hotel-vung-tau", "partner@mego.vn",
            "saigon-luxury-hotel-center", "partner@mego.vn");

    /**
     * Trước đây khách sạn mẫu gán partner_profile_id = 1/2/3 viết cứng: đối tác chưa được duyệt sở hữu 3 khách sạn
     * đang bán và Grand Sunrise không thuộc tài khoản mang tên Grand Sunrise. Chỉ sửa khách sạn đang lệch.
     */
    private void fixSeedHotelOwnership() {
        for (var entry : SEED_HOTEL_OWNERS.entrySet()) {
            Long profileId = profileIdByEmail(entry.getValue());
            if (profileId == null) continue;
            int changed = jdbcTemplate.update(
                    "UPDATE hotel_hotels SET partner_profile_id = ?, updated_at = NOW() WHERE slug = ? AND partner_profile_id <> ?",
                    profileId, entry.getKey(), profileId);
            if (changed > 0) {
                log.info("[CoreDataSeeder] Chuyển khách sạn mẫu {} sang đối tác {}", entry.getKey(), entry.getValue());
            }
        }
    }

    /** Hạng phòng chưa có phòng vật lý → tạo đủ total_rooms phòng (số phòng = tầng x 100 + thứ tự) để check-in gán được phòng. */
    private void seedPhysicalRoomsIfMissing() {
        java.util.List<java.util.Map<String, Object>> types = jdbcTemplate.queryForList("""
                SELECT rt.id, rt.hotel_id, rt.total_rooms
                FROM inventory_room_types rt
                WHERE NOT EXISTS (SELECT 1 FROM inventory_rooms r WHERE r.room_type_id = rt.id)
                ORDER BY rt.hotel_id, rt.id
                """);
        int created = 0;
        for (var t : types) {
            Long typeId = ((Number) t.get("id")).longValue();
            Long hotelId = ((Number) t.get("hotel_id")).longValue();
            int total = Math.min(((Number) t.get("total_rooms")).intValue(), 99);
            // Tầng = thứ tự hạng phòng trong khách sạn (hạng đầu tầng 1, hạng thứ hai tầng 2...)
            Integer floor = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM inventory_room_types WHERE hotel_id = ? AND id <= ?", Integer.class, hotelId, typeId);
            for (int i = 1; i <= total; i++) {
                jdbcTemplate.update("""
                        INSERT INTO inventory_rooms (room_type_id, room_number, floor, status, created_at, updated_at)
                        VALUES (?, ?, ?, 'AVAILABLE', NOW(), NOW())
                        """, typeId, String.valueOf(floor * 100 + i), floor);
                created++;
            }
        }
        if (created > 0) log.info("[CoreDataSeeder] Đã tạo {} phòng vật lý cho {} hạng phòng", created, types.size());
    }

    /** Nhân viên lễ tân mẫu của partner@mego.vn (đăng nhập được, quyền xem đơn + nhận/trả phòng). */
    private void seedPartnerStaff() {
        Long ownerProfileId = profileIdByEmail("partner@mego.vn");
        if (ownerProfileId == null) return;
        Long staffUserId = upsertUser("staff@mego.vn", "Staff@123", "Trần Thu Hà (Lễ tân)", "0905666777",
                "PARTNER_STAFF", "ACTIVE", true, 0);
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM partner_staffs WHERE user_id = ?", Integer.class, staffUserId);
        if (exists != null && exists > 0) return;
        jdbcTemplate.update("""
                INSERT INTO partner_staffs (partner_profile_id, user_id, position, hotel_id, created_at, updated_at)
                VALUES (?, ?, 'FRONT_DESK', NULL, NOW(), NOW())
                """, ownerProfileId, staffUserId);
        Long staffId = jdbcTemplate.queryForObject("SELECT id FROM partner_staffs WHERE user_id = ?", Long.class, staffUserId);
        for (String permission : new String[]{"BOOKING_VIEW", "BOOKING_CHECKIN_CHECKOUT"}) {
            jdbcTemplate.update("INSERT INTO partner_staff_permissions (staff_id, permission) VALUES (?, ?)", staffId, permission);
        }
        log.info("[CoreDataSeeder] Đã tạo nhân viên mẫu staff@mego.vn");
    }

    /** Hồ sơ đăng ký cho đối tác chờ duyệt / bị từ chối để trang "Theo dõi trạng thái hồ sơ" có dữ liệu. */
    private void seedPartnerApplications() {
        seedApplication("partner.pending@mego.vn", "MG-VN-2026-SEED1", "Phạm Quốc Bảo", "Khu nghỉ dưỡng Lavender Đà Lạt",
                "RESORT", 24, "4", "Hồ Tuyền Lâm, Phường 4, Đà Lạt", "0938111222", "ACB", "8899112233", "PHAM QUOC BAO",
                "PENDING", null);
        seedApplication("partner.rejected@mego.vn", "MG-VN-2026-SEED2", "Võ Thanh Tùng", "Homestay Biển Xanh",
                "HOMESTAY", 8, "2", "120 Thùy Vân, TP. Vũng Tàu", "0977333444", "MB", "999988887777", "VO THANH TUNG",
                "REJECTED", "Chưa bổ sung đầy đủ giấy chứng nhận đủ điều kiện PCCC và giấy phép kinh doanh lưu trú.");
    }

    /**
     * Chèn một bản ghi hồ sơ đăng ký đối tác mẫu vào bảng `partner_applications` nếu chưa tồn tại.
     */
    private void seedApplication(String email, String code, String repName, String propertyName, String category, int totalRooms,
                                 String stars, String address, String phone, String bank, String account, String holder,
                                 String status, String rejectReason) {
        Long userId = jdbcTemplate.query("SELECT id FROM auth_users WHERE email = ?",
                rs -> rs.next() ? rs.getLong(1) : null, email);
        if (userId == null) return;
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM partner_applications WHERE user_id = ? OR code = ?", Integer.class, userId, code);
        if (exists != null && exists > 0) return;
        String snapshot;
        try {
            snapshot = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(new java.util.LinkedHashMap<String, Object>() {{
                put("representativeName", repName);
                put("phone", phone);
                put("email", email);
                put("propertyName", propertyName);
                put("starRating", stars);
                put("hotelCategory", category);
                put("address", address);
                put("totalRooms", String.valueOf(totalRooms));
                put("bankCode", bank);
                put("accountNumber", account);
                put("accountHolder", holder);
                put("bankBranch", "");
                put("payoutCycle", "MONTHLY");
                put("acceptedTerms", true);
            }});
        } catch (Exception e) {
            snapshot = "{}";
        }
        jdbcTemplate.update("""
                INSERT INTO partner_applications
                (code, user_id, representative_name, email, property_name, hotel_category, total_rooms, submitted_at, sla_due_at,
                 status, reject_reason, form_snapshot, documents_json, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 1 DAY, ?, ?, ?, '[]', NOW(), NOW())
                """, code, userId, repName, email, propertyName, category, totalRooms, status, rejectReason, snapshot);
        log.info("[CoreDataSeeder] Đã tạo hồ sơ đăng ký mẫu {} cho {}", code, email);
    }

    /**
     * Tra cứu khóa chính `id` của hồ sơ đối tác (`partner_profiles`) dựa trên địa chỉ email tài khoản.
     */
    private Long profileIdByEmail(String email) {
        return jdbcTemplate.query("""
                SELECT p.id FROM partner_profiles p JOIN auth_users u ON u.id = p.user_id WHERE u.email = ? LIMIT 1
                """, rs -> rs.next() ? rs.getLong(1) : null, email);
    }

    /**
     * Xóa bỏ các bảng lưu trữ vector cũ trên MariaDB do dữ liệu nhúng nay đã chuyển sang PostgreSQL pgvector của `ai-service`.
     */
    private void dropLegacyHotelEmbeddingsTable() {
        try {
            jdbcTemplate.execute("DROP TABLE IF EXISTS hotel_embeddings");
            jdbcTemplate.execute("DROP TABLE IF EXISTS hotel_vectors");
            log.info("[CoreDataSeeder] Đã dọn dẹp bảng vector cũ `hotel_embeddings` khỏi MariaDB của core-business-service.");
        } catch (Exception ex) {
            log.debug("[CoreDataSeeder] Không thể xoá bảng cũ hotel_embeddings: {}", ex.getMessage());
        }
    }

    /**
     * Khởi tạo bộ tài khoản mẫu đầy đủ các vai trò (Customer, Partner đã duyệt/chờ duyệt/từ chối và Admin).
     */
    private void seedTestUsersAndPartners() {
        upsertUser(
                "customer@mego.vn",
                "Customer@123",
                "Nguyễn Minh Quân",
                "0905123456",
                "CUSTOMER",
                "ACTIVE",
                true,
                1500
        );
        upsertUser(
                "khachhang@gmail.com",
                "12345678",
                "Trần Thị Ngọc Anh",
                "0912345678",
                "CUSTOMER",
                "ACTIVE",
                true,
                350
        );

        Long partnerApprovedId = upsertUser(
                "partner@mego.vn",
                "Partner@123",
                "Lê Hoàng Bách (Sunrise & Furama Group)",
                "0905888999",
                "PARTNER",
                "ACTIVE",
                true,
                0
        );
        upsertPartnerProfile(
                partnerApprovedId,
                "Công ty Cổ phần Nghỉ dưỡng Biển Đông (MeGo Partner)",
                "0401987654",
                "28 Võ Nguyên Giáp, Quận Sơn Trà, Đà Nẵng",
                "0905888999",
                "Vietcombank",
                "0041000888999",
                "CONG TY CP NGHI DUONG BIEN DONG",
                "APPROVED",
                null
        );

        Long partnerDemoKhanhId = upsertUser(
                "partner@sunrise-danang.vn",
                "MeGo@2025",
                "Trần Minh Khoa",
                "0905678910",
                "PARTNER",
                "ACTIVE",
                true,
                0
        );
        upsertPartnerProfile(
                partnerDemoKhanhId,
                "Grand Sunrise Boutique Hotel Da Nang",
                "0402112233",
                "28 Võ Nguyên Giáp, Quận Sơn Trà, Đà Nẵng",
                "0905678910",
                "Techcombank",
                "19036688990011",
                "GRAND SUNRISE BOUTIQUE HOTEL",
                "APPROVED",
                null
        );

        Long partnerPendingId = upsertUser(
                "partner.pending@mego.vn",
                "Partner@123",
                "Phạm Quốc Bảo (Hồ sơ chờ duyệt)",
                "0938111222",
                "PARTNER",
                "ACTIVE",
                true,
                0
        );
        upsertPartnerProfile(
                partnerPendingId,
                "Khu nghỉ dưỡng Lavender Đà Lạt",
                "5801234567",
                "Hồ Tuyền Lâm, Phường 4, Đà Lạt",
                "0938111222",
                "ACB",
                "8899112233",
                "PHAM QUOC BAO",
                "PENDING",
                null
        );

        Long partnerRejectedId = upsertUser(
                "partner.rejected@mego.vn",
                "Partner@123",
                "Võ Thanh Tùng (Hồ sơ bị từ chối)",
                "0977333444",
                "PARTNER",
                "ACTIVE",
                true,
                0
        );
        upsertPartnerProfile(
                partnerRejectedId,
                "Homestay Biển Xanh",
                "0311223344",
                "120 Thùy Vân, TP. Vũng Tàu",
                "0977333444",
                "MB Bank",
                "999988887777",
                "VO THANH TUNG",
                "REJECTED",
                "Chưa bổ sung đầy đủ giấy chứng nhận đủ điều kiện PCCC và giấy phép kinh doanh lưu trú."
        );

        upsertUser(
                "admin@mego.vn",
                "Admin@123",
                "Quản trị viên Hệ thống MeGo",
                "0909000111",
                "ADMIN",
                "ACTIVE",
                true,
                0
        );
    }

    /**
     * Tạo mới tài khoản người dùng với mật khẩu mã hóa BCrypt nếu email chưa tồn tại và trả về `id` của tài khoản.
     */
    private Long upsertUser(
            String email,
            String rawPassword,
            String fullName,
            String phone,
            String role,
            String status,
            boolean emailVerified,
            int loyaltyPoints
    ) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auth_users WHERE email = ?", Integer.class, email);
        if (count == null || count == 0) {
            jdbcTemplate.update("""
                    INSERT INTO auth_users
                    (email, password_hash, full_name, phone, role, status, email_verified, loyalty_points, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW())
                    """,
                    email,
                    passwordEncoder.encode(demoPassword != null && !demoPassword.isBlank() ? demoPassword.trim() : rawPassword),
                    fullName,
                    phone,
                    role,
                    status,
                    emailVerified,
                    loyaltyPoints
            );
        }
        return jdbcTemplate.queryForObject(
                "SELECT id FROM auth_users WHERE email = ? LIMIT 1", Long.class, email);
    }

    /**
     * Tạo mới hoặc cập nhật trạng thái phê duyệt cho hồ sơ đối tác kinh doanh (`partner_profiles`) theo `userId`.
     */
    private void upsertPartnerProfile(
            Long userId,
            String businessName,
            String taxCode,
            String address,
            String contactPhone,
            String bankName,
            String bankAccountNumber,
            String bankAccountHolder,
            String approvalStatus,
            String rejectReason
    ) {
        if (userId == null) return;
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM partner_profiles WHERE user_id = ?", Integer.class, userId);
        if (count == null || count == 0) {
            jdbcTemplate.update("""
                    INSERT INTO partner_profiles
                    (user_id, business_name, tax_code, address, contact_phone, bank_name, bank_account_number, bank_account_holder, commission_rate, approval_status, reject_reason, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 15.00, ?, ?, NOW(), NOW())
                    """,
                    userId,
                    businessName,
                    taxCode,
                    address,
                    contactPhone,
                    bankName,
                    bankAccountNumber,
                    bankAccountHolder,
                    approvalStatus,
                    rejectReason
            );
        } else {
            jdbcTemplate.update("""
                    UPDATE partner_profiles
                    SET approval_status = ?, reject_reason = ?, updated_at = NOW()
                    WHERE user_id = ?
                    """,
                    approvalStatus,
                    rejectReason,
                    userId
            );
        }
    }

    /**
     * Khởi tạo danh mục 3 hạng thẻ thành viên MeGo Club (Silver, Gold, Platinum) nếu bảng đang trống.
     */
    private void seedMemberTiersIfEmpty() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM promotion_member_tiers", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        jdbcTemplate.update("""
                INSERT INTO promotion_member_tiers (name, min_points, discount_percent, benefits, created_at, updated_at)
                VALUES
                ('Silver', 0, 5.00, 'Giảm 5% giá phòng cơ bản, tích 1 điểm cho mỗi 10.000đ chi tiêu, hỗ trợ khách hàng ưu tiên.', NOW(), NOW()),
                ('Gold', 1000, 10.00, 'Giảm 10% giá phòng, miễn phí bữa sáng cho 2 khách, nhận phòng sớm từ 12:00 (tùy tình trạng phòng).', NOW(), NOW()),
                ('Platinum', 5000, 15.00, 'Giảm 15% mọi đặt phòng, nâng hạng phòng miễn phí, trả phòng muộn tới 15:00 và quyền vào phòng chờ VIP.', NOW(), NOW())
                """);
    }

    /**
     * Khởi tạo danh mục tiện nghi khách sạn và phòng tiêu chuẩn nếu bảng `hotel_catalog_amenities` đang trống.
     */
    private void seedAmenitiesIfEmpty() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM hotel_catalog_amenities", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        jdbcTemplate.update("""
                INSERT INTO hotel_catalog_amenities (name, icon, scope, category, created_at, updated_at)
                VALUES
                ('Hồ bơi vô cực', 'waves', 'HOTEL', 'Giải trí & Thư giãn', NOW(), NOW()),
                ('WiFi tốc độ cao 500Mbps', 'wifi', 'HOTEL', 'Tiện ích chung', NOW(), NOW()),
                ('Buffet sáng Á - Âu', 'utensils', 'HOTEL', 'Ẩm thực', NOW(), NOW()),
                ('Spa & Massage trị liệu', 'sparkles', 'HOTEL', 'Giải trí & Thư giãn', NOW(), NOW()),
                ('Phòng Gym 24/7', 'dumbbell', 'HOTEL', 'Thể thao', NOW(), NOW()),
                ('Đưa đón sân bay', 'car', 'HOTEL', 'Di chuyển', NOW(), NOW()),
                ('Bồn tắm nằm hướng biển', 'bath', 'ROOM', 'Tiện nghi phòng', NOW(), NOW()),
                ('Smart TV 65 inch 4K', 'tv', 'ROOM', 'Giải trí trong phòng', NOW(), NOW())
                """);
    }

    /** Điểm đến: dữ liệu tham chiếu, luôn có sẵn để đối tác chọn khi tạo khách sạn. Chạy lại nhiều lần không sao. */
    private void seedDestinations() {
        upsertDestination("Đà Nẵng", "da-nang", "Đà Nẵng", "Thành phố biển đáng sống với bãi biển Mỹ Khê, bán đảo Sơn Trà và cầu Rồng.", 16.0544070, 108.2021670);
        upsertDestination("Phú Quốc", "phu-quoc", "Kiên Giang", "Đảo Ngọc thiên đường nghỉ dưỡng nhiệt đới với bãi Khem và hoàng hôn tuyệt đẹp.", 10.2898790, 103.9840200);
        upsertDestination("Nha Trang", "nha-trang", "Khánh Hòa", "Vịnh biển xanh trong nằm trong top vịnh đẹp nhất thế giới.", 12.2387910, 109.1967490);
        upsertDestination("Đà Lạt", "da-lat", "Lâm Đồng", "Thành phố ngàn hoa với khí hậu se lạnh quanh năm và hồ Tuyền Lâm lãng mạn.", 11.9404190, 108.4583130);
        upsertDestination("Vũng Tàu", "vung-tau", "Bà Rịa - Vũng Tàu", "Thành phố biển sôi động gần TP.HCM với Bãi Sau cát trắng.", 10.3459900, 107.0842600);
        upsertDestination("Hồ Chí Minh", "ho-chi-minh", "TP. Hồ Chí Minh", "Trung tâm kinh tế - giải trí sầm uất với phố đi bộ Nguyễn Huệ và Quận 1.", 10.7768890, 106.7008060);
    }

    /**
     * Khởi tạo 8 khách sạn/resort mẫu cùng chính sách lưu trú, hạng phòng, hình ảnh và lịch tồn kho ban đầu nếu bảng trống.
     */
    private void syncWebHotelsAndRooms() {
        Integer hotelCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM hotel_hotels", Integer.class);
        if (hotelCount != null && hotelCount > 0) {
            return;
        }


        Long daNangId = getDestId("da-nang");
        Long phuQuocId = getDestId("phu-quoc");
        Long nhaTrangId = getDestId("nha-trang");
        Long daLatId = getDestId("da-lat");
        Long vungTauId = getDestId("vung-tau");
        Long hcmId = getDestId("ho-chi-minh");

        jdbcTemplate.update("""
                INSERT INTO hotel_hotels
                (partner_profile_id, destination_id, name, slug, address, star_rating, description, check_in_time, check_out_time, distance_to_center_km, approval_status, active, avg_rating, review_count, created_at, updated_at)
                VALUES
                (1, ?, 'Grand Sunrise Boutique Hotel Da Nang', 'grand-sunrise-boutique-hotel-da-nang', '28 Võ Nguyên Giáp, Bãi biển Mỹ Khê, Quận Sơn Trà, Đà Nẵng', 5, 'Khách sạn 5 sao mặt biển Mỹ Khê với hồ bơi chân mây tầng thượng và buffet sáng miễn phí.', '14:00', '12:00', 2.50, 'APPROVED', true, 4.85, 842, NOW(), NOW()),
                (1, ?, 'Furama Resort Danang Luxury & Villas', 'furama-resort-da-nang', '105 Võ Nguyên Giáp, Phường Khuê Mỹ, Quận Ngũ Hành Sơn, Đà Nẵng', 5, 'Resort 5 sao biểu tượng tại bãi biển Bắc Mỹ An với hồ bơi nhiệt đới, bãi biển riêng tư và ẩm thực quốc tế.', '14:00', '12:00', 4.50, 'APPROVED', true, 4.92, 1290, NOW(), NOW()),
                (1, ?, 'InterContinental Danang Sun Peninsula Resort', 'intercontinental-danang-sun-peninsula', 'Bãi Bắc, Bán đảo Sơn Trà, Quận Sơn Trà, Đà Nẵng', 5, 'Khu nghỉ dưỡng 5 sao huyền thoại trên bán đảo Sơn Trà với nhà hàng Michelin La Maison 1888 và vịnh biển biệt lập.', '15:00', '12:00', 14.00, 'APPROVED', true, 4.98, 2100, NOW(), NOW()),
                (2, ?, 'JW Marriott Emerald Bay Phú Quốc', 'jw-marriott-phu-quoc', 'Bãi Khem, Phường An Thới, Thành phố Phú Quốc, Kiên Giang', 5, 'Kiệt tác nghỉ dưỡng 5 sao tại Bãi Khem do kiến trúc sư Bill Bensley thiết kế.', '15:00', '12:00', 18.00, 'APPROVED', true, 4.95, 1560, NOW(), NOW()),
                (2, ?, 'Vinpearl Resort & Spa Nha Trang', 'vinpearl-resort-spa-nha-trang', 'Đảo Hòn Tre, Phường Vĩnh Nguyên, Nha Trang, Khánh Hòa', 5, 'Khu nghỉ dưỡng 5 sao trên đảo Hòn Tre với bãi biển riêng, hồ bơi lớn và công viên giải trí VinWonders kề bên.', '14:00', '12:00', 3.50, 'APPROVED', true, 4.88, 980, NOW(), NOW()),
                (3, ?, 'Dalat Edensee Lake Resort & Spa', 'dalat-edensee-lake-resort', 'Khu du lịch Hồ Tuyền Lâm, Phường 4, Thành phố Đà Lạt, Lâm Đồng', 5, 'Khu nghỉ dưỡng 5 sao phong cách Châu Âu lãng mạn ẩn mình giữa rừng thông ven hồ Tuyền Lâm.', '14:00', '12:00', 10.00, 'APPROVED', true, 4.82, 720, NOW(), NOW()),
                (3, ?, 'The Imperial Hotel Vũng Tàu', 'the-imperial-hotel-vung-tau', '159 Thùy Vân, Phường Thắng Tam, Thành phố Vũng Tàu', 5, 'Khách sạn 5 sao phong cách hoàng gia Anh cổ điển tại Bãi Sau Vũng Tàu với bãi biển riêng.', '14:00', '12:00', 2.00, 'APPROVED', true, 4.78, 840, NOW(), NOW()),
                (3, ?, 'Khách sạn Sài Gòn Luxury Suites', 'saigon-luxury-hotel-center', '88 Lê Lợi, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh', 4, 'Khách sạn 4 sao cao cấp ngay trung tâm Quận 1, kề cận phố đi bộ Nguyễn Huệ và chợ Bến Thành.', '14:00', '12:00', 0.30, 'APPROVED', true, 4.70, 650, NOW(), NOW())
                """,
                daNangId, daNangId, daNangId, phuQuocId, nhaTrangId, daLatId, vungTauId, hcmId);

        Long sunriseId = getHotelId("grand-sunrise-boutique-hotel-da-nang");
        Long furamaId = getHotelId("furama-resort-da-nang");
        Long interconId = getHotelId("intercontinental-danang-sun-peninsula");
        Long jwId = getHotelId("jw-marriott-phu-quoc");
        Long vinpearlId = getHotelId("vinpearl-resort-spa-nha-trang");
        Long edenseeId = getHotelId("dalat-edensee-lake-resort");
        Long imperialId = getHotelId("the-imperial-hotel-vung-tau");
        Long saigonId = getHotelId("saigon-luxury-hotel-center");

        jdbcTemplate.update("""
                INSERT INTO hotel_policies
                (hotel_id, check_in_from, check_in_until, check_out_until, free_cancel_before_hours, cancellation_fee_percent, refundable, allow_pay_at_hotel, require_manual_cancel_approval, child_policy, pet_policy, other_rules, created_at, updated_at)
                VALUES
                (?, '14:00:00', '23:30:00', '12:00:00', 24, 50.00, true, true, false, 'Miễn phí tối đa 2 trẻ em dưới 11 tuổi ngủ chung giường với bố mẹ.', 'Không cho phép mang theo thú cưng.', 'Bao gồm buffet sáng miễn phí hàng ngày.', NOW(), NOW()),
                (?, '14:00:00', '23:30:00', '12:00:00', 48, 50.00, true, true, false, 'Miễn phí 2 trẻ dưới 12 tuổi ngủ chung giường sẵn có.', 'Không cho phép mang thú cưng.', 'Miễn phí sử dụng hồ bơi nhiệt đới và bãi biển riêng.', NOW(), NOW()),
                (?, '15:00:00', '23:59:00', '12:00:00', 72, 100.00, true, true, false, 'Miễn phí trẻ dưới 12 tuổi đi cùng gia đình.', 'Không hỗ trợ thú cưng tại khu bảo tồn bán đảo Sơn Trà.', 'Đặc quyền cáp treo Nam Tram và trà chiều tại Club Lounge.', NOW(), NOW()),
                (?, '15:00:00', '23:59:00', '12:00:00', 72, 100.00, true, false, false, 'Trẻ em dưới 12 tuổi được miễn phí ăn sáng.', 'Không cho phép thú cưng vào khu vực biệt thự biển.', 'Hỗ trợ xe đón sân bay Phú Quốc khi đặt trước 24 giờ.', NOW(), NOW()),
                (?, '14:00:00', '23:00:00', '12:00:00', 48, 50.00, true, false, false, 'Miễn phí tối đa 2 trẻ dưới 6 tuổi; ưu đãi vé cáp treo VinWonders.', 'Không hỗ trợ mang thú cưng.', 'Miễn phí cano cao tốc sang đảo Hòn Tre.', NOW(), NOW()),
                (?, '14:00:00', '22:30:00', '12:00:00', 24, 20.00, true, true, false, 'Miễn phí 1 trẻ em dưới 10 tuổi ở cùng bố mẹ.', 'Cho phép mang thú cưng nhỏ dưới 10kg ở khu Garden Villa (báo trước lễ tân).', 'Có lò sưởi ấm áp trong phòng ngủ.', NOW(), NOW()),
                (?, '14:00:00', '23:00:00', '12:00:00', 24, 30.00, true, true, false, 'Miễn phí trẻ dưới 6 tuổi ngủ chung giường.', 'Cho phép thú cưng nhỏ dưới 7kg (có phụ phí vệ sinh).', 'Lối đi riêng qua cầu bộ hành ra Bãi Sau.', NOW(), NOW()),
                (?, '14:00:00', '23:59:00', '12:00:00', 24, 20.00, true, true, false, 'Miễn phí 1 trẻ dưới 11 tuổi ngủ chung giường.', 'Không cho phép thú cưng.', 'Cách phố đi bộ Nguyễn Huệ 200m.', NOW(), NOW())
                """,
                sunriseId, furamaId, interconId, jwId, vinpearlId, edenseeId, imperialId, saigonId);

        jdbcTemplate.update("""
                INSERT INTO inventory_room_types
                (hotel_id, name, description, area_m2, max_adults, max_children, bed_type, base_price, total_rooms, active, created_at, updated_at)
                VALUES
                (?, 'Deluxe Giường Đôi Hướng Phố', 'room-sunrise-deluxe-city', 32.00, 2, 1, '1 Giường đôi Queen', 1450000.00, 10, true, NOW(), NOW()),
                (?, 'Premier Hướng Biển Mỹ Khê', 'room-sunrise-premier-ocean', 45.00, 3, 1, '1 Giường King hoặc 2 Giường đơn', 1950000.00, 8, true, NOW(), NOW()),
                (?, 'Deluxe Hướng Vườn Nhiệt Đới', 'room-furama-deluxe-garden', 43.00, 2, 2, '1 Giường đôi King hoặc 2 Giường đơn', 3350000.00, 12, true, NOW(), NOW()),
                (?, 'Ocean Suite Hướng Biển Trực Diện', 'room-furama-ocean-suite', 85.00, 3, 2, '1 Giường đôi Super King', 4950000.00, 6, true, NOW(), NOW()),
                (?, 'Classic Resort Ocean View', 'room-intercon-resort-classic', 70.00, 2, 2, '1 Giường King', 7800000.00, 8, true, NOW(), NOW()),
                (?, 'Heaven Penthouse Biệt Lập Sơn Trà', 'room-intercon-heaven-penthouse', 170.00, 4, 2, '2 Giường King lớn + Hồ bơi vô cực riêng', 14500000.00, 4, true, NOW(), NOW()),
                (?, 'Emerald Bay View Room', 'room-jw-emerald-bay-view', 54.00, 2, 2, '1 Giường King', 4890000.00, 10, true, NOW(), NOW()),
                (?, 'Turquoise Suite Bãi Khem', 'room-jw-turquoise-suite', 90.00, 3, 2, '1 Giường King cỡ lớn + 1 Sofa bed', 7900000.00, 6, true, NOW(), NOW()),
                (?, 'Deluxe Hướng Biển', 'room-vinpearl-deluxe-ocean', 45.00, 2, 2, '1 Giường đôi King hoặc 2 Giường đơn', 2690000.00, 15, true, NOW(), NOW()),
                (?, 'Villa Biển Đảo 2 Phòng Ngủ', 'room-vinpearl-ocean-villa', 120.00, 4, 2, '2 Giường King lớn', 5200000.00, 6, true, NOW(), NOW()),
                (?, 'Mimosa Deluxe Garden View', 'room-edensee-mimosa-deluxe', 40.00, 2, 1, '1 Giường King', 2190000.00, 10, true, NOW(), NOW()),
                (?, 'Camellia Suite Ven Hồ Tuyền Lâm', 'room-edensee-lake-suite', 70.00, 3, 2, '1 Giường King + Ban công ngắm hồ', 3350000.00, 6, true, NOW(), NOW()),
                (?, 'Deluxe Hướng Phố', 'room-imperial-deluxe', 40.00, 2, 1, '1 Giường đôi Queen', 1850000.00, 12, true, NOW(), NOW()),
                (?, 'Grand Suite Hướng Biển Hoàng Gia', 'room-imperial-ocean-suite', 72.00, 3, 2, '1 Giường đôi King siêu lớn', 2950000.00, 6, true, NOW(), NOW()),
                (?, 'Deluxe Trung Tâm Sài Gòn', 'room-saigon-deluxe', 34.00, 2, 1, '1 Giường đôi Queen', 1250000.00, 12, true, NOW(), NOW()),
                (?, 'Executive Suite Ngắm Phố Đi Bộ', 'room-saigon-executive-suite', 58.00, 3, 2, '1 Giường King + Phòng khách riêng biệt', 1890000.00, 8, true, NOW(), NOW())
                """,
                sunriseId, sunriseId, furamaId, furamaId, interconId, interconId, jwId, jwId,
                vinpearlId, vinpearlId, edenseeId, edenseeId, imperialId, imperialId, saigonId, saigonId);

        String[][] roomTypeImages = {
                {"room-sunrise-deluxe-city", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=600&q=80"},
                {"room-sunrise-premier-ocean", "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=80"},
                {"room-furama-deluxe-garden", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=600&q=80"},
                {"room-furama-ocean-suite", "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=80"},
                {"room-intercon-resort-classic", "https://images.unsplash.com/photo-1551882547-ff40c63fe5fa?auto=format&fit=crop&w=600&q=80"},
                {"room-intercon-heaven-penthouse", "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=600&q=80"},
                {"room-jw-emerald-bay-view", "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=600&q=80"},
                {"room-jw-turquoise-suite", "https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=600&q=80"},
                {"room-vinpearl-deluxe-ocean", "https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=600&q=80"},
                {"room-vinpearl-ocean-villa", "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=80"},
                {"room-edensee-mimosa-deluxe", "https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?auto=format&fit=crop&w=600&q=80"},
                {"room-edensee-lake-suite", "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=600&q=80"},
                {"room-imperial-deluxe", "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=600&q=80"},
                {"room-imperial-ocean-suite", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=600&q=80"},
                {"room-saigon-deluxe", "https://images.unsplash.com/photo-1590490360182-c33d57733427?auto=format&fit=crop&w=600&q=80"},
                {"room-saigon-executive-suite", "https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=600&q=80"}
        };
        for (String[] roomTypeImage : roomTypeImages) {
            jdbcTemplate.update("""
                    INSERT INTO inventory_room_type_images
                    (room_type_id, url, sort_order, created_at, updated_at)
                    SELECT id, ?, 0, NOW(), NOW()
                    FROM inventory_room_types
                    WHERE description = ?
                    """, roomTypeImage[1], roomTypeImage[0]);
        }

        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        jdbcTemplate.update("""
                INSERT INTO inventory_room_inventories
                (room_type_id, date, total_rooms, available_rooms, held_rooms, price, closed, version, created_at, updated_at)
                SELECT id, ?, total_rooms, GREATEST(total_rooms - 3, 2), 1, base_price, false, 0, NOW(), NOW()
                FROM inventory_room_types
                """, today);
        jdbcTemplate.update("""
                INSERT INTO inventory_room_inventories
                (room_type_id, date, total_rooms, available_rooms, held_rooms, price, closed, version, created_at, updated_at)
                SELECT id, ?, total_rooms, GREATEST(total_rooms - 2, 2), 0, base_price, false, 0, NOW(), NOW()
                FROM inventory_room_types
                """, tomorrow);
    }

    /**
     * Thêm mới một địa danh điểm đến du lịch vào bảng `hotel_destinations` nếu chưa tồn tại `slug`.
     */
    private void upsertDestination(String name, String slug, String province, String desc, double lat, double lng) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM hotel_destinations WHERE slug = ?", Integer.class, slug);
        if (count == null || count == 0) {
            jdbcTemplate.update("""
                    INSERT INTO hotel_destinations (name, slug, province, country, description, latitude, longitude, created_at, updated_at)
                    VALUES (?, ?, ?, 'Việt Nam', ?, ?, ?, NOW(), NOW())
                    """, name, slug, province, desc, lat, lng);
        }
    }

    /**
     * Lấy khóa chính `id` của điểm đến du lịch theo chuỗi định danh `slug`.
     */
    private Long getDestId(String slug) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM hotel_destinations WHERE slug = ? LIMIT 1", Long.class, slug);
    }

    /**
     * Lấy khóa chính `id` của khách sạn theo chuỗi định danh `slug`.
     */
    private Long getHotelId(String slug) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM hotel_hotels WHERE slug = ? LIMIT 1", Long.class, slug);
    }
}

