# KIẾN TRÚC HƯỚNG SỰ KIỆN: RABBITMQ & TRANSACTIONAL OUTBOX PATTERN

> **Tài liệu thuộc:** Thư mục `docs/01-system-architecture`  
> **Áp dụng tại:** `core-business-service`, `ai-service`, `tracking-service`

---

## 1. Vấn đề của Giao tiếp Bất đồng bộ & Giải pháp Outbox

Trong kiến trúc Microservices, khi người dùng thực hiện một nghiệp vụ quan trọng (ví dụ: Đặt phòng khách sạn hoặc Cập nhật thông tin phòng), hệ thống cần:
1. Ghi nhận giao dịch vào Database của `core-business-service`.
2. Bắn thông báo sang `ai-service` để cập nhật lại Vector Embeddings.
3. Bắn thông báo sang `tracking-service` để cập nhật thống kê người dùng và độ hot của khách sạn.

### Nguy cơ "Dual-Write Problem" nếu bắn RabbitMQ trực tiếp:
Nếu service vừa `INSERT` vào DB vừa gọi `rabbitTemplate.convertAndSend()`:
* Nếu DB commit thành công nhưng mạng chập chờn $\rightarrow$ RabbitMQ không nhận được message $\rightarrow$ Mất dữ liệu đồng bộ.
* Nếu gửi RabbitMQ thành công nhưng DB bị rollback do lỗi ràng buộc $\rightarrow$ Message ma được gửi đi $\rightarrow$ Hệ thống bị sai lệch dữ liệu.

### Giải pháp: Transactional Outbox Pattern
MEGO giải quyết triệt để vấn đề này bằng **Transactional Outbox Pattern**:

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng
    participant Core as core-business-service
    participant MariaDB as MariaDB (mego_hotel_system)
    participant Scheduler as Outbox Poller (Định kỳ 5s)
    participant Rabbit as RabbitMQ (mego.events.exchange)
    participant AI as ai-service
    participant Tracking as tracking-service

    User->>Core: Đặt phòng / Cập nhật khách sạn
    Note over Core,MariaDB: CÙNG MỘT TRANSACTION CSDL DUY NHẤT
    Core->>MariaDB: 1. INSERT booking / UPDATE hotel
    Core->>MariaDB: 2. INSERT outbox_events (status: PENDING)
    MariaDB-->>Core: Commit thành công 100%

    Note over Scheduler,MariaDB: Xử lý nền bất đồng bộ
    loop Mỗi 5 giây
        Scheduler->>MariaDB: SELECT * FROM outbox_events WHERE status='PENDING'
        Scheduler->>Rabbit: Publish event lên Exchange
        Scheduler->>MariaDB: UPDATE outbox_events SET status='PUBLISHED'
    end

    par Giao tới AI Service
        Rabbit->>AI: Routing Key: hotel.updated
        AI->>AI: Tạo lại vector embedding & lưu vào pgvector
    and Giao tới Tracking Service
        Rabbit->>Tracking: Routing Key: booking.confirmed
        Tracking->>Tracking: Lưu sự kiện BOOKING_CONFIRMED vào MongoDB
    end
```

---

## 2. Cấu trúc Bảng `outbox_events` trong MariaDB

Bảng `outbox_events` lưu trữ tất cả các sự kiện nghiệp vụ cần phát tán ra hệ thống:

```sql
CREATE TABLE outbox_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,     -- UUID duy nhất của sự kiện (dùng cho Idempotency)
    aggregate_type VARCHAR(64) NOT NULL,      -- "HOTEL", "BOOKING", "USER"
    aggregate_id VARCHAR(64) NOT NULL,        -- ID thực thể (ví dụ: hotel_id = "10")
    event_type VARCHAR(64) NOT NULL,          -- "HOTEL_CHANGED", "BOOKING_CONFIRMED", "CANCEL_BOOKING"
    payload LONGTEXT NOT NULL,                -- JSON chi tiết sự kiện
    status VARCHAR(20) NOT NULL,              -- "PENDING", "PUBLISHED", "FAILED"
    retry_count INT DEFAULT 0,                -- Số lần đã thử phát lại nếu lỗi
    created_at DATETIME NOT NULL,
    published_at DATETIME NULL
);
```

---

## 3. Cấu hình RabbitMQ Topology (Exchange & Queues)

Hệ thống sử dụng một **Topic Exchange** trung tâm để định tuyến linh hoạt:

* **Exchange:** `mego.events.exchange` (Durable Topic Exchange)
* **Dead Letter Exchange (DLX):** `mego.ai.dlx` và `mego.tracking.booking.dlq`

### Chi tiết các Queue & Routing Key:

| Hàng đợi (Queue) | Service sở hữu | Routing Key lắng nghe | Mục đích |
| :--- | :--- | :--- | :--- |
| `mego.ai.hotel-changed.queue` | `ai-service` | `hotel.*` (`hotel.created`, `hotel.updated`, `hotel.deleted`) | Nhận thông báo khách sạn thay đổi để đồng bộ vector vào pgvector. |
| `mego.ai.dlq` | `ai-service` | `#` | Dead Letter Queue chứa các tin nhắn lỗi xử lý của AI để debug. |
| `mego.tracking.booking.queue` | `tracking-service`| `booking.*` (`booking.created`, `booking.confirmed`, `booking.cancelled`) | Nhận sự kiện đơn đặt phòng để ghi nhận nhật ký hành vi vào MongoDB. |
| `mego.tracking.booking.dlq` | `tracking-service`| `#` | Dead Letter Queue chứa các sự kiện booking lỗi hoặc sai định dạng. |

---

## 4. Đảm bảo Tính Idempotent (Chống Xử lý Trùng Lặp)

Trong môi trường mạng phân tán, một message có thể bị gửi lại nhiều lần (At-least-once delivery). Cả `ai-service` và `tracking-service` đều có cơ chế kiểm tra **Idempotency** nghiêm ngặt:

1. **Tại `ai-service` (`HotelChangedEventConsumer.java`):**
   * Sử dụng bảng `processed_events` trong PostgreSQL.
   * Trước khi vector hóa, kiểm tra `if (processedEventRepository.existsByEventId(eventId)) return;`.
   * Nếu đã xử lý rồi $\rightarrow$ Bỏ qua ngay lập tức, không tính toán lại embedding lãng phí tài nguyên.
2. **Tại `tracking-service` (`BookingEventConsumer.java`):**
   * Kiểm tra trong collection MongoDB: `if (eventRepository.existsByEventId(eventId)) return;`.
   * Đảm bảo không bao giờ tăng gấp đôi số lượt booking của khách sạn khi message bị giao lặp lại.

