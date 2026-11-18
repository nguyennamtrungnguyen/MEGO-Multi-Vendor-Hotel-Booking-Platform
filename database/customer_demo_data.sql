-- =============================================================================
-- Kim Thi - Demo phần Customer: Đặt phòng (luồng cốt lõi)
-- Idempotent script: chạy nhiều lần không lỗi trên database mego_hotel_system
-- =============================================================================

SET NAMES utf8mb4;
USE mego_hotel_system;

-- 1. Tạo tài khoản Customer demo (mật khẩu: Customer@123)
--    customer@mego.vn và customer2@mego.vn để demo đặt phòng và đặt trùng phòng (Double Booking).
INSERT INTO auth_users (
    created_at, updated_at, email, email_verified, full_name,
    loyalty_points, member_tier_id, password_hash, phone, role, status
)
SELECT
    NOW(), NOW(), 'customer@mego.vn', b'1', 'Nguyễn Minh Quân',
    1500, NULL, '$2a$10$4Cc4FRUJzOcdNWmDg3boA.6WtTbd2GDBtuNYEY6.l0mkuIv2m4nz.', '0905123456', 'CUSTOMER', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM auth_users WHERE email = 'customer@mego.vn');

UPDATE auth_users SET full_name = 'Nguyễn Minh Quân' WHERE email = 'customer@mego.vn';

INSERT INTO auth_users (
    created_at, updated_at, email, email_verified, full_name,
    loyalty_points, member_tier_id, password_hash, phone, role, status
)
SELECT
    NOW(), NOW(), 'customer2@mego.vn', b'1', 'Trần Minh Anh (Demo 2)',
    1000, NULL, '$2a$10$4Cc4FRUJzOcdNWmDg3boA.6WtTbd2GDBtuNYEY6.l0mkuIv2m4nz.', '0905999888', 'CUSTOMER', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM auth_users WHERE email = 'customer2@mego.vn');

UPDATE auth_users SET full_name = 'Trần Minh Anh (Demo 2)' WHERE email = 'customer2@mego.vn';

-- 2. Chuẩn bị tồn kho còn ĐÚNG 1 PHÒNG TRỐNG tại Mego Premier Hotel & Spa Danang
--    (hotel_id = 1, room_type_id = 1: Deluxe Ocean View Double, giá 1.450.000đ/đêm)
--    cho đêm (CURDATE() + 5 ngày) để demo Double Booking và Hủy phòng trả lại tồn kho.
INSERT INTO inventory_room_inventories (
    created_at, updated_at, available_rooms, closed, date, held_rooms,
    price, total_rooms, version, room_type_id
)
VALUES (
    NOW(), NOW(), 1, b'0', DATE_ADD(CURDATE(), INTERVAL 5 DAY), 0,
    1450000.00, 10, 0, 1
)
ON DUPLICATE KEY UPDATE
    available_rooms = 1,
    held_rooms = 0,
    closed = b'0',
    price = 1450000.00,
    updated_at = NOW();

-- 3. Mã khuyến mãi demo tính tổng tiền (số đêm * giá + 10% thuế/phí - khuyến mãi)
INSERT INTO promotion_vouchers (
    created_at, updated_at, active, code, end_date, hotel_id,
    max_discount, min_nights, min_order_amount, name, scope,
    start_date, type, usage_limit, used_count, discount_value
)
SELECT
    NOW(), NOW(), b'1', 'DEMO20', DATE_ADD(CURDATE(), INTERVAL 90 DAY), NULL,
    500000.00, 1, 500000.00, 'Ưu đãi Demo giảm 20% (tối đa 500K)', 'PLATFORM',
    DATE_SUB(CURDATE(), INTERVAL 1 DAY), 'PERCENT', 1000, 0, 20.00
WHERE NOT EXISTS (SELECT 1 FROM promotion_vouchers WHERE code = 'DEMO20');

INSERT INTO promotion_vouchers (
    created_at, updated_at, active, code, end_date, hotel_id,
    max_discount, min_nights, min_order_amount, name, scope,
    start_date, type, usage_limit, used_count, discount_value
)
SELECT
    NOW(), NOW(), b'1', 'MEGO200K', DATE_ADD(CURDATE(), INTERVAL 90 DAY), NULL,
    NULL, 1, 800000.00, 'Ưu đãi Demo giảm thẳng 200.000đ', 'PLATFORM',
    DATE_SUB(CURDATE(), INTERVAL 1 DAY), 'FIXED_AMOUNT', 1000, 0, 200000.00
WHERE NOT EXISTS (SELECT 1 FROM promotion_vouchers WHERE code = 'MEGO200K');
