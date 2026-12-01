# THIẾT KẾ CƠ SỞ DỮ LIỆU & TỪ ĐIỂN DỮ LIỆU (DATA DICTIONARY)

> **Tài liệu thuộc:** Thư mục `docs/02-services-and-database`  
> **Phạm vi:** Toàn bộ 4 Cơ sở dữ liệu: MariaDB, PostgreSQL, MongoDB, Redis

---

## 1. Cơ sở Dữ liệu 1: MariaDB 11.7 (`mego_hotel_system`)

> Cổng kết nối máy host: **`3307`** (User: `root`, Password mặc định: `sapassword`)

MariaDB là cơ sở dữ liệu quan hệ ACID cốt lõi chứa **40+ bảng** phân bổ theo 12 modules:

### Nhóm bảng 1: Xác thực & Người dùng (`auth`)
* `auth_users`: Tài khoản đăng nhập (email, password băm BCrypt, full_name, phone, role: `CUSTOMER`, `PARTNER`, `ADMIN`, status: `ACTIVE`/`BLOCKED`).
* `auth_email_otp_codes`: Mã OTP xác thực email khi đăng ký hoặc quên mật khẩu (otp_code, expired_at, is_used).
* `auth_password_reset_tokens`: Token đặt lại mật khẩu an toàn.

### Nhóm bảng 2: Khách sạn & Điểm đến (`hotel`)
* `hotel_hotels`: Khách sạn (id, partner_id, name, slug, address, city, latitude, longitude, star_rating, status, check_in_time, check_out_time).
* `hotel_destinations`: Danh mục điểm đến du lịch (tên thành phố, ảnh đại diện, mô tả, slug).
* `hotel_catalog_amenities`: Danh mục tiện ích chuẩn của sàn (Wifi, Bể bơi, Ăn sáng, Đỗ xe...).
* `hotel_hotel_amenities`: Bảng liên kết nhiều-nhiều giữa khách sạn và tiện ích.
* `hotel_images`: Bộ sưu tập hình ảnh khách sạn (url, caption, display_order).
* `hotel_policies`: Chính sách nhận phòng, trả phòng, quy định trẻ em, thú cưng, hủy phòng.

### Nhóm bảng 3: Hạng phòng & Tồn kho (`inventory`)
* `inventory_room_types`: Hạng phòng (tên hạng phòng: Deluxe, Suite, Executive; diện tích, sức chứa người lớn/trẻ em, giá cơ bản niêm yết).
* `inventory_rooms`: Danh sách các phòng cụ thể (số phòng, tầng, tình trạng: `AVAILABLE`, `OCCUPIED`, `MAINTENANCE`).
* `inventory_room_inventories`: Tồn kho theo từng ngày (room_type_id, date, total_rooms, available_rooms, price_modifier).
* `inventory_room_type_images`: Ảnh chụp thực tế của hạng phòng.

### Nhóm bảng 4: Đặt phòng & Giao dịch (`booking`)
* `booking_bookings`: Đơn đặt phòng (booking_code, user_id, hotel_id, room_type_id, check_in_date, check_out_date, num_rooms, total_amount, discount_amount, final_amount, status: `PENDING_PAYMENT`, `CONFIRMED`, `CANCELLED`, `COMPLETED`).
* `booking_events`: Lịch sử các bước thay đổi trạng thái của đơn hàng (audit log).
* `booking_surcharges`: Các khoản phụ phí (nhận phòng sớm, trả phòng trễ, giường phụ).

### Nhóm bảng 5: Đối tác Lưu trú (`partner`)
* `partner_profiles`: Hồ sơ doanh nghiệp đối tác (business_name, tax_code, address, bank_name, bank_account_number, bank_account_name, approval_status: `PENDING`, `APPROVED`, `REJECTED`, rejection_reason).
* `partner_documents`: Giấy phép kinh doanh, PCCC, giấy chứng nhận an ninh trật tự upload dạng PDF/ảnh.
* `partner_staffs`: Nhân viên quản lý chi nhánh của đối tác.

