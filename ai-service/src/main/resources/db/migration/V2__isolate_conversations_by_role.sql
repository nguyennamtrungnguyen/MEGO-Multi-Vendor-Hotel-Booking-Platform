-- ============================================================================
-- V2: Tách lịch sử hội thoại theo role (CUSTOMER, PARTNER, ADMIN)
-- - Thêm cột owner_partner_id (BIGINT, nullable) vào bảng conversations
-- - Chuẩn hóa toàn bộ dữ liệu hội thoại cũ thành role = 'CUSTOMER' (không xóa dữ liệu)
-- - Đặt cột role là VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER'
-- ============================================================================

ALTER TABLE conversations
    ADD COLUMN IF NOT EXISTS owner_partner_id BIGINT;

UPDATE conversations
SET role = 'CUSTOMER'
WHERE role IS NULL
   OR TRIM(role) = ''
   OR UPPER(role) NOT IN ('CUSTOMER', 'PARTNER', 'ADMIN');

ALTER TABLE conversations
    ALTER COLUMN role SET DEFAULT 'CUSTOMER',
    ALTER COLUMN role SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_conversations_user_role
    ON conversations(user_id, role);

CREATE INDEX IF NOT EXISTS idx_conversations_session_role
    ON conversations(session_id, role);

CREATE INDEX IF NOT EXISTS idx_conversations_owner_partner_id
    ON conversations(owner_partner_id);
