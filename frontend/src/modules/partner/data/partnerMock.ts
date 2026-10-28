/** Một hotline duy nhất cho toàn bộ cổng đối tác (Figma đang dùng 2 số khác nhau). */
export const PARTNER_HOTLINE = "1900 8888";
export const PARTNER_HOTLINE_HREF = "tel:19008888";
export const PARTNER_SUPPORT_EMAIL = "partner-support@mego.vn";
export const PARTNER_PORTAL_VERSION = "v4.18.2";

/**
 * Email đã có tài khoản trong backend (ChatDataSeeder). Mock đăng ký đối tác dùng để giả lập lỗi
 * "email đã được đăng ký" giống backend (existsByEmail).
 */
export const SEEDED_ACCOUNT_EMAILS = [
  "customer@mego.vn",
  "khachhang@gmail.com",
  "partner@mego.vn",
  "partner@sunrise-danang.vn",
  "partner.pending@mego.vn",
  "partner.rejected@mego.vn",
  "admin@mego.vn",
];

/** Mục tiêu công suất hiển thị trên Dashboard (cấu hình của đối tác; backend chưa có trường này). */
export const MOCK_OCCUPANCY_TARGET = 80;
