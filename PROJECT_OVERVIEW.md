# TỔNG QUAN DỰ ÁN MEGO – MULTI-VENDOR HOTEL BOOKING PLATFORM (KIẾN TRÚC MICROSERVICES)

> **Tài liệu tổng hợp kiến trúc Microservices, sơ đồ luồng dữ liệu, hợp đồng API/Event giữa các dịch vụ, cấu trúc thư mục và công nghệ sử dụng**

---

## 1. Thông tin chung về Dự án

### 1.1. Giới thiệu
**MeGo (Multi-Vendor Hotel Booking Platform)** là nền tảng đặt phòng khách sạn trực tuyến vận hành theo mô hình **Multi-Vendor Direct Booking** (kết nối trực tiếp khách hàng với nhiều đối tác cơ sở lưu trú). Hệ thống đã được nâng cấp hoàn chỉnh từ kiến trúc **Modular Monolith** (lưu trữ tại git tag `monolith-final`) sang kiến trúc **Microservices** gồm **API Gateway** và **3 dịch vụ chuyên biệt** (`core-business-service`, `ai-service`, `tracking-service`) với cơ sở dữ liệu độc lập theo đặc thù tải (**Database-per-Service**: MariaDB 11.7, PostgreSQL 16 + `pgvector`, Redis 7, MongoDB 7.0) và truyền thông điệp bất đồng bộ qua **Transactional Outbox + RabbitMQ**.

### 1.2. Thông tin học thuật & Đội ngũ phát triển
* **Đề tài:** Xây dựng hệ thống website giới thiệu cơ sở vật chất và đặt phòng trực tuyến MeGo
* **Đơn vị:** Trường Đại học Công nghiệp TP. Hồ Chí Minh (IUH)
* **Giảng viên hướng dẫn:** TS. Nguyễn Vũ Lâm
* **Nhóm thực hiện (Nhóm 3):**
  1. Nguyễn Nam Trung Nguyên – `23640731`
  2. Trương Trần Hùng – `23653111`
  3. Chìu Kim Thi – `23633041`
  4. Huỳnh Minh Khánh – `23659841`
  5. Dương Vân Anh – `23652611`

---

## 2. Kiến trúc Microservices & Lý do Chọn Phiên bản (Hybrid Stack)

### 2.1. Tổng quan 4 Dịch vụ Backend + Frontend

| Dịch vụ | Cổng nội bộ | Cổng Public | Stack Công nghệ & Phiên bản | Trách nhiệm chính |
| :--- | :---: | :---: | :--- | :--- |
| **`api-gateway`** | `8080` | **`8080`** | Java 21, **Spring Boot `4.0.9`**, **Spring Cloud Gateway `2025.1.4`** (WebFlux) | Điểm vào duy nhất cho Frontend; xác thực chữ ký JWT (`JWT_SECRET`), loại bỏ header giả mạo từ client, gắn `X-User-Id`, `X-User-Role`, `X-User-Email`, `X-Request-Id`; chặn tuyệt đối `/internal/**`. |
| **`core-business-service`** | `8081` | *Ẩn* | Java 21, **Spring Boot `4.1.1`**, **Spring Modulith `2.1.1`**, **MariaDB `11.7`** | Giữ toàn bộ 12 module nghiệp vụ cốt lõi (`admin`, `auth`, `booking`, `customer`, `hotel`, `inventory`, `notification`, `partner`, `payment`, `promotion`, `review`, `shared`), bảng `outbox_events` và các endpoint nội bộ `/internal/api/**`. |
| **`ai-service`** | `8082` | *Ẩn* | Java 21, **Spring Boot `4.0.9`**, **Spring AI `2.0.2`**, **PostgreSQL 16 + `pgvector`**, **Redis 7**, **Resilience4j `2.3.0`** | Quản lý hội thoại (`conversations`, `chat_messages`), chia 4 chunk khách sạn kèm kiểm tra SHA-256 `content_hash`, tìm kiếm Cosine Similarity `vector(768)`, RAG chống ảo giác kết hợp `realtime-context` từ Core và `gemini-2.5-flash`. |
| **`tracking-service`** | `8083` | *Ẩn* | Java 21, **Spring Boot `4.0.9`**, **Spring Data MongoDB**, **MongoDB `7.0`** | Thu thập sự kiện hành vi người dùng (`VIEW_HOTEL`, `VIEW_ROOM`, `SEARCH_HOTEL`, `PAGE_VIEW`) cho cả khách đã đăng nhập và khách vãng lai (`anonymousId`), lắng nghe `BOOKING_CONFIRMED` / `CANCEL_BOOKING` từ RabbitMQ, thống kê khách sạn phổ biến. |
| **`frontend`** | `80` | **`5173`** | **React `19.2.8`**, **TypeScript**, **Vite `8`**, **Tailwind CSS v4**, **MUI** | Giao diện SPA cho 4 phân hệ (Guest, Customer, Partner, Admin) kết nối duy nhất qua `api-gateway` kèm `trackingService` bất đồng bộ. |

