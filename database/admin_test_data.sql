-- =====================================================================================
-- MEGO HOTEL BOOKING PLATFORM - BỘ DỮ LIỆU SQL TEST TOÀN DIỆN PHÂN HỆ ADMIN
-- File: admin_test_data.sql
-- Mục đích: Nạp dữ liệu đầy đủ cho toàn bộ 10 chức năng của Admin:
--   1. Dashboard Tổng quan (GMV, Hoa hồng, Booking, Đối tác, Cảnh báo)
--   2. Duyệt hồ sơ Đối tác (partner_applications & partner_profiles)
--   3. Kiểm duyệt Khách sạn & Listing (hotel_destinations, hotel_hotels, hotel_images)
--   4. Quản lý Tài khoản Người dùng (auth_users: ACTIVE, LOCKED, PENDING_VERIFICATION)
--   5. Quản lý Vai trò & Phân quyền RBAC (admin_roles, admin_role_permissions)
--   6. Quản lý Đơn đặt phòng (booking_bookings: CONFIRMED, COMPLETED, CANCELLED, CHECKED_IN)
--   7. Chiến dịch Khuyến mãi Toàn sàn (promotion_vouchers: PLATFORM scope)
--   8. Đối soát Tài chính & Payout (tính toán từ booking_bookings + hotel_hotels)
--   9. Kiểm duyệt Đánh giá vi phạm (review_reviews & review_photos: REPORTED, HIDDEN, VISIBLE)
--  10. Nhật ký Hệ thống Audit Trail (admin_audit_logs)
-- =====================================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- Lấy password hash chuẩn từ tài khoản sẵn có (mặc định mật khẩu: Admin@123)
SET @default_pwd = COALESCE(
    (SELECT password_hash FROM auth_users WHERE email = 'admin@mego.vn' LIMIT 1),
    '$2a$10$8.UnVuG9HHgffUDAlk8qfOuVGkqRzgVymGe07xd00DMxs.AQubh4a'
);

-- =====================================================================================
-- 1. BẢNG NGƯỜI DÙNG (auth_users) - Đầy đủ Role (ADMIN, PARTNER, CUSTOMER) & Trạng thái
-- =====================================================================================
INSERT INTO auth_users (
    email, password_hash, full_name, phone, gender, nationality, address,
    role, status, email_verified, loyalty_points,
    suspension_reason, suspension_note, suspension_duration, suspended_at, suspended_by,
    created_at, updated_at
) VALUES
-- Quản trị viên
('admin@mego.vn', @default_pwd, 'Vũ Hoàng Nam (Super Admin)', '0909000111', 'MALE', 'Việt Nam', 'Quận 1, TP. Hồ Chí Minh', 'ADMIN', 'ACTIVE', 1, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 180 DAY, NOW()),
('mod.content@mego.vn', @default_pwd, 'Lê Thị Thanh Mai (Content Mod)', '0909000222', 'FEMALE', 'Việt Nam', 'Quận Hải Châu, Đà Nẵng', 'ADMIN', 'ACTIVE', 1, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 120 DAY, NOW()),
('finance.admin@mego.vn', @default_pwd, 'Trần Đức Huy (Finance Admin)', '0909000333', 'MALE', 'Việt Nam', 'Quận Cầu Giấy, Hà Nội', 'ADMIN', 'ACTIVE', 1, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 90 DAY, NOW()),

-- Đối tác (PARTNER)
('partner.phuquoc@mego.vn', @default_pwd, 'Lê Thanh Hùng (Grand Ocean Group)', '0918234567', 'MALE', 'Việt Nam', 'Bãi Trường, Dương Tơ, Phú Quốc', 'PARTNER', 'ACTIVE', 1, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 60 DAY, NOW()),
('partner.danang@mego.vn', @default_pwd, 'Nguyễn Mai Chi (Sông Hàn Hospitality)', '0905889912', 'FEMALE', 'Việt Nam', '45 Trần Hưng Đạo, Sơn Trà, Đà Nẵng', 'PARTNER', 'ACTIVE', 1, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 45 DAY, NOW()),
('partner.sapa@mego.vn', @default_pwd, 'Hoàng Thị Mai (Bản Mây Homestay)', '0944555777', 'FEMALE', 'Việt Nam', 'Bản Cát Cát, Thị xã Sa Pa, Lào Cai', 'PARTNER', 'ACTIVE', 1, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 30 DAY, NOW()),
('partner.nhatrang@mego.vn', @default_pwd, 'Đặng Quốc Khánh (Hoàng Gia Bay)', '0972334455', 'MALE', 'Việt Nam', '60 Trần Phú, Lộc Thọ, Nha Trang', 'PARTNER', 'ACTIVE', 1, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 25 DAY, NOW()),
('partner.dalat@mego.vn', @default_pwd, 'Phạm Thu Ngân (Edensee Pine Resort)', '0938112233', 'FEMALE', 'Việt Nam', 'Hồ Tuyền Lâm, Phường 4, Đà Lạt', 'PARTNER', 'PENDING_VERIFICATION', 0, 0, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 5 DAY, NOW()),
('partner.suspended@mego.vn', @default_pwd, 'Trương Văn Phát (Cơ sở bị đình chỉ)', '0966778899', 'MALE', 'Việt Nam', 'Bãi Cháy, TP. Hạ Long, Quảng Ninh', 'PARTNER', 'LOCKED', 1, 0, 'Vi phạm cam kết chất lượng phòng & hủy phòng khách đã đặt', 'Nhận 5 khiếu nại liên tiếp từ khách hàng về việc tự ý tăng giá tại quầy lễ tân.', '30_days', NOW() - INTERVAL 3 DAY, 'Super Admin', NOW() - INTERVAL 50 DAY, NOW()),

-- Khách hàng (CUSTOMER) - Có cả ACTIVE, LOCKED, PENDING_VERIFICATION
('customer.vip@mego.vn', @default_pwd, 'Phạm Nhật Minh (Hội viên Platinum)', '0912888999', 'MALE', 'Việt Nam', 'Khu đô thị Sala, TP. Thủ Đức, TP.HCM', 'CUSTOMER', 'ACTIVE', 1, 15800, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 150 DAY, NOW()),
('customer.gold@mego.vn', @default_pwd, 'Đỗ Ngọc Lan Anh (Hội viên Gold)', '0988776655', 'FEMALE', 'Việt Nam', 'Phố Huế, Quận Hai Bà Trưng, Hà Nội', 'CUSTOMER', 'ACTIVE', 1, 6400, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 95 DAY, NOW()),
('customer.silver@mego.vn', @default_pwd, 'Bùi Anh Tuấn', '0933445566', 'MALE', 'Việt Nam', 'Quận Ninh Kiều, Cần Thơ', 'CUSTOMER', 'ACTIVE', 1, 1850, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 40 DAY, NOW()),
('customer.new@mego.vn', @default_pwd, 'Lương Bích Hữu', '0977112233', 'FEMALE', 'Việt Nam', 'TP. Biên Hòa, Đồng Nai', 'CUSTOMER', 'PENDING_VERIFICATION', 0, 100, NULL, NULL, NULL, NULL, NULL, NOW() - INTERVAL 2 DAY, NOW()),
('customer.fraud@mego.vn', @default_pwd, 'Nguyễn Văn Hùng (Tài khoản Gian lận)', '0904999000', 'MALE', 'Việt Nam', 'Quận Hoàng Mai, Hà Nội', 'CUSTOMER', 'LOCKED', 1, 0, 'Lạm dụng mã khuyến mãi & tạo đơn ảo giữ chỗ', 'Hệ thống chống gian lận phát hiện 12 đơn giữ phòng không thanh toán liên tiếp từ cùng 1 thiết bị.', 'permanent', NOW() - INTERVAL 1 DAY, 'Super Admin', NOW() - INTERVAL 20 DAY, NOW()),
('customer.spam@mego.vn', @default_pwd, 'Hoàng Thế Vinh (Vi phạm đánh giá)', '0919001122', 'MALE', 'Việt Nam', 'Quận Thanh Khê, Đà Nẵng', 'CUSTOMER', 'LOCKED', 1, 250, 'Đăng tải đánh giá xúc phạm & quảng cáo đối thủ', 'Vi phạm điều 8.3 Quy chế sàn MeGo khi bình luận tại Grand Sunrise Boutique.', '7_days', NOW() - INTERVAL 2 DAY, 'Content Mod', NOW() - INTERVAL 35 DAY, NOW())
ON DUPLICATE KEY UPDATE
    full_name = VALUES(full_name),
    phone = VALUES(phone),
    status = VALUES(status),
    loyalty_points = VALUES(loyalty_points),
    suspension_reason = VALUES(suspension_reason),
    suspension_note = VALUES(suspension_note),
    suspension_duration = VALUES(suspension_duration),
    suspended_at = VALUES(suspended_at),
    suspended_by = VALUES(suspended_by),
    updated_at = NOW();

-- Lấy ID của các user đối tác & khách hàng vừa tạo để liên kết FK chuẩn xác
SET @u_partner_pq = (SELECT id FROM auth_users WHERE email = 'partner.phuquoc@mego.vn' LIMIT 1);
SET @u_partner_dn = (SELECT id FROM auth_users WHERE email = 'partner.danang@mego.vn' LIMIT 1);
SET @u_partner_sp = (SELECT id FROM auth_users WHERE email = 'partner.sapa@mego.vn' LIMIT 1);
SET @u_partner_nt = (SELECT id FROM auth_users WHERE email = 'partner.nhatrang@mego.vn' LIMIT 1);
SET @u_partner_dl = (SELECT id FROM auth_users WHERE email = 'partner.dalat@mego.vn' LIMIT 1);
SET @u_partner_hl = (SELECT id FROM auth_users WHERE email = 'partner.suspended@mego.vn' LIMIT 1);

SET @u_cust_vip = (SELECT id FROM auth_users WHERE email = 'customer.vip@mego.vn' LIMIT 1);
SET @u_cust_gold = (SELECT id FROM auth_users WHERE email = 'customer.gold@mego.vn' LIMIT 1);
SET @u_cust_silver = (SELECT id FROM auth_users WHERE email = 'customer.silver@mego.vn' LIMIT 1);
SET @u_cust_fraud = (SELECT id FROM auth_users WHERE email = 'customer.fraud@mego.vn' LIMIT 1);

