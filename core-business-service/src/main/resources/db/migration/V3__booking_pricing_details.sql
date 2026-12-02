-- V3: lưu chi tiết giá sau giảm, phí dịch vụ, tỷ lệ phí dịch vụ và thuế suất tại thời điểm đặt phòng.
-- Dùng IF NOT EXISTS để chạy an toàn cả trên CSDL mà ddl-auto=update đã tự thêm các cột này.
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS discounted_subtotal DECIMAL(15, 2) NULL;
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS service_fee DECIMAL(15, 2) NULL;
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS service_fee_rate DECIMAL(5, 4) NULL;
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS tax_rate DECIMAL(5, 4) NULL;