### 2.2. Lý do chọn Phương án Lai (Spring Boot `4.1.1` cho Core và `4.0.9` cho các Service còn lại)
1. **Bảo toàn tính toàn vẹn của Core (`Spring Boot 4.1.1` + `Spring Modulith 2.1.1`):** `core-business-service` chứa 12 module nghiệp vụ phức tạp đã được kiểm chứng với `Spring Boot 4.1.1` và `Spring Modulith 2.1.1`. Việc giữ nguyên phiên bản giúp đảm bảo 100% tương thích ngược và giữ `ModularityTests` xanh tuyệt đối.
2. **Tương thích GA chính thức cho hệ sinh thái Cloud & AI (`Spring Boot 4.0.9` + `Spring Cloud 2025.1.4` + `Spring AI 2.0.2`):** Trên Maven Central, `spring-cloud-dependencies:2025.1.4` và `spring-ai-bom:2.0.2` là các bản GA tương thích chuẩn với dòng `Spring Boot 4.0.x` (`4.0.9`). Nhờ đó `api-gateway`, `ai-service` và `tracking-service` hoạt động ổn định mà **không cần tắt `spring.cloud.compatibility-verifier`**.

---

## 3. Sơ đồ Kiến trúc & Luồng Dữ liệu (Mermaid)

### 3.1. Sơ đồ Kiến trúc Microservices & Mạng Nội bộ

```mermaid
flowchart LR
    subgraph Client ["Client Layer"]
        FE["React 19 Frontend\n(:5173)"]
    end

    subgraph Edge ["Edge Layer (Host Port 8080)"]
        GW["api-gateway (:8080)\nJWT Filter + CORS +\nX-Request-Id Correlation"]
    end

    subgraph Internal ["Internal Docker Network (mego_internal_net)"]
        Core["core-business-service (:8081)\nSpring Modulith (12 modules)\n+ OutboxPublisherScheduler"]
        AI["ai-service (:8082)\nSpring AI 2.0.2 + Gemini\n+ Resilience4j Client"]
        Track["tracking-service (:8083)\n6 Tracking & Analytics Modules"]

        MariaDB[("MariaDB 11.7\n(Relational + outbox_events)")]
        PG[("PostgreSQL 16 + pgvector\n(conversations, chat_messages,\nhotel_vector_chunks,\nprocessed_events)")]
        Redis[("Redis 7\n(Recent N Messages +\nQuery Vector Cache)")]
        Mongo[("MongoDB 7.0\n(tracking_events + TTL 90d)")]
        MQ[["RabbitMQ 3.13\nmego.events.exchange"]]
    end

    FE -->|"REST /api/**\n+ JWT / X-Anonymous-Id"| GW
    GW -->|"/api/chat/**\n/api/hotels/vector-search/**"| AI
    GW -->|"/api/tracking/**"| Track
    GW -->|"/api/**, /uploads/**"| Core

    Core --> MariaDB
    Core -->|"Publish Events"| MQ
    MQ -->|"HOTEL_CHANGED"| AI
    MQ -->|"BOOKING_CONFIRMED\nCANCEL_BOOKING"| Track

    AI -->|"/internal/api/**\n(X-Internal-Token +\nX-Request-Id)"| Core
    AI --> PG
    AI --> Redis
    Track --> Mongo
```

### 3.2. Sơ đồ Luồng Đặt phòng & Ghi nhận Sự kiện (Transactional Outbox)