-- =====================================================================================
-- 2. HỒ SƠ ĐỐI TÁC (partner_profiles) & ĐƠN ĐĂNG KÝ THẨM ĐỊNH (partner_applications)
-- =====================================================================================
INSERT INTO partner_profiles (
    user_id, business_name, tax_code, address, contact_phone,
    bank_name, bank_account_number, bank_account_holder,
    commission_rate, approval_status, reject_reason, created_at, updated_at
) VALUES
(@u_partner_pq, 'Công ty TNHH Đầu tư & Du lịch Biển Xanh Phú Quốc', '0314892182', 'Bãi Trường, Xã Dương Tơ, TP. Phú Quốc, Kiên Giang', '0918234567', 'Vietcombank - CN Phú Quốc', '0071000989999', 'CTY TNHH DAU TU VA DU LICH BIEN XANH PHU QUOC', 15.00, 'APPROVED', NULL, NOW() - INTERVAL 60 DAY, NOW()),
(@u_partner_dn, 'Công ty CP Dịch Vụ Du Lịch Sông Hàn Đà Nẵng', '0401827491', '45 Trần Hưng Đạo, Quận Sơn Trà, Đà Nẵng', '0905889912', 'Techcombank - CN Đà Nẵng', '19034827165012', 'CTY CP DICH VU DU LICH SONG HAN', 14.00, 'APPROVED', NULL, NOW() - INTERVAL 45 DAY, NOW()),
(@u_partner_sp, 'Hộ Kinh Doanh Du Lịch Bản Mây Sa Pa', '8271649201', 'Bản Cát Cát, Xã San Sả Hồ, Thị xã Sa Pa, Lào Cai', '0944555777', 'VietinBank - CN Sa Pa', '1028374659', 'HOANG THI MAI', 12.00, 'PENDING', 'Cần bổ sung biên bản nghiệm thu PCCC năm 2026', NOW() - INTERVAL 15 DAY, NOW()),
(@u_partner_nt, 'Công ty TNHH MTV Khách Sạn Biển Hoàng Gia', '4201982736', '60 Trần Phú, Phường Lộc Thọ, TP. Nha Trang, Khánh Hòa', '0972334455', 'MBBank - CN Nha Trang', '02345678901', 'CTY TNHH MTV KHACH SAN BIEN HOANG GIA', 13.50, 'APPROVED', NULL, NOW() - INTERVAL 25 DAY, NOW()),
(@u_partner_dl, 'Công ty CP Nghỉ Dưỡng Rừng Thông Đà Lạt', '5801998877', 'Khu du lịch Hồ Tuyền Lâm, Phường 4, TP. Đà Lạt', '0938112233', 'ACB - CN Lâm Đồng', '889911223344', 'CTY CP NGHI DUONG RUNG THONG DA LAT', 15.00, 'PENDING', NULL, NOW() - INTERVAL 5 DAY, NOW()),
(@u_partner_hl, 'Công ty TNHH Du thuyền & Khách sạn Vịnh Hạ Long', '5701445566', 'Đường Hạ Long, Phường Bãi Cháy, TP. Hạ Long', '0966778899', 'BIDV - CN Quảng Ninh', '4401000889900', 'CTY TNHH DU THUYEN VA KS VINH HA LONG', 15.00, 'SUSPENDED', 'Đình chỉ do vi phạm quy chế vận hành đặt phòng trên sàn', NOW() - INTERVAL 50 DAY, NOW())
ON DUPLICATE KEY UPDATE
    business_name = VALUES(business_name),
    approval_status = VALUES(approval_status),
    reject_reason = VALUES(reject_reason),
    updated_at = NOW();

-- Hồ sơ chờ duyệt & đã xử lý tại màn hình /admin/partners
INSERT INTO partner_applications (
    code, user_id, representative_name, email, property_name,
    hotel_category, total_rooms, submitted_at, sla_due_at,
    status, reject_reason, created_at, updated_at
) VALUES
('#PRQ-2026-0891', @u_partner_pq, 'Lê Thanh Hùng', 'contact@grandoceanphuquoc.vn', 'Grand Ocean Luxury Resort & Villas Phú Quốc', 'Resort nghỉ dưỡng 5 sao', 120, NOW() - INTERVAL 4 HOUR, NOW() + INTERVAL 20 HOUR, 'PENDING', NULL, NOW() - INTERVAL 4 HOUR, NOW()),
('#PRQ-2026-0887', @u_partner_dn, 'Nguyễn Mai Chi', 'gm@danangriverside.com', 'Danang Riverside Boutique Hotel', 'Khách sạn 4 sao ven sông', 54, NOW() - INTERVAL 1 DAY, NOW() + INTERVAL 12 HOUR, 'PENDING', NULL, NOW() - INTERVAL 1 DAY, NOW()),
('#PRQ-2026-0882', @u_partner_sp, 'Hoàng Thị Mai', 'sapamistyvalley@gmail.com', 'Sapa Misty Valley Eco Homestay & Spa', 'Homestay & Bungalow núi rừng', 22, NOW() - INTERVAL 2 DAY, NOW() + INTERVAL 6 HOUR, 'PENDING', 'Yêu cầu bổ sung tài liệu: Giấy chứng nhận đủ điều kiện PCCC cấp mới năm 2026.', NOW() - INTERVAL 2 DAY, NOW()),
('#PRQ-2026-0879', @u_partner_nt, 'Đặng Quốc Khánh', 'booking@nhatrangsunset.com', 'Nha Trang Sunset Bay Hotel & Suites', 'Khách sạn 4 sao biển Trần Phú', 85, NOW() - INTERVAL 2 DAY, NOW() + INTERVAL 4 HOUR, 'PENDING', NULL, NOW() - INTERVAL 2 DAY, NOW()),
('#PRQ-2026-0875', @u_partner_dl, 'Phạm Thu Ngân', 'info@dalatpineresort.vn', 'Dalat Pine Sanctuary Luxury Villas', 'Biệt thự nghỉ dưỡng đồi thông 5 sao', 38, NOW() - INTERVAL 3 DAY, NOW() + INTERVAL 2 HOUR, 'PENDING', NULL, NOW() - INTERVAL 3 DAY, NOW()),
('#PRQ-2026-0860', @u_partner_dn, 'Trần Minh Khoa', 'partner@sunrise-danang.vn', 'Grand Sunrise Boutique Hotel Da Nang', 'Khách sạn 5 sao biển Mỹ Khê', 96, NOW() - INTERVAL 15 DAY, NOW() - INTERVAL 14 DAY, 'APPROVED', NULL, NOW() - INTERVAL 15 DAY, NOW()),
('#PRQ-2026-0851', @u_partner_hl, 'Trương Văn Phát', 'halongpearl@hotel.vn', 'Ha Long Pearl Bay Hotel & Marina', 'Khách sạn 3 sao', 40, NOW() - INTERVAL 20 DAY, NOW() - INTERVAL 19 DAY, 'REJECTED', 'Ảnh chụp giấy phép kinh doanh bị mờ và mã số thuế không khớp với cổng thông tin quốc gia.', NOW() - INTERVAL 20 DAY, NOW())
ON DUPLICATE KEY UPDATE
    property_name = VALUES(property_name),
    hotel_category = VALUES(hotel_category),
    total_rooms = VALUES(total_rooms),
    status = VALUES(status),
    reject_reason = VALUES(reject_reason),
    updated_at = NOW();