### Nhóm bảng 6: Khuyến mãi & Thành viên (`promotion`)
* `promotion_vouchers`: Mã giảm giá (code, discount_type: `PERCENTAGE`/`FIXED_AMOUNT`, discount_value, min_order_value, max_discount, start_date, end_date, total_quantity, used_quantity).
* `promotion_member_tiers`: Bảng cấu hình các hạng thẻ (Bronze, Silver, Gold, Platinum) kèm tỷ lệ giảm giá và tích điểm.
* `promotion_voucher_room_types`: Ràng buộc voucher chỉ áp dụng cho một số hạng phòng cụ thể.
* `promotion_voucher_weekdays`: Ràng buộc voucher chỉ áp dụng cho ngày trong tuần (T2-T6 hoặc Cuối tuần).

### Nhóm bảng 7: Đánh giá (`review`)
* `review_reviews`: Đánh giá của khách sau khi hoàn thành lưu trú (cleanliness_score, service_score, location_score, overall_score, comment, partner_reply).
* `review_photos`: Ảnh thực tế do khách chụp khi đánh giá.

### Nhóm bảng 8: Hạ tầng & Outbox (`shared`)
* `outbox_events`: Hàng đợi giao dịch lưu sự kiện bất đồng bộ trước khi phát tán lên RabbitMQ.
* `admin_audit_logs`: Nhật ký ghi nhận mọi thao tác nhạy cảm của Admin (duyệt đối tác, sửa chính sách sàn).

---

## 2. Cơ sở Dữ liệu 2: PostgreSQL 16 + pgvector (`mego_ai_db`)

> Cổng kết nối máy host: **`5432`** (User: `mego_ai`, Password: `mego_ai_pass_2026`)

PostgreSQL được trang bị extension **`pgvector`** để hỗ trợ tính toán khoảng cách cosine giữa các vector không gian 768 chiều:

```sql
CREATE EXTENSION IF NOT EXISTS vector;

-- Bảng lưu trữ vector embeddings khách sạn
CREATE TABLE hotel_vector_chunks (
    id BIGSERIAL PRIMARY KEY,
    hotel_id BIGINT NOT NULL,
    chunk_type VARCHAR(64) NOT NULL,            -- "HOTEL_PROFILE", "AMENITIES_AND_SERVICES", "ROOM_CATALOG", "HOTEL_POLICIES"
    content_hash VARCHAR(64) NOT NULL,          -- SHA-256 hash nội dung để chỉ gọi Gemini khi nội dung đổi
    content_text TEXT NOT NULL,                  -- Đoạn văn bản mô tả gốc được vector hóa
    embedding vector(768) NOT NULL,             -- Vector 768 chiều do Google Gemini (gemini-embedding-001) tạo
    hotel_name VARCHAR(255),
    hotel_slug VARCHAR(255),
    city VARCHAR(120),
    star_rating INT DEFAULT 5,
    min_price NUMERIC(15, 2),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_hotel_chunk_type UNIQUE (hotel_id, chunk_type)
);

-- Chỉ mục tìm kiếm HNSW siêu tốc cho toán tử Cosine distance
CREATE INDEX idx_hotel_vector_chunks_embedding_hnsw 
ON hotel_vector_chunks USING hnsw (embedding vector_cosine_ops);
```

Các bảng khác trong PostgreSQL:
* `conversations`: Lưu phiên trò chuyện của khách hàng với AI (id, user_id, anonymous_id, title, created_at).
* `chat_messages`: Lưu từng câu hỏi và câu trả lời trong phiên (conversation_id, sender: `USER`/`ASSISTANT`, content, metadata).
* `processed_events`: Bảng lưu `eventId` đã xử lý từ RabbitMQ để đảm bảo Idempotent.

---

## 3. Cơ sở Dữ liệu 3: MongoDB 7.0 (`mego_tracking`)

> Cổng kết nối máy host: **`27017`** (Không yêu cầu xác thực trong môi trường dev)

MongoDB lưu trữ dữ liệu phi cấu trúc khối lượng lớn cho `tracking-service`.