```mermaid
sequenceDiagram
    autonumber
    actor User as Customer
    participant GW as api-gateway (:8080)
    participant Core as core-business-service (:8081)
    participant DB as MariaDB 11.7
    participant MQ as RabbitMQ (mego.events.exchange)
    participant Track as tracking-service (:8083)
    participant Mongo as MongoDB 7.0

    User->>GW: POST /api/customer/bookings (Authorization: Bearer JWT)
    GW->>GW: Verify JWT, strip spoofed headers, attach X-User-Id & X-Request-Id
    GW->>Core: POST /api/customer/bookings (X-User-Id, X-Request-Id)
    Core->>DB: BEGIN TX: Trừ tồn kho + Lưu Booking + Lưu outbox_events (BOOKING_CONFIRMED, status=PENDING)
    Core->>DB: COMMIT TX
    Core-->>GW: 200 OK (Booking Code)
    GW-->>User: 200 OK (X-Request-Id)
    loop OutboxPublisherScheduler (mỗi 5s)
        Core->>DB: Đọc outbox_events (status=PENDING)
        Core->>MQ: Publish BOOKING_CONFIRMED (kèm eventId)
        Core->>DB: Cập nhật status=PUBLISHED, published_at=NOW()
    end
    MQ->>Track: Deliver tới mego.tracking.booking.queue
    Track->>Mongo: Kiểm tra idempotent theo eventId & Lưu vào tracking_events
```

---

## 4. Hợp đồng API & Sự kiện giữa các Dịch vụ

### 4.1. Bảng Hợp đồng Internal REST API (`core-business-service`)

| Endpoint | Method | Header bắt buộc | Request Body / Params | Response |
| :--- | :---: | :--- | :--- | :--- |
| `/internal/api/hotels` | `GET` | `X-Internal-Token` | — | `List<InternalHotelDetailDto>` (toàn bộ khách sạn đang hoạt động kèm phòng, tiện nghi, chính sách) |
| `/internal/api/hotels/{id}` | `GET` | `X-Internal-Token` | `id` (Long) | `InternalHotelDetailDto` hoặc `404 Not Found` (nếu khách sạn bị xoá/ẩn) |
| `/internal/api/hotels/realtime-context` | `POST` | `X-Internal-Token` | `{ hotelIds, checkIn, checkOut, guests, role }` | `{ verifiedContext, hotels }` (khối `VERIFIED_CONTEXT` chứa số phòng trống và giá thực tế) |
| `/internal/api/bookings/chat-book` | `POST` | `X-Internal-Token`, `X-User-Id` | `ChatBookingRequestDto` (không nhận `userId` từ body) | `ChatBookingResponseDto` (mã đặt phòng `MEGO-YYYY-XXXXXXXX`, trừ tồn kho và phát Outbox `BOOKING_CONFIRMED`) |

### 4.2. Bảng Hợp đồng RabbitMQ Event (`mego.events.exchange`)

| Event Type (Routing Key) | Payload JSON tiêu chuẩn | Consumer Queue | Dead-Letter Queue (DLQ) | Quy tắc Phát & Xử lý |
| :--- | :--- | :--- | :--- | :--- |
| `HOTEL_CHANGED` | `{ "eventId": "uuid", "eventType": "HOTEL_CHANGED", "hotelId": 101, "changeType": "CREATED\|UPDATED\|DELETED", "occurredAt": "..." }` | `mego.ai.hotel-changed.queue` (`ai-service`) | `mego.ai.dlq` | Chỉ phát khi thông tin khách sạn, tiện ích, chính sách hoặc loại phòng thay đổi. **Không** phát khi giá/tồn kho theo ngày thay đổi. |
| `BOOKING_CONFIRMED` | `{ "eventId": "uuid", "eventType": "BOOKING_CONFIRMED", "bookingId": 55, "bookingCode": "MEGO-...", "userId": 42, "hotelId": 101, "roomTypeId": 501, "totalAmount": 3500000 }` | `mego.tracking.booking.queue` (`tracking-service`) | `mego.tracking.booking.dlq` | Phát trong cùng transaction khi đặt phòng hoặc thanh toán thành công; `tracking-service` xử lý idempotent theo `eventId`. |
| `CANCEL_BOOKING` | `{ "eventId": "uuid", "eventType": "CANCEL_BOOKING", "bookingId": 55, "bookingCode": "MEGO-...", "userId": 42, "hotelId": 101, "reason": "..." }` | `mego.tracking.booking.queue` (`tracking-service`) | `mego.tracking.booking.dlq` | Phát trong cùng transaction khi huỷ đơn đặt phòng; `tracking-service` xử lý idempotent theo `eventId`. |

---

## 5. Cấu trúc Chi tiết từng Microservice