-- =====================================================================================
-- 3. ĐIỂM ĐẾN (hotel_destinations) & KHÁCH SẠN (hotel_hotels, hotel_images)
-- =====================================================================================
INSERT INTO hotel_destinations (
    name, slug, province, country, image_url, description, latitude, longitude, created_at, updated_at
) VALUES
('Đà Nẵng', 'da-nang', 'Đà Nẵng', 'Việt Nam', 'https://images.unsplash.com/photo-1559592413-7cec4d0cae2b?w=800', 'Thành phố biển đáng sống nhất Việt Nam với bãi biển Mỹ Khê và Cầu Rồng.', 16.0544068, 108.2021667, NOW(), NOW()),
('Phú Quốc', 'phu-quoc', 'Kiên Giang', 'Việt Nam', 'https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=800', 'Đảo Ngọc thiên đường nghỉ dưỡng nhiệt đới với những khu resort 5 sao đẳng cấp.', 10.2898790, 103.9840200, NOW(), NOW()),
('Nha Trang', 'nha-trang', 'Khánh Hòa', 'Việt Nam', 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=800', 'Vịnh biển đẹp bậc nhất thế giới với hoạt động lặn biển và nghỉ dưỡng cao cấp.', 12.2387911, 109.1967488, NOW(), NOW()),
('Đà Lạt', 'da-lat', 'Lâm Đồng', 'Việt Nam', 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=800', 'Thành phố ngàn hoa trong sương mù với những căn biệt thự cổ giữa rừng thông.', 11.9404192, 108.4583132, NOW(), NOW()),
('Sa Pa', 'sa-pa', 'Lào Cai', 'Việt Nam', 'https://images.unsplash.com/photo-1528127269322-539801943592?w=800', 'Thị trấn mờ sương vùng Tây Bắc với đỉnh Fansipan và thung lũng Mường Hoa.', 22.3363608, 103.8437852, NOW(), NOW()),
('Hạ Long', 'ha-long', 'Quảng Ninh', 'Việt Nam', 'https://images.unsplash.com/photo-1528127269322-539801943592?w=800', 'Kỳ quan thiên nhiên thế giới Vịnh Hạ Long với hệ thống resort và du thuyền 5 sao.', 20.9599020, 107.0425420, NOW(), NOW())
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    province = VALUES(province),
    updated_at = NOW();

SET @dest_dn = (SELECT id FROM hotel_destinations WHERE slug = 'da-nang' LIMIT 1);
SET @dest_pq = (SELECT id FROM hotel_destinations WHERE slug = 'phu-quoc' LIMIT 1);
SET @dest_nt = (SELECT id FROM hotel_destinations WHERE slug = 'nha-trang' LIMIT 1);
SET @dest_dl = (SELECT id FROM hotel_destinations WHERE slug = 'da-lat' LIMIT 1);
SET @dest_sp = (SELECT id FROM hotel_destinations WHERE slug = 'sa-pa' LIMIT 1);
SET @dest_hl = (SELECT id FROM hotel_destinations WHERE slug = 'ha-long' LIMIT 1);

SET @pp_pq = COALESCE((SELECT id FROM partner_profiles WHERE user_id = @u_partner_pq LIMIT 1), 1);
SET @pp_dn = COALESCE((SELECT id FROM partner_profiles WHERE user_id = @u_partner_dn LIMIT 1), 1);
SET @pp_sp = COALESCE((SELECT id FROM partner_profiles WHERE user_id = @u_partner_sp LIMIT 1), 1);
SET @pp_nt = COALESCE((SELECT id FROM partner_profiles WHERE user_id = @u_partner_nt LIMIT 1), 1);
SET @pp_dl = COALESCE((SELECT id FROM partner_profiles WHERE user_id = @u_partner_dl LIMIT 1), 1);
SET @pp_hl = COALESCE((SELECT id FROM partner_profiles WHERE user_id = @u_partner_hl LIMIT 1), 1);

-- Thêm 9 khách sạn ở đủ 4 trạng thái: PENDING (Chờ xét duyệt), APPROVED (Đã phê duyệt), SUSPENDED (Yêu cầu bổ sung / NEEDS_REVISION), REJECTED (Đã từ chối)
INSERT INTO hotel_hotels (
    partner_profile_id, destination_id, name, slug, address,
    latitude, longitude, star_rating, description,
    check_in_time, check_out_time, distance_to_center_km, property_type,
    approval_status, reject_reason, active, avg_rating, review_count,
    created_at, updated_at
) VALUES
(@pp_pq, @dest_pq, 'Grand Ocean Luxury Resort & Villas Phú Quốc', 'grand-ocean-luxury-resort-phu-quoc', 'Bãi Trường, Xã Dương Tơ, TP. Phú Quốc, Tỉnh Kiên Giang', 10.1982000, 103.9631000, 5, 'Khu nghỉ dưỡng 5 sao ven biển Bãi Trường sở hữu 120 biệt thự hướng biển kiến trúc Indochine đương đại, hồ bơi vô cực tràn bờ và hệ thống An Wellness Spa.', '14:00', '12:00', 8.50, 'Resort nghỉ dưỡng 5 sao', 'PENDING', NULL, 1, 4.92, 128, NOW() - INTERVAL 2 DAY, NOW()),
(@pp_dn, @dest_dn, 'Danang Bay Sapphire Retreat & Spa', 'danang-bay-sapphire-retreat-spa', '115 Võ Nguyên Giáp, Quận Ngũ Hành Sơn, Đà Nẵng', 16.0389000, 108.2468000, 5, 'Khu nghỉ dưỡng ven biển Mỹ Khê với phong cách Scandinavian tối giản, hồ bơi vô cực tầng thượng ngắm trọn bán đảo Sơn Trà.', '14:00', '12:00', 3.20, 'Resort nghỉ dưỡng 5 sao', 'APPROVED', NULL, 1, 4.85, 342, NOW() - INTERVAL 45 DAY, NOW()),
(@pp_nt, @dest_nt, 'Vinpearl Luxury & Spa Nha Trang Bay', 'vinpearl-luxury-spa-nha-trang-bay', 'Đảo Hòn Tre, Phường Vĩnh Nguyên, TP. Nha Trang, Khánh Hòa', 12.2156000, 109.2412000, 5, 'Quần thể nghỉ dưỡng biệt lập trên đảo Hòn Tre với bãi biển riêng dài 800m, công viên giải trí và bến du thuyền quốc tế.', '14:00', '12:00', 5.00, 'Resort & Villas 5 sao', 'APPROVED', NULL, 1, 4.90, 510, NOW() - INTERVAL 60 DAY, NOW()),
(@pp_nt, @dest_nt, 'Ninh Van Heritage Cliff Eco-Resort', 'ninh-van-heritage-cliff-eco-resort', 'Bán đảo Vịnh Ninh Vân, Thị xã Ninh Hòa, Khánh Hòa', 12.3567000, 109.2810000, 5, 'Khu nghỉ dưỡng sinh thái biệt lập tựa lưng vào vách đá tự nhiên nhìn thẳng ra vịnh Ninh Vân, di chuyển bằng tàu cao tốc riêng.', '14:00', '12:00', 18.00, 'Eco Luxury Resort', 'PENDING', NULL, 1, 4.95, 64, NOW() - INTERVAL 1 DAY, NOW()),
(@pp_dl, @dest_dl, 'Dalat Edensee Pine Lake Resort & Spa', 'dalat-edensee-pine-lake-resort', 'Khu chức năng VII.2 Hồ Tuyền Lâm, Phường 4, TP. Đà Lạt, Lâm Đồng', 11.8942000, 108.4315000, 5, 'Làng biệt thự châu Âu cổ kính nằm ẩn mình giữa rừng thông xanh mát bên bờ hồ Tuyền Lâm thơ mộng.', '14:00', '12:00', 7.40, 'Resort đồi thông 5 sao', 'APPROVED', NULL, 1, 4.78, 215, NOW() - INTERVAL 35 DAY, NOW()),
(@pp_sp, @dest_sp, 'Fansipan Horizon Boutique Hotel Sa Pa', 'fansipan-horizon-boutique-hotel-sapa', '086 Đường Mường Hoa, Thị xã Sa Pa, Tỉnh Lào Cai', 22.3312000, 103.8489000, 4, 'Khách sạn boutique ngắm trọn thung lũng Mường Hoa và đỉnh Fansipan, được thiết kế kết hợp đá bản địa và gỗ thông tự nhiên.', '14:00', '12:00', 1.20, 'Boutique Hotel 4 sao', 'SUSPENDED', 'Yêu cầu bổ sung Biên bản nghiệm thu PCCC năm 2026 có đóng dấu mộc đỏ và cập nhật lại ảnh sảnh lễ tân độ phân giải cao.', 0, 4.45, 89, NOW() - INTERVAL 8 DAY, NOW()),
(@pp_dn, @dest_dn, 'Han River Dragon Bridge Boutique Hotel', 'han-river-dragon-bridge-boutique-hotel', '45 Trần Hưng Đạo, Quận Sơn Trà, Đà Nẵng', 16.0612000, 108.2310000, 4, 'Khách sạn 4 sao tọa lạc ngay bờ Đông sông Hàn, tầm nhìn trực diện Cầu Rồng phun lửa cuối tuần.', '14:00', '12:00', 0.80, 'Khách sạn 4 sao', 'PENDING', NULL, 1, 4.70, 95, NOW() - INTERVAL 3 DAY, NOW()),
(@pp_hl, @dest_hl, 'Ha Long Royal Marina Hotel & Suites', 'ha-long-royal-marina-hotel-suites', 'Khu đô thị Hùng Thắng, Phường Bãi Cháy, TP. Hạ Long, Quảng Ninh', 20.9541000, 107.0189000, 4, 'Khách sạn hướng vịnh Hạ Long cần bổ sung lại giấy chứng nhận đủ điều kiện An ninh trật tự và cập nhật tọa độ GPS.', '14:00', '12:00', 2.50, 'Khách sạn & Suites 4 sao', 'SUSPENDED', 'Yêu cầu bổ sung: Giấy chứng nhận An ninh trật tự bản scan bị mờ và thiếu chữ ký người đại diện pháp luật.', 0, 3.80, 42, NOW() - INTERVAL 12 DAY, NOW()),
(@pp_hl, @dest_hl, 'Halong Sunset Hostel & Homestay', 'halong-sunset-hostel-homestay', 'Ngõ 18 Đường Hạ Long, Phường Bãi Cháy, TP. Hạ Long, Quảng Ninh', 20.9510000, 107.0210000, 2, 'Cơ sở lưu trú homestay quy mô nhỏ 12 phòng đăng ký mở bán trên sàn MeGo.', '14:00', '12:00', 3.10, 'Homestay / Hostel', 'REJECTED', 'Từ chối phê duyệt: Giấy phép đăng ký kinh doanh hết hiệu lực, không có hồ sơ PCCC và sử dụng hình ảnh phòng nghỉ không đúng thực tế.', 0, 0.00, 0, NOW() - INTERVAL 15 DAY, NOW())
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    address = VALUES(address),
    star_rating = VALUES(star_rating),
    property_type = VALUES(property_type),
    approval_status = VALUES(approval_status),
    reject_reason = VALUES(reject_reason),
    active = VALUES(active),
    avg_rating = VALUES(avg_rating),
    review_count = VALUES(review_count),
    updated_at = NOW();

-- Lấy ID các khách sạn để nạp đầy đủ 7 Tab dữ liệu (Hình ảnh, Hạng phòng, Tiện nghi, Chính sách)
SET @h_pq = (SELECT id FROM hotel_hotels WHERE slug = 'grand-ocean-luxury-resort-phu-quoc' LIMIT 1);
SET @h_dn = (SELECT id FROM hotel_hotels WHERE slug = 'danang-bay-sapphire-retreat-spa' LIMIT 1);
SET @h_nt = (SELECT id FROM hotel_hotels WHERE slug = 'vinpearl-luxury-spa-nha-trang-bay' LIMIT 1);
SET @h_nv = (SELECT id FROM hotel_hotels WHERE slug = 'ninh-van-heritage-cliff-eco-resort' LIMIT 1);
SET @h_dl = (SELECT id FROM hotel_hotels WHERE slug = 'dalat-edensee-pine-lake-resort' LIMIT 1);
SET @h_sp = (SELECT id FROM hotel_hotels WHERE slug = 'fansipan-horizon-boutique-hotel-sapa' LIMIT 1);
SET @h_hr = (SELECT id FROM hotel_hotels WHERE slug = 'han-river-dragon-bridge-boutique-hotel' LIMIT 1);
SET @h_hl = (SELECT id FROM hotel_hotels WHERE slug = 'ha-long-royal-marina-hotel-suites' LIMIT 1);
SET @h_rj = (SELECT id FROM hotel_hotels WHERE slug = 'halong-sunset-hostel-homestay' LIMIT 1);

-- 3B. THƯ VIỆN HÌNH ẢNH KHÁCH SẠN (hotel_images - Đầy đủ 6 nhóm ảnh cho từng khách sạn)
DELETE FROM hotel_images WHERE hotel_id IN (@h_pq, @h_dn, @h_nt, @h_nv, @h_dl, @h_sp, @h_hr, @h_hl, @h_rj);

INSERT INTO hotel_images (hotel_id, url, caption, is_primary, sort_order, created_at, updated_at)
SELECT h.id, 'https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=1000&auto=format&fit=crop&q=80', 'Ảnh đại diện phối cảnh tổng thể khu nghỉ dưỡng', 1, 0, NOW(), NOW() FROM hotel_hotels h
UNION ALL
SELECT h.id, 'https://images.unsplash.com/photo-1566073771259-6a8506099945?w=1000&auto=format&fit=crop&q=80', 'Kiến trúc mặt tiền & Không gian bên ngoài khách sạn', 0, 1, NOW(), NOW() FROM hotel_hotels h
UNION ALL
SELECT h.id, 'https://images.unsplash.com/photo-1582719508461-905c673771fd?w=1000&auto=format&fit=crop&q=80', 'Sảnh lễ tân Grand Lobby & Khu vực đón tiếp', 0, 2, NOW(), NOW() FROM hotel_hotels h
UNION ALL
SELECT h.id, 'https://images.unsplash.com/photo-1590490360182-c33d57733427?w=1000&auto=format&fit=crop&q=80', 'Không gian nội thất phòng nghỉ Deluxe & Suite', 0, 3, NOW(), NOW() FROM hotel_hotels h
UNION ALL
SELECT h.id, 'https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?w=1000&auto=format&fit=crop&q=80', 'Nhà hàng ẩm thực Á - Âu & Quầy Buffet sáng', 0, 4, NOW(), NOW() FROM hotel_hotels h
UNION ALL
SELECT h.id, 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=1000&auto=format&fit=crop&q=80', 'Hồ bơi vô cực ngoài trời & Khu vực Wellness Spa', 0, 5, NOW(), NOW() FROM hotel_hotels h;

-- 3C. CHÍNH SÁCH KHÁCH SẠN (hotel_policies - Tab 5)
INSERT INTO hotel_policies (
    hotel_id, check_in_from, check_in_until, check_out_until,
    free_cancel_before_hours, cancellation_fee_percent,
    allow_pay_at_hotel, refundable, require_manual_cancel_approval,
    child_policy, pet_policy, other_rules, created_at, updated_at
)
SELECT
    h.id, '14:00:00', '23:30:00', '12:00:00',
    48, 50.00,
    b'1', b'1', b'0',
    'Miễn phí tối đa 02 trẻ em dưới 6 tuổi ngủ chung giường với bố mẹ. Trẻ từ 6–11 tuổi phụ thu ăn sáng 200.000đ/trẻ/đêm.',
    'Không cho phép mang theo thú cưng (chó, mèo, vật nuôi) vào khuôn viên khu nghỉ dưỡng.',
    'Khách nhận phòng chính phải từ đủ 18 tuổi trở lên, xuất trình CCCD/Hộ chiếu hợp lệ và đặt cọc 1.000.000đ/phòng khi làm thủ tục Check-in. Cấm hút thuốc trong phòng nghỉ.',
    NOW(), NOW()
FROM hotel_hotels h
ON DUPLICATE KEY UPDATE
    check_in_from = VALUES(check_in_from),
    check_out_until = VALUES(check_out_until),
    free_cancel_before_hours = VALUES(free_cancel_before_hours),
    child_policy = VALUES(child_policy),
    pet_policy = VALUES(pet_policy),
    other_rules = VALUES(other_rules),
    updated_at = NOW();

-- 3D. DANH MỤC TIỆN NGHI & DỊCH VỤ (hotel_catalog_amenities & hotel_hotel_amenities - Tab 4)
INSERT INTO hotel_catalog_amenities (name, category, icon, scope, created_at, updated_at) VALUES
('Wi-Fi tốc độ cao miễn phí', 'Tiện nghi chung', '📶', 'HOTEL', NOW(), NOW()),
('Bãi đỗ xe ô tô miễn phí', 'Tiện nghi chung', '🚗', 'HOTEL', NOW(), NOW()),
('Điều hòa trung tâm & Lọc không khí', 'Tiện nghi chung', '❄️', 'HOTEL', NOW(), NOW()),
('Nhà hàng Buffet Á - Âu', 'Ăn uống', '🍽️', 'HOTEL', NOW(), NOW()),
('Rooftop Sky Bar & Lounge', 'Ăn uống', '🍸', 'HOTEL', NOW(), NOW()),
('Hồ bơi vô cực ngoài trời', 'Giải trí', '🏊', 'HOTEL', NOW(), NOW()),
('Bãi biển riêng & Ghế tắm nắng', 'Giải trí', '🏖️', 'HOTEL', NOW(), NOW()),
('Phòng tập Gym & Fitness 24/7', 'Thể thao và sức khỏe', '🏋️', 'HOTEL', NOW(), NOW()),
('Trung tâm Wellness Spa & Massage', 'Thể thao và sức khỏe', '💆', 'HOTEL', NOW(), NOW()),
('Lễ tân & Bảo vệ trực 24/7', 'Dịch vụ lễ tân', '🛎️', 'HOTEL', NOW(), NOW()),
('Dịch vụ xe đưa đón sân bay', 'Tiện ích khác', '🚐', 'HOTEL', NOW(), NOW())
ON DUPLICATE KEY UPDATE
    category = VALUES(category),
    icon = VALUES(icon),
    updated_at = NOW();

INSERT IGNORE INTO hotel_hotel_amenities (hotel_id, amenity_id)
SELECT h.id, a.id
FROM hotel_hotels h
CROSS JOIN hotel_catalog_amenities a
WHERE a.scope = 'HOTEL';

-- 3E. CƠ CẤU HẠNG PHÒNG & QUỸ PHÒNG (inventory_room_types - Tab 1 & Tab 2)
DELETE FROM inventory_room_types WHERE hotel_id IN (@h_pq, @h_dn, @h_nt, @h_nv, @h_dl, @h_sp, @h_hr, @h_hl, @h_rj);

INSERT INTO inventory_room_types (
    hotel_id, name, bed_type, area_m2, max_adults, max_children,
    total_rooms, base_price, description, active, created_at, updated_at
)
SELECT h.id, 'Deluxe Ocean / Mountain View', '1 Giường King hoặc 2 Giường Twin', 38.00, 2, 1, 25, 1650000.00, 'Phòng tiêu chuẩn cao cấp có ban công riêng thoáng đãng.', b'1', NOW(), NOW() FROM hotel_hotels h
UNION ALL
SELECT h.id, 'Premier Panorama Suite', '1 Giường King cỡ lớn', 56.00, 2, 2, 15, 2850000.00, 'Phòng Suite rộng rãi có phòng khách tách biệt và bồn tắm nằm.', b'1', NOW(), NOW() FROM hotel_hotels h
UNION ALL
SELECT h.id, 'Executive Family Pool Villa (2BR)', '2 Giường King', 120.00, 4, 2, 8, 5400000.00, 'Biệt thự gia đình 2 phòng ngủ kèm hồ bơi riêng biệt.', b'1', NOW(), NOW() FROM hotel_hotels h;

-- =====================================================================================
-- 4. ĐƠN ĐẶT PHÒNG TOÀN SÀN (booking_bookings) - Phục vụ Admin Bookings, Finance & Dashboard
-- Số tiền vừa phải thực tế (650.000đ - 3.200.000đ), rải đều qua nhiều ngày (Hôm nay, hôm qua, 7 ngày, 1 tháng, 2 tháng)
-- Giúp người dùng khi đặt phòng thử nghiệm sẽ thấy số liệu thay đổi rõ ràng ngay lập tức!
-- =====================================================================================
SET @h_pq = COALESCE((SELECT id FROM hotel_hotels WHERE slug = 'grand-ocean-luxury-resort-phu-quoc' LIMIT 1), 1);
SET @h_dn = COALESCE((SELECT id FROM hotel_hotels WHERE slug = 'danang-bay-sapphire-retreat-spa' LIMIT 1), 2);
SET @h_nt = COALESCE((SELECT id FROM hotel_hotels WHERE slug = 'vinpearl-luxury-spa-nha-trang-bay' LIMIT 1), 3);
SET @h_dl = COALESCE((SELECT id FROM hotel_hotels WHERE slug = 'dalat-edensee-pine-lake-resort' LIMIT 1), 4);
SET @h_sp = COALESCE((SELECT id FROM hotel_hotels WHERE slug = 'fansipan-horizon-boutique-hotel-sapa' LIMIT 1), 5);
SET @h_hl = COALESCE((SELECT id FROM hotel_hotels WHERE slug = 'ha-long-royal-marina-hotel-suites' LIMIT 1), 6);

INSERT INTO booking_bookings (
    booking_code, user_id, hotel_id, hotel_name, hotel_address, hotel_image_url,
    room_type_id, room_name, status, payment_status, payment_method,
    check_in_date, check_out_date, number_of_nights, number_of_rooms, number_of_guests,
    price_per_night, taxes, discount, total, paid_amount,
    contact_name, contact_email, contact_phone, guest_name,
    pay_at_hotel, adults, children, channel, member_tier, voucher_code,
    cancellation_status, cancellation_reason, cancellation_refund, cancellation_penalty,
    cancellation_note, cancellation_requested_at, cancellation_decided_at,
    refund_reference, refund_completed_at, bank_name, account_no, account_name,
    version, created_at, updated_at
) VALUES
-- HÔM NAY (2 đơn: 1.250.000đ và 850.000đ => Tổng hôm nay: 2.100.000đ. Khi đặt mua 1 đơn mới sẽ thấy tăng rõ rệt)
('MEGO-2026-90101', @u_cust_vip, CAST(@h_pq AS CHAR), 'Grand Ocean Luxury Resort & Villas Phú Quốc', 'Bãi Trường, Phú Quốc, Kiên Giang', 'https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=600', 'rt-101', 'Deluxe Ocean View', 'CONFIRMED', 'PAID', 'VNPay QR Gateway', CURDATE() + INTERVAL 2 DAY, CURDATE() + INTERVAL 3 DAY, 1, 1, 2, 1150000.00, 100000.00, 0.00, 1250000.00, 1250000.00, 'Phạm Nhật Minh', 'customer.vip@mego.vn', '0912888999', 'Phạm Nhật Minh', 0, 2, 0, 'MEGO_WEB', 'Platinum', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 2 HOUR, NOW()),
('MEGO-2026-90102', @u_cust_silver, CAST(@h_sp AS CHAR), 'Fansipan Horizon Boutique Hotel Sa Pa', '086 Mường Hoa, Sa Pa, Lào Cai', 'https://images.unsplash.com/photo-1590490360182-c33d57733427?w=600', 'rt-105', 'Cloud Valley Balcony Deluxe', 'CONFIRMED', 'PAID', 'MoMo Wallet', CURDATE() + INTERVAL 3 DAY, CURDATE() + INTERVAL 4 DAY, 1, 1, 2, 800000.00, 50000.00, 0.00, 850000.00, 850000.00, 'Bùi Anh Tuấn', 'customer.silver@mego.vn', '0933445566', 'Bùi Anh Tuấn', 0, 2, 0, 'MEGO_APP', 'Silver', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 5 HOUR, NOW()),

-- HÔM QUA (1 NGÀY TRƯỚC - 2 đơn: 1.650.000đ và 950.000đ)
('MEGO-2026-90103', @u_cust_gold, CAST(@h_dn AS CHAR), 'Danang Bay Sapphire Retreat & Spa', '115 Võ Nguyên Giáp, Ngũ Hành Sơn, Đà Nẵng', 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=600', 'rt-102', 'Premier Panorama Suite', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 1 DAY, CURDATE() + INTERVAL 1 DAY, 2, 1, 2, 800000.00, 150000.00, 100000.00, 1650000.00, 1650000.00, 'Đỗ Ngọc Lan Anh', 'customer.gold@mego.vn', '0988776655', 'Đỗ Ngọc Lan Anh', 0, 2, 0, 'MEGO_WEB', 'Gold', 'STAYCATION100K', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 1 DAY, NOW()),
('MEGO-2026-90104', @u_cust_vip, CAST(@h_dl AS CHAR), 'Dalat Edensee Pine Lake Resort & Spa', 'Hồ Tuyền Lâm, Phường 4, TP. Đà Lạt', 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=600', 'rt-104', 'Mimosa Lake View Junior Suite', 'CONFIRMED', 'PENDING', 'Thanh toán tại khách sạn', CURDATE() + INTERVAL 4 DAY, CURDATE() + INTERVAL 5 DAY, 1, 1, 2, 900000.00, 50000.00, 0.00, 950000.00, 0.00, 'Phạm Nhật Minh', 'customer.vip@mego.vn', '0912888999', 'Phạm Nhật Minh', 1, 2, 0, 'MEGO_WEB', 'Platinum', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 28 HOUR, NOW()),

-- 2 NGÀY TRƯỚC (2 đơn: 2.150.000đ và 780.000đ)
('MEGO-2026-90105', @u_cust_silver, CAST(@h_nt AS CHAR), 'Vinpearl Luxury & Spa Nha Trang Bay', 'Đảo Hòn Tre, TP. Nha Trang, Khánh Hòa', 'https://images.unsplash.com/photo-1566073771259-6a8506099945?w=600', 'rt-103', 'Grand Beachfront Villa', 'COMPLETED', 'PAID', 'Stripe International Card', CURDATE() - INTERVAL 2 DAY, CURDATE(), 2, 1, 2, 1000000.00, 200000.00, 50000.00, 2150000.00, 2150000.00, 'Bùi Anh Tuấn', 'customer.silver@mego.vn', '0933445566', 'Bùi Anh Tuấn', 0, 2, 0, 'MEGO_WEB', 'Silver', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 2 DAY, NOW()),
('MEGO-2026-90106', @u_cust_gold, CAST(@h_hl AS CHAR), 'Ha Long Royal Marina Hotel & Suites', 'Phường Bãi Cháy, TP. Hạ Long, Quảng Ninh', 'https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?w=600', 'rt-109', 'Bay View Twin Deluxe', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 2 DAY, CURDATE() - INTERVAL 1 DAY, 1, 1, 2, 750000.00, 30000.00, 0.00, 780000.00, 780000.00, 'Đỗ Ngọc Lan Anh', 'customer.gold@mego.vn', '0988776655', 'Đỗ Ngọc Lan Anh', 0, 2, 0, 'MEGO_APP', 'Gold', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 52 HOUR, NOW()),

-- 3 NGÀY TRƯỚC (2 đơn: 1.850.000đ và 680.000đ - Đơn MEGO-2026-90108 đang chờ Admin MeGo hoàn tiền)
('MEGO-2026-90107', @u_cust_vip, CAST(@h_dn AS CHAR), 'Danang Bay Sapphire Retreat & Spa', '115 Võ Nguyên Giáp, Ngũ Hành Sơn, Đà Nẵng', 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=600', 'rt-107', 'Premier Family Connecting Room', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 3 DAY, CURDATE() - INTERVAL 1 DAY, 2, 1, 4, 900000.00, 150000.00, 100000.00, 1850000.00, 1850000.00, 'Hoàng Thế Vinh', 'customer.spam@mego.vn', '0919001122', 'Hoàng Thế Vinh', 0, 2, 2, 'MEGO_WEB', 'Silver', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 3 DAY, NOW()),
('MEGO-2026-90108', @u_cust_silver, CAST(@h_sp AS CHAR), 'Fansipan Horizon Boutique Hotel Sa Pa', '086 Mường Hoa, Sa Pa, Lào Cai', 'https://images.unsplash.com/photo-1590490360182-c33d57733427?w=600', 'rt-105', 'Cloud Valley Balcony Deluxe', 'CANCELLED', 'REFUNDING', 'VNPay QR Gateway', CURDATE() - INTERVAL 3 DAY, CURDATE() - INTERVAL 2 DAY, 1, 1, 2, 650000.00, 30000.00, 0.00, 680000.00, 680000.00, 'Bùi Anh Tuấn', 'customer.silver@mego.vn', '0933445566', 'Bùi Anh Tuấn', 0, 2, 0, 'MEGO_WEB', 'Silver', NULL, 'APPROVED', 'Khách hủy trước 48h theo chính sách miễn phí hủy', 680000.00, 0.00, 'Khách sạn xác nhận đồng ý hoàn 100%', NOW() - INTERVAL 20 HOUR, NOW() - INTERVAL 18 HOUR, NULL, NULL, 'Techcombank', '190367890123', 'BUI ANH TUAN', 0, NOW() - INTERVAL 76 HOUR, NOW()),

-- 5 NGÀY TRƯỚC (2 đơn: 2.450.000đ và 1.150.000đ)
('MEGO-2026-90109', @u_cust_gold, CAST(@h_pq AS CHAR), 'Grand Ocean Luxury Resort & Villas Phú Quốc', 'Bãi Trường, Phú Quốc, Kiên Giang', 'https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=600', 'rt-106', 'Ocean Sunset Honeymoon Bungalow', 'COMPLETED', 'PAID', 'Stripe International Card', CURDATE() - INTERVAL 5 DAY, CURDATE() - INTERVAL 3 DAY, 2, 1, 2, 1200000.00, 150000.00, 100000.00, 2450000.00, 2450000.00, 'Đỗ Ngọc Lan Anh', 'customer.gold@mego.vn', '0988776655', 'Đỗ Ngọc Lan Anh', 0, 2, 0, 'MEGO_APP', 'Gold', 'FLASHWEEKEND', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 5 DAY, NOW()),
('MEGO-2026-90110', @u_cust_vip, CAST(@h_dl AS CHAR), 'Dalat Edensee Pine Lake Resort & Spa', 'Hồ Tuyền Lâm, Phường 4, TP. Đà Lạt', 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=600', 'rt-110', 'Pine Forest Honeymoon Chalet', 'COMPLETED', 'PAID', 'Stripe International Card', CURDATE() - INTERVAL 5 DAY, CURDATE() - INTERVAL 4 DAY, 1, 1, 2, 1100000.00, 50000.00, 0.00, 1150000.00, 1150000.00, 'Phạm Nhật Minh', 'customer.vip@mego.vn', '0912888999', 'Phạm Nhật Minh', 0, 2, 0, 'MEGO_WEB', 'Platinum', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 5 DAY, NOW()),

-- 7 NGÀY TRƯỚC (2 đơn: 1.750.000đ và 890.000đ - Đơn MEGO-2026-90112 đã hoàn tiền thành công)
('MEGO-2026-90111', @u_cust_silver, CAST(@h_nt AS CHAR), 'Vinpearl Luxury & Spa Nha Trang Bay', 'Đảo Hòn Tre, TP. Nha Trang, Khánh Hòa', 'https://images.unsplash.com/photo-1566073771259-6a8506099945?w=600', 'rt-108', 'Royal Ocean View Pool Suite', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 7 DAY, CURDATE() - INTERVAL 5 DAY, 2, 1, 2, 850000.00, 100000.00, 50000.00, 1750000.00, 1750000.00, 'Lê Minh Tuấn', 'customer.silver@mego.vn', '0933445566', 'Lê Minh Tuấn', 0, 2, 0, 'MEGO_WEB', 'Gold', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 7 DAY, NOW()),
('MEGO-2026-90112', @u_cust_gold, CAST(@h_hl AS CHAR), 'Ha Long Royal Marina Hotel & Suites', 'Phường Bãi Cháy, TP. Hạ Long, Quảng Ninh', 'https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?w=600', 'rt-109', 'Bay View Twin Deluxe', 'CANCELLED', 'REFUNDED', 'VNPay QR Gateway', CURDATE() - INTERVAL 7 DAY, CURDATE() - INTERVAL 6 DAY, 1, 1, 2, 850000.00, 40000.00, 0.00, 890000.00, 890000.00, 'Đỗ Ngọc Lan Anh', 'customer.gold@mego.vn', '0988776655', 'Đỗ Ngọc Lan Anh', 0, 2, 0, 'MEGO_WEB', 'Gold', NULL, 'APPROVED', 'Khách sạn báo lỗi Overbooking, đã hoàn tiền 100%', 890000.00, 0.00, 'Đồng ý hoàn tiền toàn bộ', NOW() - INTERVAL 7 DAY, NOW() - INTERVAL 7 DAY, 'VNPAY-REF-2026111801', NOW() - INTERVAL 6 DAY, 'Vietcombank', '0041000987654', 'DO NGOC LAN ANH', 0, NOW() - INTERVAL 7 DAY, NOW()),

-- 10 NGÀY TRƯỚC (2 đơn: 2.100.000đ và 1.350.000đ)
('MEGO-2026-90113', @u_cust_vip, CAST(@h_pq AS CHAR), 'Grand Ocean Luxury Resort & Villas Phú Quốc', 'Bãi Trường, Phú Quốc, Kiên Giang', 'https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=600', 'rt-101', 'Deluxe Ocean View', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 10 DAY, CURDATE() - INTERVAL 8 DAY, 2, 1, 2, 1000000.00, 150000.00, 50000.00, 2100000.00, 2100000.00, 'Phạm Nhật Minh', 'customer.vip@mego.vn', '0912888999', 'Phạm Nhật Minh', 0, 2, 0, 'MEGO_WEB', 'Platinum', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 10 DAY, NOW()),
('MEGO-2026-90114', @u_cust_silver, CAST(@h_dn AS CHAR), 'Danang Bay Sapphire Retreat & Spa', '115 Võ Nguyên Giáp, Ngũ Hành Sơn, Đà Nẵng', 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=600', 'rt-102', 'Executive Panorama Suite', 'COMPLETED', 'PAID', 'MoMo Wallet', CURDATE() - INTERVAL 10 DAY, CURDATE() - INTERVAL 9 DAY, 1, 1, 2, 1250000.00, 100000.00, 0.00, 1350000.00, 1350000.00, 'Bùi Anh Tuấn', 'customer.silver@mego.vn', '0933445566', 'Bùi Anh Tuấn', 0, 2, 0, 'MEGO_APP', 'Silver', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 10 DAY, NOW()),

-- 15 NGÀY TRƯỚC (2 đơn: 1.550.000đ và 920.000đ)
('MEGO-2026-90115', @u_cust_gold, CAST(@h_dl AS CHAR), 'Dalat Edensee Pine Lake Resort & Spa', 'Hồ Tuyền Lâm, Phường 4, TP. Đà Lạt', 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=600', 'rt-104', 'Mimosa Lake View Junior Suite', 'COMPLETED', 'PAID', 'Stripe International Card', CURDATE() - INTERVAL 15 DAY, CURDATE() - INTERVAL 13 DAY, 2, 1, 2, 750000.00, 100000.00, 50000.00, 1550000.00, 1550000.00, 'Đỗ Ngọc Lan Anh', 'customer.gold@mego.vn', '0988776655', 'Đỗ Ngọc Lan Anh', 0, 2, 0, 'MEGO_WEB', 'Gold', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 15 DAY, NOW()),
('MEGO-2026-90116', @u_cust_silver, CAST(@h_sp AS CHAR), 'Fansipan Horizon Boutique Hotel Sa Pa', '086 Mường Hoa, Sa Pa, Lào Cai', 'https://images.unsplash.com/photo-1590490360182-c33d57733427?w=600', 'rt-105', 'Cloud Valley Balcony Deluxe', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 15 DAY, CURDATE() - INTERVAL 14 DAY, 1, 1, 2, 850000.00, 70000.00, 0.00, 920000.00, 920000.00, 'Bùi Anh Tuấn', 'customer.silver@mego.vn', '0933445566', 'Bùi Anh Tuấn', 0, 2, 0, 'MEGO_WEB', 'Silver', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 15 DAY, NOW()),

-- 25 NGÀY TRƯỚC (2 đơn: 2.850.000đ và 1.450.000đ)
('MEGO-2026-90117', @u_cust_vip, CAST(@h_nt AS CHAR), 'Vinpearl Luxury & Spa Nha Trang Bay', 'Đảo Hòn Tre, TP. Nha Trang, Khánh Hòa', 'https://images.unsplash.com/photo-1566073771259-6a8506099945?w=600', 'rt-103', 'Grand Beachfront Villa', 'COMPLETED', 'PAID', 'Stripe International Card', CURDATE() - INTERVAL 25 DAY, CURDATE() - INTERVAL 22 DAY, 3, 1, 2, 900000.00, 200000.00, 50000.00, 2850000.00, 2850000.00, 'Phạm Nhật Minh', 'customer.vip@mego.vn', '0912888999', 'Phạm Nhật Minh', 0, 2, 0, 'MEGO_WEB', 'Platinum', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 25 DAY, NOW()),
('MEGO-2026-90118', @u_cust_gold, CAST(@h_pq AS CHAR), 'Grand Ocean Luxury Resort & Villas Phú Quốc', 'Bãi Trường, Phú Quốc, Kiên Giang', 'https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=600', 'rt-101', 'Deluxe Ocean View', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 25 DAY, CURDATE() - INTERVAL 24 DAY, 1, 1, 2, 1350000.00, 100000.00, 0.00, 1450000.00, 1450000.00, 'Đỗ Ngọc Lan Anh', 'customer.gold@mego.vn', '0988776655', 'Đỗ Ngọc Lan Anh', 0, 2, 0, 'MEGO_APP', 'Gold', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 25 DAY, NOW()),

-- 40 NGÀY TRƯỚC (THÁNG TRƯỚC - 2 đơn: 2.200.000đ và 1.100.000đ)
('MEGO-2026-90119', @u_cust_silver, CAST(@h_dn AS CHAR), 'Danang Bay Sapphire Retreat & Spa', '115 Võ Nguyên Giáp, Ngũ Hành Sơn, Đà Nẵng', 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=600', 'rt-102', 'Executive Panorama Suite', 'COMPLETED', 'PAID', 'VNPay QR Gateway', CURDATE() - INTERVAL 40 DAY, CURDATE() - INTERVAL 38 DAY, 2, 1, 2, 1050000.00, 150000.00, 50000.00, 2200000.00, 2200000.00, 'Bùi Anh Tuấn', 'customer.silver@mego.vn', '0933445566', 'Bùi Anh Tuấn', 0, 2, 0, 'MEGO_WEB', 'Silver', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 40 DAY, NOW()),
('MEGO-2026-90120', @u_cust_vip, CAST(@h_hl AS CHAR), 'Ha Long Royal Marina Hotel & Suites', 'Phường Bãi Cháy, TP. Hạ Long, Quảng Ninh', 'https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?w=600', 'rt-109', 'Bay View Twin Deluxe', 'COMPLETED', 'PAID', 'Stripe International Card', CURDATE() - INTERVAL 40 DAY, CURDATE() - INTERVAL 39 DAY, 1, 1, 2, 1000000.00, 100000.00, 0.00, 1100000.00, 1100000.00, 'Phạm Nhật Minh', 'customer.vip@mego.vn', '0912888999', 'Phạm Nhật Minh', 0, 2, 0, 'MEGO_WEB', 'Platinum', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NOW() - INTERVAL 40 DAY, NOW()),

-- ĐƠN MẪU HOÀN TIỀN 1: Đang chờ MeGo hoàn tiền một phần (Đã trả 1.850.000đ, phạt 500.000đ, cần hoàn 1.350.000đ)
('MEGO-2026-90121', @u_cust_vip, CAST(@h_pq AS CHAR), 'Grand Ocean Luxury Resort & Villas Phú Quốc', 'Bãi Trường, Phú Quốc, Kiên Giang', 'https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=600', 'rt-101', 'Deluxe Ocean View', 'CANCELLED', 'REFUNDING', 'VNPay QR Gateway', CURDATE() + INTERVAL 5 DAY, CURDATE() + INTERVAL 7 DAY, 2, 1, 2, 900000.00, 100000.00, 50000.00, 1850000.00, 1850000.00, 'Phạm Nhật Minh', 'customer.vip@mego.vn', '0912888999', 'Phạm Nhật Minh', 0, 2, 0, 'MEGO_WEB', 'Platinum', NULL, 'APPROVED', 'Trùng lịch công tác đột xuất của công ty', 1350000.00, 500000.00, 'Khách hủy trễ 1 ngày, áp dụng thu phí phạt 500.000đ, đồng ý hoàn 1.350.000đ', NOW() - INTERVAL 6 HOUR, NOW() - INTERVAL 4 HOUR, NULL, NULL, 'Vietcombank', '1012888999', 'PHAM NHAT MINH', 0, NOW() - INTERVAL 1 DAY, NOW()),

-- ĐƠN MẪU HOÀN TIỀN 2: Đang chờ Khách sạn duyệt yêu cầu hủy (Đã trả 1.250.000đ, khách yêu cầu hủy và nhập STK)
('MEGO-2026-90122', @u_cust_gold, CAST(@h_dn AS CHAR), 'Danang Bay Sapphire Retreat & Spa', '115 Võ Nguyên Giáp, Ngũ Hành Sơn, Đà Nẵng', 'https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=600', 'rt-102', 'Premier Panorama Suite', 'CONFIRMED', 'PAID', 'MoMo Wallet', CURDATE() + INTERVAL 4 DAY, CURDATE() + INTERVAL 5 DAY, 1, 1, 2, 1150000.00, 100000.00, 0.00, 1250000.00, 1250000.00, 'Đỗ Ngọc Lan Anh', 'customer.gold@mego.vn', '0988776655', 'Đỗ Ngọc Lan Anh', 0, 2, 0, 'MEGO_APP', 'Gold', NULL, 'PENDING', 'Gia đình có việc bận đột xuất cần dời lịch', NULL, NULL, NULL, NOW() - INTERVAL 2 HOUR, NULL, NULL, NULL, 'MBBank', '888809887766', 'DO NGOC LAN ANH', 0, NOW() - INTERVAL 8 HOUR, NOW())
ON DUPLICATE KEY UPDATE
    hotel_name = VALUES(hotel_name),
    hotel_address = VALUES(hotel_address),
    contact_name = VALUES(contact_name),
    guest_name = VALUES(guest_name),
    status = VALUES(status),
    payment_status = VALUES(payment_status),
    cancellation_status = VALUES(cancellation_status),
    cancellation_reason = VALUES(cancellation_reason),
    cancellation_refund = VALUES(cancellation_refund),
    cancellation_penalty = VALUES(cancellation_penalty),
    cancellation_note = VALUES(cancellation_note),
    cancellation_requested_at = VALUES(cancellation_requested_at),
    cancellation_decided_at = VALUES(cancellation_decided_at),
    refund_reference = VALUES(refund_reference),
    refund_completed_at = VALUES(refund_completed_at),
    bank_name = VALUES(bank_name),
    account_no = VALUES(account_no),
    account_name = VALUES(account_name),
    total = VALUES(total),
    paid_amount = VALUES(paid_amount),
    updated_at = NOW();

-- =====================================================================================
-- 4B. LỆNH RÚT TIỀN & ĐỐI SOÁT PAYOUT ĐỐI TÁC (payment_payouts - Phục vụ /admin/finance)
-- =====================================================================================
INSERT INTO payment_payouts (
    code, partner_profile_id, amount, status,
    requested_at, processed_at,
    bank_name, bank_account_masked, account_holder,
    note, reference_code, reject_reason,
    created_at, updated_at
) VALUES
('PO-2026-8801', @pp_pq, 2450000.00, 'PENDING', NOW() - INTERVAL 1 DAY, NULL, 'Vietcombank - CN Phú Quốc', '0071000989999', 'CTY TNHH DAU TU VA DU LICH BIEN XANH PHU QUOC', 'Rút doanh thu đối soát kỳ W4/11', NULL, NULL, NOW() - INTERVAL 1 DAY, NOW()),
('PO-2026-8802', @pp_dn, 1820000.00, 'APPROVED', NOW() - INTERVAL 2 DAY, NULL, 'Techcombank - CN Đà Nẵng', '19034827165012', 'CTY CP DICH VU DU LICH SONG HAN', 'Đã duyệt đối soát, chờ kế toán chuyển khoản', NULL, NULL, NOW() - INTERVAL 2 DAY, NOW()),
('PO-2026-8803', @pp_nt, 1650000.00, 'PENDING', NOW() - INTERVAL 6 HOUR, NULL, 'MBBank - CN Nha Trang', '02345678901', 'CTY TNHH MTV KHACH SAN BIEN HOANG GIA', 'Đề nghị thanh toán công nợ đặt phòng tuần này', NULL, NULL, NOW() - INTERVAL 6 HOUR, NOW()),
('PO-2026-8804', @pp_dl, 980000.00, 'PAID', NOW() - INTERVAL 7 DAY, NOW() - INTERVAL 5 DAY, 'ACB - CN Lâm Đồng', '889911223344', 'CTY CP NGHI DUONG RUNG THONG DA LAT', 'Tất toán kỳ trước', 'FT26310998877', NULL, NOW() - INTERVAL 7 DAY, NOW()),
('PO-2026-8805', @pp_hl, 750000.00, 'REJECTED', NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 3 DAY, 'BIDV - CN Quảng Ninh', '4401000889900', 'CTY TNHH DU THUYEN VA KS VINH HA LONG', 'Yêu cầu rút tiền khi đang có tranh chấp', NULL, 'Tài khoản đối tác đang bị tạm khóa để giải quyết khiếu nại hoàn tiền cho khách.', NOW() - INTERVAL 4 DAY, NOW())
ON DUPLICATE KEY UPDATE
    amount = VALUES(amount),
    status = VALUES(status),
    note = VALUES(note),
    reference_code = VALUES(reference_code),
    reject_reason = VALUES(reject_reason),
    updated_at = NOW();

-- =====================================================================================
-- 5. CHIẾN DỊCH KHUYẾN MÃI TOÀN SÀN (promotion_vouchers - scope = 'PLATFORM')
-- =====================================================================================
DELETE FROM promotion_vouchers WHERE scope = 'PLATFORM' AND code IN ('MEGOTET2027', 'SUMMERSUN15', 'LUXURYRESORT500K', 'NEWMEMBER100K');

INSERT INTO promotion_vouchers (
    hotel_id, scope, name, code, type, discount_value, max_discount,
    min_nights, min_order_amount, start_date, end_date,
    usage_limit, used_count, active, created_at, updated_at
) VALUES
(NULL, 'PLATFORM', 'Đại Tiệc Du Lịch Tết Đinh Mùi 2027', 'MEGOTET2027', 'PERCENT', 25.00, 1500000.00, 2, 3500000.00, CURDATE() - INTERVAL 5 DAY, CURDATE() + INTERVAL 60 DAY, 5000, 3420, 1, NOW() - INTERVAL 5 DAY, NOW()),
(NULL, 'PLATFORM', 'Ưu Đãi Nghỉ Dưỡng Biển Đà Nẵng - Phú Quốc', 'SUMMERSUN15', 'PERCENT', 15.00, 800000.00, 1, 2000000.00, CURDATE() - INTERVAL 15 DAY, CURDATE() + INTERVAL 45 DAY, 3000, 2810, 1, NOW() - INTERVAL 15 DAY, NOW()),
(NULL, 'PLATFORM', 'Trợ Giá Trực Tiếp 500K Cho Resort 5 Sao', 'LUXURYRESORT500K', 'FIXED_AMOUNT', 500000.00, 500000.00, 2, 4500000.00, CURDATE() - INTERVAL 10 DAY, CURDATE() + INTERVAL 30 DAY, 1500, 890, 1, NOW() - INTERVAL 10 DAY, NOW()),
(NULL, 'PLATFORM', 'Quà Tặng Bạn Mới Đặt Phòng Lần Đầu', 'NEWMEMBER100K', 'FIXED_AMOUNT', 100000.00, 100000.00, 1, 600000.00, CURDATE() - INTERVAL 30 DAY, CURDATE() + INTERVAL 90 DAY, 10000, 4120, 0, NOW() - INTERVAL 30 DAY, NOW());

-- =====================================================================================
-- 6. ĐÁNH GIÁ BỊ BÁO CÁO VI PHẠM (review_reviews - status = 'REPORTED' / 'HIDDEN' / 'VISIBLE')
-- =====================================================================================
DELETE FROM review_reviews WHERE booking_code IN (
    'MEGO-2026-90101', 'MEGO-2026-90102', 'MEGO-2026-90103', 'MEGO-2026-90104',
    'MEGO-2026-90105', 'MEGO-2026-90106', 'MEGO-2026-90107', 'MEGO-2026-90108',
    'MEGO-2026-90109', 'MEGO-2026-90110', 'MEGO-2026-90111', 'MEGO-2026-90112',
    'MEGO-2026-90121', 'MEGO-2026-90122'
);

INSERT INTO review_reviews (
    hotel_id, booking_id, booking_code, room_type_id, room_type_name,
    guest_name, member_tier, travel_type, stay_from, stay_to,
    rating, criteria_cleanliness, criteria_service, criteria_amenities, criteria_location, criteria_value,
    title, content, language, status,
    reply_content, replied_at, replied_by,
    report_reason, report_note, reported_at,
    created_at, updated_at
) VALUES
(@h_dn, 1, 'MEGO-2026-90107', 102, 'Premier Family Connecting Room', 'Hoàng Thế Vinh', 'Silver', 'COUPLE', CURDATE() - INTERVAL 15 DAY, CURDATE() - INTERVAL 12 DAY, 1, 1, 1, 2, 3, 1, 'Danang Bay Sapphire Retreat & Spa - Đánh giá có dấu hiệu trả đũa', 'Khách sạn làm ăn chộp giật! Trả phòng trễ có 4 tiếng đồng hồ mà lễ tân dám đòi thu phụ phí 50%. Khuyên mọi người đừng bao giờ đặt ở đây mà hãy qua khách sạn ABC bên cạnh giá rẻ hơn một nửa, liên hệ số 0999888777 để đặt trực tiếp!', 'vi', 'REPORTED', 'Khách hàng tự ý trả phòng lúc 16:30 (trễ 4.5 tiếng so với quy định 12:00). Lễ tân đã giải thích nhẹ nhàng và hỗ trợ giảm 50% phí late check-out nhưng khách lớn tiếng đe dọa đánh giá 1 sao.', NOW() - INTERVAL 1 DAY, 'Trần Mai Phương (Tổng Quản lý)', 'OFFENSIVE', 'Bình luận chứa ngôn từ xúc phạm, số điện thoại cá nhân và điều hướng khách sang đối thủ cạnh tranh.', NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 2 DAY, NOW()),
(@h_sp, 2, 'MEGO-2026-90108', 105, 'Cloud Valley Balcony Deluxe', 'Nguyễn Văn Hùng', 'Bronze', 'FRIENDS', CURDATE() - INTERVAL 10 DAY, CURDATE() - INTERVAL 8 DAY, 1, 1, 1, 1, 1, 1, 'Fansipan Horizon Boutique Hotel Sa Pa - Đánh giá ảo chưa từng lưu trú', 'Phòng ốc bẩn thỉu, hôi hám, nhân viên thái độ lồi lõm coi thường khách hàng, đồ ăn sáng toàn đồ ôi thiu không nuốt nổi!', 'vi', 'REPORTED', 'Đơn đặt phòng MEGO-2026-90108 của khách này đã hủy trước ngày nhận phòng 3 ngày, khách chưa từng đặt chân đến khách sạn nhưng lại viết bài bôi nhọ sai sự thật.', NOW() - INTERVAL 6 HOUR, 'Phạm Thu Ngân (Đại diện Khách sạn)', 'NOT_A_GUEST', 'Khách đã hủy đơn trước khi check-in nhưng cố tình spam đánh giá 1 sao sai sự thật.', NOW() - INTERVAL 5 HOUR, NOW() - INTERVAL 1 DAY, NOW()),
(@h_nt, 3, 'MEGO-2026-90111', 108, 'Royal Ocean View Pool Suite', 'Lê Minh Tuấn', 'Gold', 'FAMILY', CURDATE() - INTERVAL 10 DAY, CURDATE() - INTERVAL 6 DAY, 2, 3, 2, 2, 5, 2, 'Vinpearl Luxury & Spa Nha Trang Bay - Chứa thông tin nhạy cảm', 'Cảnh biển thì đẹp nhưng chờ tàu cao tốc qua đảo mất 20 phút. Ai muốn mua vé cáp treo giá rẻ lách cổng thì nhắn Zalo số 0918776655 để lấy vé lậu ngoài cảng nhé!', 'vi', 'REPORTED', 'Khách hàng chia sẻ hình thức mua vé lậu không chính thống trong phần đánh giá công khai, vi phạm quy định an toàn du lịch.', NOW() - INTERVAL 3 HOUR, 'Ban Quản Lý Vinpearl Nha Trang', 'SPAM', 'Chia sẻ dịch vụ cò vé trái phép và lôi kéo giao dịch ngoài luồng qua Zalo.', NOW() - INTERVAL 2 HOUR, NOW() - INTERVAL 12 HOUR, NOW()),
(@h_hl, 4, 'MEGO-2026-90112', 109, 'Bay View Twin Deluxe', 'Đỗ Ngọc Lan Anh', 'Gold', 'COUPLE', CURDATE() - INTERVAL 4 DAY, CURDATE() - INTERVAL 2 DAY, 2, 3, 1, 3, 4, 2, 'Ha Long Royal Marina Hotel & Suites - Phản ánh dịch vụ thực tế', 'Khách sạn tự ý báo hết phòng dù tôi đã thanh toán qua VNPay từ tuần trước, làm gia đình tôi phải vất vả tìm khách sạn khác giữa đêm.', 'vi', 'VISIBLE', 'Chúng tôi thành thật xin lỗi quý khách vì sự cố đồng bộ kho phòng (Overbooking) trong dịp cao điểm.', NOW() - INTERVAL 2 DAY, 'Trương Văn Phát', 'OTHER', 'Đối tác yêu cầu ẩn nhưng qua đối soát đây là phản ánh hoàn toàn đúng sự thật của khách hàng.', NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 3 DAY, NOW()),
(@h_dl, 5, 'MEGO-2026-90104', 104, 'Mimosa Lake View Junior Suite', 'Phạm Nhật Minh', 'Platinum', 'COUPLE', CURDATE() - INTERVAL 2 DAY, CURDATE() - INTERVAL 1 DAY, 1, 2, 1, 3, 4, 1, 'Dalat Edensee Pine Lake Resort - Tranh chấp quy định nội bộ', 'Khu resort bẫy khách! Đi xe taxi công nghệ vào thì bị bảo vệ chặn ở cổng số 1 bắt đi bộ vác 4 vali nặng lên dốc dốc núi, hỏi lễ tân thì thách thức!', 'vi', 'REPORTED', 'Quy định khu nghỉ dưỡng chỉ xe điện nội bộ được lên sảnh chính để đảm bảo an ninh. Thời điểm khách đến xe điện đang sạc pin nên phát sinh bức xúc.', NOW() - INTERVAL 4 HOUR, 'Nguyễn Thanh Tùng (Quản lý sảnh)', 'OTHER', 'Khách phản ánh gay gắt do hiểu lầm quy định an ninh nội khu nghỉ dưỡng.', NOW() - INTERVAL 4 HOUR, NOW() - INTERVAL 1 DAY, NOW());

-- =====================================================================================
-- 7. VAI TRÒ & PHÂN QUYỀN HỆ THỐNG RBAC (admin_roles & admin_role_permissions)
-- =====================================================================================
INSERT INTO admin_roles (
    code, name, access_level, description, user_count, is_active, is_system_root, created_at, updated_at
) VALUES
('SUPER_ADMIN', 'Super Admin', 'Root L4', 'Nắm toàn bộ đặc quyền cao nhất, quản trị cụm máy chủ, tài chính, đối soát và phân quyền hệ thống.', 6, 1, 1, NOW(), NOW()),
('CONTENT_MOD', 'Content Moderator (Kiểm duyệt nội dung)', 'Vận hành nội dung', 'Chuyên trách kiểm duyệt đánh giá bị báo cáo, hình ảnh phòng 4K và tiêu chuẩn mô tả khách sạn.', 14, 1, 0, NOW(), NOW()),
('FINANCE_ADMIN', 'Finance Admin (Kế toán & Đối soát)', 'Tài chính & Đối soát', 'Quản lý dòng tiền GMV toàn sàn, đối soát công nợ đối tác và ký duyệt lệnh chi trả Payout định kỳ.', 8, 1, 0, NOW(), NOW()),
('CUSTOMER_SUPPORT', 'Customer Support (Chăm sóc khách hàng)', 'Hỗ trợ CSKH', 'Tiếp nhận khiếu nại đặt phòng, hỗ trợ đổi lịch lưu trú, hoàn tiền và giải quyết sự cố check-in.', 12, 1, 0, NOW(), NOW()),
('HOTEL_ONBOARDING', 'Hotel Onboarding Specialist', 'Thẩm định đối tác', 'Thẩm định hồ sơ pháp lý đối tác mới (GPKD, PCCC, CCCD) và cấp phép mở bán cơ sở lưu trú lên sàn.', 5, 1, 0, NOW(), NOW()),
('RISK_ANALYST', 'Fraud & Risk Analyst (Kiểm soát gian lận)', 'An ninh & Rủi ro', 'Giám sát giao dịch bất thường, phát hiện lạm dụng voucher, spam giữ phòng và đình chỉ tài khoản vi phạm.', 4, 1, 0, NOW(), NOW())
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    access_level = VALUES(access_level),
    description = VALUES(description),
    user_count = VALUES(user_count),
    updated_at = NOW();

-- =====================================================================================
-- 8. NHẬT KÝ HỆ THỐNG AUDIT TRAIL (admin_audit_logs)
-- =====================================================================================
INSERT INTO admin_audit_logs (
    log_time, admin_name, action, target_type, target_id, details, ip_address, status, created_at, updated_at
) VALUES
(NOW() - INTERVAL 15 MINUTE, 'Vũ Hoàng Nam (Super Admin)', 'Đình chỉ tài khoản vĩnh viễn', 'User', 'USR-fraud (Nguyễn Văn Hùng)', 'Lý do: Phát hiện 12 đơn giữ phòng ảo không thanh toán nhằm khóa kho phòng tại Sa Pa.', '118.69.182.45', 'success', NOW(), NOW()),
(NOW() - INTERVAL 42 MINUTE, 'Trần Đức Huy (Finance Admin)', 'Phê duyệt Payout đối soát kỳ W4', 'PAYOUT', 'p-2 (Danang Bay Sapphire Retreat)', 'Đã ký duyệt lệnh chuyển khoản hoa hồng đối tác: 615.400.000 VND qua Techcombank.', '14.241.228.102', 'success', NOW(), NOW()),
(NOW() - INTERVAL 1 HOUR, 'Lê Thị Thanh Mai (Content Mod)', 'Ẩn đánh giá vi phạm quy chế sàn', 'REVIEW', '#REV-2026-10492', 'Xác nhận vi phạm điều 8.3: Đánh giá có dấu hiệu trả đũa phụ thu late check-out và quảng cáo đối thủ.', '113.161.72.19', 'success', NOW(), NOW()),
(NOW() - INTERVAL 2 HOUR, 'Nguyễn Đức Huy (Onboarding)', 'Phê duyệt hồ sơ đối tác mới', 'Partner', '#PRQ-2026-0860 (Grand Sunrise Boutique)', 'Xác thực thành công 4/4 chứng từ pháp lý: GPKD, Biên bản nghiệm thu PCCC, ATTP & CCCD đại diện.', '42.112.98.54', 'success', NOW(), NOW()),
(NOW() - INTERVAL 3 HOUR, 'Vũ Hoàng Nam (Super Admin)', 'Tạm ngừng mở bán khách sạn', 'Hotel', 'HTL-Fansipan Horizon Sa Pa', 'Tạm khóa hiển thị tìm kiếm để đối tác bảo trì hệ thống PCCC và sưởi sàn mùa đông.', '118.69.182.45', 'warning', NOW(), NOW()),
(NOW() - INTERVAL 5 HOUR, 'Vũ Hoàng Nam (Super Admin)', 'Tạo Chiến Dịch Voucher Toàn Sàn', 'PROMOTION', 'MEGOTET2027', 'Khởi tạo chiến dịch Đại Tiệc Du Lịch Tết 2027 (Giảm 25%, tối đa 1.500.000đ, hạn mức 5.000 lượt).', '118.69.182.45', 'success', NOW(), NOW()),
(NOW() - INTERVAL 6 HOUR, 'Trần Đức Huy (Finance Admin)', 'Hủy đơn đặt phòng cưỡng chế & Hoàn tiền', 'BOOKING', 'MEGO-2026-90109', 'Hủy đơn và hoàn tiền 100% (4.790.000 VND) qua VNPay cho khách Đỗ Ngọc Lan Anh do lỗi Overbooking của khách sạn.', '14.241.228.102', 'warning', NOW(), NOW()),
(NOW() - INTERVAL 9 HOUR, 'System Security Guard', 'Cảnh báo phát hiện Brute-Force Login', 'System', 'IP: 185.220.101.52', 'Phát hiện 15 lần nhập sai mật khẩu liên tiếp vào cổng /admin/login, đã tự động khóa IP trong 60 phút.', '185.220.101.52', 'warning', NOW(), NOW()),
(NOW() - INTERVAL 1 DAY, 'Vũ Hoàng Nam (Super Admin)', 'Cập nhật ma trận phân quyền RBAC', 'Role', 'CONTENT_MOD', 'Cấp thêm quyền HIDE_REVIEW và WARN_USER cho nhóm Kiểm duyệt viên nội dung.', '118.69.182.45', 'success', NOW(), NOW());

SET FOREIGN_KEY_CHECKS = 1;