### Collection: `tracking_events`
Mỗi tài liệu (Document) đại diện cho một hành vi của người dùng:
```javascript
{
  "_id": ObjectId("6aed9e4b81b8ecfaba6f81c1"),
  "eventId": "UUID chuỗi duy nhất",
  "eventType": "PAGE_VIEW | VIEW_HOTEL | VIEW_ROOM | SEARCH | BOOKING_CONFIRMED",
  "userId": 42,                         // null nếu là khách vãng lai
  "anonymousId": "anon-uuid",           // Sinh ra từ cookie/storage trình duyệt
  "sessionId": "sess-uuid",             // Định danh phiên truy cập hiện tại
  "hotelId": 10,                        // null nếu xem trang chủ hoặc trang chung
  "source": "WEB",
  "timestamp": ISODate("2026-11-11T07:15:30.120Z"),
  "payload": {                          // Trường linh hoạt tùy biến theo loại sự kiện
    "path": "/hotels/furama-resort",
    "title": "Furama Resort Danang",
    "referrer": "https://google.com"
  }
}
```

---

## 4. Cơ sở Dữ liệu 4: Redis 7 (`mego_redis`)

> Cổng container nội bộ: **`6379`**

Redis đóng vai trò bộ nhớ In-Memory tốc độ cao (`< 1ms`) phục vụ đồng thời cho cả **`core-business-service`** và **`ai-service`** ở 3 bài toán trọng tâm:

1. **Temporary Room Hold – Giữ chỗ phòng tạm thời chống Overbooking (`core-business-service`):**
   * Key pattern: `hold:room:{roomTypeId}:date:{yyyy-MM-dd}:user:{userId}` (Kiểu `String`)
   * Value: Số lượng phòng khách đang giữ tạm (`requestedRooms`).
   * TTL: `600` giây (10 phút).
   * *Mục đích:* Ngay khi khách hàng bấm **"Chọn phòng"** để bước sang trang điền thông tin thanh toán, hệ thống tạo khóa giữ tạm theo từng đêm lưu trú để trừ khỏi số phòng khả dụng hiển thị cho khách khác (`DB available_rooms - Redis heldByOthers`). Khi khách chốt đơn xuống MariaDB, khóa Redis được xóa ngay (`releaseTemporaryHold`) tránh trừ trùng; nếu khách thoát trình duyệt bỏ dở, Redis tự thu hồi sau 10 phút mà không làm khóa cứng bảng MariaDB.

2. **Short-Term Role-Isolated Conversation Buffer – Bộ nhớ hội thoại ngắn hạn (`ai-service`):**
   * Key pattern: `chat:{role}:{userId|guest}:{conversationId}` (Kiểu `List`)
   * Value: Mảng JSON lưu tối đa **10 tin nhắn gần nhất** (`RPUSH` + `LTRIM -10 -1`), cô lập chặt chẽ theo vai trò (`CUSTOMER`, `PARTNER`, `ADMIN`).
   * TTL: 24 giờ.
   * *Mục đích:* Ghép mạch ngữ cảnh hội thoại tức thời khi gọi Gemini mà không cần truy vấn ổ đĩa PostgreSQL ở mỗi lượt chat (tự động fallback đọc từ bảng `chat_messages` PostgreSQL và nạp lại lên Redis nếu hết hạn TTL).

3. **Embedding Query Cache – Bộ nhớ đệm Vector câu hỏi (`ai-service`):**
   * Key pattern: `ai:embed:query:{sha256}` (Kiểu `String`)
   * Value: Chuỗi JSON mảng vector `768` số thực Double đã chuẩn hóa L2.
   * TTL: 24 giờ.
   * *Mục đích:* Khi nhiều người dùng cùng tìm kiếm câu hỏi phổ biến (ví dụ: *"tìm phòng ở Đà Lạt"*), AI lấy vector ngay từ RAM trong `< 1ms` mà không cần gọi lại Google Gemini Embedding API, tiết kiệm chi phí và tránh giới hạn Rate Limit.

