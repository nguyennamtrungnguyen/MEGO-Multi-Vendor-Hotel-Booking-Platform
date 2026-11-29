-- V2: thông tin người lưu trú và người liên hệ trên đơn đặt phòng
-- (các trường guestPhone, guestCitizenId, contactCitizenId của entity Booking).
-- Dùng IF NOT EXISTS để chạy an toàn cả trên CSDL mà ddl-auto=update đã tự thêm các cột này.
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS guest_phone VARCHAR(30) NULL;
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS guest_citizen_id VARCHAR(20) NULL;
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS contact_citizen_id VARCHAR(20) NULL;