```text
MEGO–Multi-Vendor-Hotel-Booking-Platform/
├── api-gateway/
│   └── src/main/java/com/mego/gateway/
│       ├── config/GatewayRoutesConfig.java         # Định tuyến tới ai-service, tracking-service, core-business-service & CORS
│       └── security/JwtAuthenticationGlobalFilter.java # Verify JWT, strip spoofed headers, chặn /internal/**, gắn X-Request-Id
├── core-business-service/
│   └── src/main/java/com/mego/backend/
│       ├── admin/                                  # Quản trị người dùng, đối tác, khách sạn, tài chính, kiểm duyệt
│       ├── auth/                                   # Đăng nhập, đăng ký OTP, phát hành JWT có claim userId & role
│       ├── booking/                                # Thực thể đơn đặt phòng, giữ chỗ tạm thời
│       ├── customer/                               # Đặt phòng, thanh toán, huỷ phòng, wishlist, điểm thưởng
│       ├── hotel/                                  # Quản lý khách sạn, điểm đến, tiện nghi, phát HotelChangedEvent
│       ├── inventory/                              # Quản lý hạng phòng, phòng vật lý, giá & tồn kho theo ngày
│       ├── notification/                           # Loại thông báo hệ thống
│       ├── partner/                                # Cổng đối tác khách sạn (Hotel, RoomType, Inventory, Booking, Payout)
│       ├── payment/                                # Thanh toán & quyết toán
│       ├── promotion/                              # Voucher & hạng thẻ hội viên MeGo Club
│       ├── review/                                 # Đánh giá khách sạn
│       └── shared/                                 # Open Module: Security, Outbox, Internal API (/internal/api/**), Correlation Filter
├── ai-service/
│   └── src/main/java/com/mego/ai/
│       ├── chat/                                   # ChatController (/api/chat, /api/chat/health, /api/chat/book), AiChatService
│       ├── conversation/                           # ConversationEntity, ConversationRepository, ConversationService (PostgreSQL)
│       ├── message/                                # ChatMessageEntity (PostgreSQL) + RedisConversationMemoryService (Redis N tin nhắn)
│       ├── embedding/                              # GeminiEmbeddingClient, HotelChunkBuilder (4 chunks + SHA-256), PgHotelVectorDao, HotelChangedEventConsumer
│       ├── vectorsearch/                           # HotelVectorSearchController (/api/hotels/vector-search/**), HotelVectorSearchService
│       ├── rag/                                    # CoreBusinessClient (Resilience4j + X-Internal-Token + X-Request-Id), RagContextService
│       └── recommendation/                         # AiRecommendationController, AiRecommendationService
├── tracking-service/
│   └── src/main/java/com/mego/tracking/
│       ├── pagetracking/                           # Theo dõi lượt xem trang (PAGE_VIEW)
│       ├── hoteltracking/                          # Theo dõi lượt xem khách sạn & hạng phòng (VIEW_HOTEL, VIEW_ROOM)
│       ├── searchtracking/                         # Theo dõi hành vi tìm kiếm (SEARCH_HOTEL)
│       ├── bookingtracking/                        # BookingEventConsumer (RabbitMQ BOOKING_CONFIRMED, CANCEL_BOOKING + DLQ)
│       ├── useractivity/                           # Truy vấn lịch sử xem gần đây của người dùng
│       └── analytics/                              # Thống kê khách sạn phổ biến & tổng quan toàn sàn cho Admin
├── frontend/                                       # React 19 + TypeScript + Vite (tích hợp trackingService bất đồng bộ)
└── infrastructure/
    ├── docker-compose.yml                          # Khởi chạy toàn bộ 11 container trong mạng nội bộ mego_internal_net
    └── .env.example                                # Mẫu biến môi trường
```

---

## 6. Hướng dẫn Khởi chạy & Các hạn chế đã biết

### 6.1. Khởi chạy bằng Docker Compose
```bash
cp .env.example .env
cp .env.example infrastructure/.env
docker compose -f infrastructure/docker-compose.yml up -d --build
```

### 6.2. Các hạn chế đã biết (Known Limitations)
1. **Token JWT cũ trước khi nâng cấp Microservices:** Các token không có claim `userId` sẽ bị `api-gateway` từ chối với mã `401 Unauthorized`; người dùng chỉ cần đăng nhập lại để nhận token mới.
2. **Hạn mức Google Gemini API:** Khi chạy với gói miễn phí của Gemini, việc backfill số lượng lớn khách sạn cùng lúc có thể gặp giới hạn RPM; hệ thống đã tích hợp `AI_BACKFILL_THROTTLE_MS`, kiểm tra SHA-256 `content_hash`, Redis cache cho câu truy vấn và bộ tạo vector ngữ nghĩa dự phòng để không bao giờ làm gián đoạn dịch vụ.
3. **Lưu trữ tệp tải lên (`/uploads/**`):** Hiện lưu trên ổ đĩa container `core-business-service`; khi triển khai кластер nhiều node cần gắn ổ đĩa mạng (NFS) hoặc chuyển sang S3/MinIO.
