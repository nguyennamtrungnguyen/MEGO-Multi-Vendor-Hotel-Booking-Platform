<div align="center">

# MeGo – Multi-Vendor Hotel Booking Platform
https://mego-hotel-booking-pla.vercel.app/

### Kiến trúc Microservices (Spring Cloud Gateway · Spring Modulith Core · Spring AI + pgvector · MongoDB Tracking · RabbitMQ Outbox)

![Java 21](https://img.shields.io/badge/Java_21-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4.1.1_%2F_4.0.9-6DB33F?style=flat&logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud_2025.1.4-6DB33F?style=flat&logo=spring&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI_2.0.2-6DB33F?style=flat&logo=spring&logoColor=white)
![React 19](https://img.shields.io/badge/React_19-20232A?style=flat&logo=react&logoColor=61DAFB)
![PostgreSQL pgvector](https://img.shields.io/badge/PostgreSQL_16_pgvector-4169E1?style=flat&logo=postgresql&logoColor=white)
![MariaDB](https://img.shields.io/badge/MariaDB_11.7-003545?style=flat&logo=mariadb&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB_7.0-47A248?style=flat&logo=mongodb&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ_3.13-FF6600?style=flat&logo=rabbitmq&logoColor=white)
![Redis](https://img.shields.io/badge/Redis_7-DC382D?style=flat&logo=redis&logoColor=white)

*Find your stay. Make your journey better.*

</div>

---

## Mục lục

1. [Tổng quan dự án](#1-tổng-quan-dự-án)
2. [Kiến trúc Microservices & Sơ đồ Mermaid](#2-kiến-trúc-microservices--sơ-đồ-mermaid)
3. [Quyết định Phiên bản Công nghệ (Hybrid Stack Rationale)](#3-quyết-định-phiên-bản-công-nghệ-hybrid-stack-rationale)
4. [Bảng Hợp đồng API & Sự kiện giữa các Service](#4-bảng-hợp-đồng-api--sự-kiện-giữa-các-service)
5. [Biến môi trường (`.env.example`)](#5-biến-môi-trường-envexample)
6. [Hướng dẫn Khởi chạy & Kiểm thử](#6-hướng-dẫn-khởi-chạy--kiểm-thử)
7. [Cấu trúc Thư mục Dự án](#7-cấu-trúc-thư-mục-dự-án)
8. [Các hạn chế đã biết & Lưu ý vận hành](#8-các-hạn-chế-đã-biết--lưu-ý-vận-hành)
9. [Đội ngũ thực hiện & Thông tin học thuật](#9-đội-ngũ-thực-hiện--thông-tin-học-thuật)

---

## 1. Tổng quan dự án

**MeGo** là nền tảng đặt phòng khách sạn trực tuyến đa đối tác (**Multi-Vendor Direct Booking Platform**), phục vụ 4 vai trò (**Guest**, **Customer**, **Partner**, **Admin**). Hệ thống được thiết kế theo kiến trúc **Microservices** gồm **API Gateway** và **3 dịch vụ nghiệp vụ độc lập** (`core-business-service`, `ai-service`, `tracking-service`), giao tiếp bất đồng bộ qua **Transactional Outbox + RabbitMQ** và giao tiếp đồng bộ nội bộ có bảo vệ bằng **Resilience4j (`CircuitBreaker`, `Retry`, `TimeLimiter`)** kèm **`X-Internal-Token`** và **`X-Request-Id`**.

> **Lưu trữ lịch sử Monolith:** Trạng thái cuối cùng của nhánh Monolith trước khi gỡ bỏ thư mục `backend/` được đánh dấu tại git tag **`monolith-final`**.

---

## 2. Kiến trúc Microservices & Sơ đồ Mermaid

### 2.1. Sơ đồ Kiến trúc Tổng thể

```mermaid
flowchart TB
    Browser["Frontend SPA\n(React 19 + TypeScript + Vite)\nPort 5173"]

    subgraph PublicZone ["Điểm vào duy nhất (Published Port)"]
        Gateway["api-gateway\n(Spring Cloud Gateway 2025.1.4)\nPort 8080\n• Verify JWT (JWT_SECRET)\n• Strip spoofed headers\n• Block /internal/** (403)\n• Attach X-User-Id, X-User-Role, X-Request-Id"]
    end

    subgraph InternalNet ["Mạng nội bộ Docker (mego_internal_net - Không publish port ứng dụng)"]
        Core["core-business-service\n(Spring Boot 4.1.1 + Spring Modulith 2.1.1)\nPort 8081 (Internal)\n• 12 Domain Modules\n• Transactional Outbox\n• Internal API (/internal/api/**)"]
        AI["ai-service\n(Spring Boot 4.0.9 + Spring AI 2.0.2)\nPort 8082 (Internal)\n• Anti-Hallucination RAG\n• 4-Chunk SHA-256 Vector Sync\n• Resilience4j CircuitBreaker/Retry/Timeout"]
        Tracking["tracking-service\n(Spring Boot 4.0.9)\nPort 8083 (Internal)\n• User & Guest Activity Tracking\n• Popular Hotels & Overview Analytics"]

        MariaDB[("MariaDB 11.7\nmego_hotel_system\n(Relational + Outbox)")]
        PostgresAI[("PostgreSQL 16 + pgvector\nmego_ai_db\n(vector(768) + HNSW Index)")]
        Redis[("Redis 7\n(Recent N Messages +\nQuery Embedding Cache)")]
        MongoDB[("MongoDB 7.0\nmego_tracking\n(Events + TTL Index)")]
        RabbitMQ[["RabbitMQ 3.13\nmego.events.exchange\n+ DLQ (mego.ai.dlq,\nmego.tracking.booking.dlq)"]]
    end

    Gemini["Google Gemini API\n(gemini-2.5-flash &\ngemini-embedding-001)"]

    Browser <-->|"HTTP /api/**, /uploads/**"| Gateway
    Gateway -->|"/api/chat/**\n/api/hotels/vector-search/**"| AI
    Gateway -->|"/api/tracking/**"| Tracking
    Gateway -->|"/api/** (còn lại)\n/uploads/**"| Core

    Core <-->|"JPA / JDBC"| MariaDB
    Core -->|"OutboxPublisherScheduler\n(HOTEL_CHANGED,\nBOOKING_CONFIRMED,\nCANCEL_BOOKING)"| RabbitMQ

    RabbitMQ -->|"HOTEL_CHANGED only"| AI
    RabbitMQ -->|"BOOKING_CONFIRMED,\nCANCEL_BOOKING"| Tracking

    AI <-->|"REST /internal/api/**\n+ X-Internal-Token\n+ X-Request-Id\n(Resilience4j)"| Core
    AI <-->|"Flyway + pgvector (<=>)"| PostgresAI
    AI <-->|"Conversation Memory &\nQuery Cache"| Redis
    AI <-->|"REST v1beta"| Gemini

    Tracking <-->|"Spring Data MongoDB"| MongoDB
```

### 2.2. Luồng Đồng bộ Embedding Bất đồng bộ & Chống Ảo giác RAG

```mermaid
sequenceDiagram
    autonumber
    participant Partner as Partner / Admin
    participant GW as api-gateway (:8080)
    participant Core as core-business-service (:8081)
    participant MQ as RabbitMQ (mego.events.exchange)
    participant AI as ai-service (:8082)
    participant PG as PostgreSQL pgvector

    Partner->>GW: PUT /api/partner/hotels/{id} (hoặc thêm/sửa RoomType)
    GW->>Core: Forward + X-User-Id, X-User-Role, X-Request-Id
    Core->>Core: Lưu Hotel/RoomType + Ghi outbox_events (HOTEL_CHANGED) trong CÙNG Transaction
    Core-->>MQ: OutboxPublisherScheduler publish HOTEL_CHANGED (kèm eventId)
    MQ-->>AI: Deliver tới mego.ai.hotel-changed.queue
    AI->>PG: Kiểm tra eventId trong bảng processed_events (Idempotent)
    AI->>Core: GET /internal/api/hotels/{id} (Header: X-Internal-Token, X-Request-Id)
    AI->>AI: Chia 4 chunks (PROFILE, AMENITIES, ROOM_CATALOG, POLICIES) & tính SHA-256 contentHash
    AI->>PG: Chỉ gọi gemini-embedding-001 (768d) cho chunk có SHA-256 thay đổi & Upsert vào hotel_vector_chunks
```

---

## 3. Quyết định Phiên bản Công nghệ (Hybrid Stack Rationale)

Dự án áp dụng chiến lược **Hybrid Spring Boot Stack** dựa trên độ tương thích chính thức (GA) trên Maven Central mà **không cần tắt bộ kiểm tra tương thích (`compatibility-verifier`)**:

| Dịch vụ | Phiên bản Spring Boot | Thư viện đi kèm | Lý do kỹ thuật |
| :--- | :---: | :--- | :--- |
| **`core-business-service`** | **`4.1.1`** | `spring-modulith:2.1.1`, MariaDB `11.7`, Spring Data JPA, Spring AMQP | Giữ nguyên nền tảng `Spring Boot 4.1.1` và cấu trúc 12 module `Spring Modulith` đã ổn định của hệ thống lõi, bảo toàn 100% logic nghiệp vụ và kiểm thử `ModularityTests`. |
| **`api-gateway`** | **`4.0.9`** *(4.0.x GA mới nhất)* | `spring-cloud-dependencies:2025.1.4` (`spring-cloud-starter-gateway-server-webflux`) | Bản phát hành GA của `Spring Cloud 2025.1.4` hỗ trợ chính thức dòng `Spring Boot 4.0.x` mà không cần tắt `spring.cloud.compatibility-verifier`. |
| **`ai-service`** | **`4.0.9`** *(4.0.x GA mới nhất)* | `spring-ai-bom:2.0.2`, `pgvector:pg16`, Redis `7`, Resilience4j `2.3.0` | Tương thích hoàn toàn với `Spring AI 2.0.2 (GA)` và đồng nhất dòng `4.0.9` với các microservice mới. |
| **`tracking-service`** | **`4.0.9`** *(4.0.x GA mới nhất)* | Spring Data MongoDB, Spring AMQP | Đồng nhất dòng `Spring Boot 4.0.9` với `api-gateway` và `ai-service`. |

---

## 4. Bảng Hợp đồng API & Sự kiện giữa các Service

### 4.1. Định tuyến tại `api-gateway` (Cổng `8080`)

| Đường dẫn Public | Dịch vụ đích nội bộ | Yêu cầu JWT | Ghi chú bảo mật tại Gateway |
| :--- | :--- | :---: | :--- |
| `/api/chat`, `/api/chat/health` | `ai-service:8082` | Không bắt buộc (nếu có sẽ gắn `X-User-Id`) | Luôn xoá `X-User-Id`, `X-User-Role`, `X-Internal-Token` do client tự gửi; gắn `X-Request-Id` |
| `/api/chat/book` | `ai-service:8082` | **Bắt buộc (`Bearer JWT`)** | Gateway xác thực JWT và gắn `X-User-Id`; `ai-service` lấy `userId` từ header này |
| `/api/hotels/vector-search/**` | `ai-service:8082` | Không bắt buộc | Tìm kiếm ngữ nghĩa `pgvector` & đồng bộ backfill có throttle |
| `/api/tracking/events` | `tracking-service:8083` | Không bắt buộc | Hỗ trợ cả khách đã đăng nhập (`X-User-Id`) và khách vãng lai (`anonymousId`) |
| `/api/tracking/stats/**` | `tracking-service:8083` | **Bắt buộc (`ADMIN`)** | Gateway trả `403 Forbidden` nếu role khác `ADMIN` |
| `/api/tracking/users/{userId}/recent-views` | `tracking-service:8083` | **Bắt buộc (Chính chủ / `ADMIN`)** | Gateway kiểm tra `userId` trong JWT khớp `{userId}` hoặc role là `ADMIN` |
| `/api/**` *(còn lại)*, `/uploads/**` | `core-business-service:8081` | Tuỳ endpoint | Toàn bộ nghiệp vụ Auth, Hotel, Room, Booking, Payment, Partner, Admin, Customer |
| `/internal/**` | **Chặn tại Gateway (`403 Forbidden`)** | — | Tuyệt đối không route `/internal/**` từ bên ngoài vào mạng nội bộ |

### 4.2. Internal REST API (`ai-service` → `core-business-service`)

Tất cả các endpoint dưới đây chỉ lắng nghe trong mạng nội bộ `mego_internal_net` tại `http://core-business-service:8081` và bắt buộc phải có header **`X-Internal-Token`** (so sánh hằng thời gian `MessageDigest.isEqual`):

| Method & Path | Người gọi | Mục đích | Cơ chế Bảo vệ & Resilience |
| :--- | :--- | :--- | :--- |
| `GET /internal/api/hotels` | `ai-service` | Lấy danh sách khách sạn đang hoạt động kèm phòng & chính sách để backfill vector | `X-Internal-Token`, `X-Request-Id`, Resilience4j `Retry` + `CircuitBreaker` + `TimeLimiter` |
| `GET /internal/api/hotels/{id}` | `ai-service` | Lấy chi tiết 1 khách sạn khi nhận sự kiện `HOTEL_CHANGED` | `X-Internal-Token`, `X-Request-Id`, Resilience4j |
| `POST /internal/api/hotels/realtime-context` | `ai-service` | Lấy phòng trống thực tế và giá theo ngày (`VERIFIED_CONTEXT`) cho RAG | `X-Internal-Token`, `X-Request-Id`, Safe Fallback sang metadata `pgvector` khi Core chậm/lỗi |
| `POST /internal/api/bookings/chat-book` | `ai-service` | Đặt phòng nhanh từ Chatbox (nhận `userId` từ header `X-User-Id`) | `X-Internal-Token`, `X-User-Id`, `X-Request-Id`, ghi Outbox `BOOKING_CONFIRMED` |

### 4.3. Hợp đồng Sự kiện Bất đồng bộ (Transactional Outbox → RabbitMQ `mego.events.exchange`)

| Routing Key (`eventType`) | Nguồn phát (`core-business-service`) | Consumer lắng nghe | Queue & Dead-Letter Queue (DLQ) | Cơ chế Idempotency |
| :--- | :--- | :--- | :--- | :--- |
| **`HOTEL_CHANGED`** | Khi tạo/sửa/xoá khách sạn, tiện ích, chính sách hoặc loại phòng (**không** phát khi giá/tồn kho theo ngày thay đổi) | `ai-service` *(chỉ nghe sự kiện này)* | Queue: `mego.ai.hotel-changed.queue`<br>DLQ: `mego.ai.dlq` | Bảng `processed_events` (`event_id` unique) trên PostgreSQL |
| **`BOOKING_CONFIRMED`** | Khi đặt phòng / thanh toán thành công (gồm cả checkout web & chat-book) | `tracking-service` | Queue: `mego.tracking.booking.queue`<br>DLQ: `mego.tracking.booking.dlq` | Unique index `eventId` trên collection `tracking_events` (MongoDB) |
| **`CANCEL_BOOKING`** | Khi khách hàng, đối tác hoặc admin huỷ đơn đặt phòng | `tracking-service` | Queue: `mego.tracking.booking.queue`<br>DLQ: `mego.tracking.booking.dlq` | Unique index `eventId` trên collection `tracking_events` (MongoDB) |

---

## 5. Biến môi trường (`.env.example`)

Sao chép `.env.example` thành `.env` (và `infrastructure/.env`) trước khi chạy:

| Biến môi trường | Dịch vụ sử dụng | Mô tả |
| :--- | :--- | :--- |
| `JWT_SECRET` | `api-gateway`, `core-business-service` | Khóa bí mật ký & xác thực JWT dùng chung (tối thiểu 32 ký tự, không hard-code) |
| `INTERNAL_API_TOKEN` | `core-business-service`, `ai-service` | Token bảo mật cho các lời gọi nội bộ `/internal/api/**` |
| `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | `mariadb`, `core-business-service` | Thông tin kết nối MariaDB 11.7 |
| `AI_DB_NAME`, `AI_DB_USER`, `AI_DB_PASSWORD` | `postgres-ai`, `ai-service` | Thông tin kết nối PostgreSQL 16 (`pgvector`) |
| `AI_BACKFILL_THROTTLE_MS` | `ai-service` | Độ trễ (ms) giữa các lần gọi Gemini Embedding khi backfill (mặc định `250ms`) |
| `MONGODB_URI` | `tracking-service` | Chuỗi kết nối MongoDB 7.0 (`mongodb://mongodb:27017/mego_tracking`) |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | `rabbitmq`, `core`, `ai`, `tracking` | Tài khoản kết nối RabbitMQ 3.13 |
| `GEMINI_API_KEY` | `ai-service` | API Key của Google Gemini (`gemini-2.5-flash` & `gemini-embedding-001`) |
| `APP_CORS_ALLOWED_ORIGINS` | `api-gateway`, `core-business-service` | Danh sách Origin được phép gọi qua CORS |

---

## 6. Hướng dẫn Khởi chạy & Kiểm thử

### 6.1. Khởi chạy toàn hệ thống bằng Docker Compose (1 lệnh duy nhất)

```bash
# 1. Tạo file .env từ mẫu (tuỳ chọn, docker-compose đã có giá trị mặc định an toàn cho môi trường dev)
cp .env.example .env
cp .env.example infrastructure/.env

# 2. Khởi chạy toàn bộ 11 container của hệ thống Microservices
docker compose -f infrastructure/docker-compose.yml up -d --build
```

- **Giao diện Web (Frontend):** `http://localhost:5173`
- **API Gateway (Điểm vào duy nhất):** `http://localhost:8080`
- **RabbitMQ Management UI:** `http://localhost:15672`
- **Mailpit Web UI (xem OTP email):** `http://localhost:8025`

### 6.2. Tài khoản Mẫu (Được tự động khởi tạo bởi `CoreDataSeeder`)

| Vai trò | Email | Mật khẩu |
| :--- | :--- | :--- |
| **Customer** | `customer@mego.vn` | `Customer@123` |
| **Partner (Đã duyệt)** | `partner@mego.vn` | `Partner@123` |
| **Admin** | `admin@mego.vn` | `Admin@123` |

### 6.3. Chạy Kiểm thử Tự động cho từng Microservice

```bash
# Kiểm tra kiến trúc Spring Modulith, Outbox, Internal API và Security của Core
mvn -f core-business-service/pom.xml test

# Kiểm tra định tuyến, JWT Filter, RBAC và Correlation ID của API Gateway
mvn -f api-gateway/pom.xml test

# Kiểm tra 4-chunk SHA-256 caching, Idempotent Consumer, RAG Fallback & Resilience4j của AI Service
mvn -f ai-service/pom.xml test

# Kiểm tra Event Validation, RBAC Analytics và Idempotent Booking Consumer của Tracking Service
mvn -f tracking-service/pom.xml test
```

---

## 7. Cấu trúc Thư mục Dự án

```text
MEGO–Multi-Vendor-Hotel-Booking-Platform/
├── api-gateway/                    # Spring Cloud Gateway (Spring Boot 4.0.9 + Spring Cloud 2025.1.4)
├── core-business-service/          # Core Business (Spring Boot 4.1.1 + Spring Modulith 2.1.1 + MariaDB)
├── ai-service/                     # AI & RAG Service (Spring Boot 4.0.9 + Spring AI 2.0.2 + pgvector + Redis)
├── tracking-service/               # Behavioral Tracking Service (Spring Boot 4.0.9 + MongoDB + RabbitMQ)
├── frontend/                       # React 19 + TypeScript + Vite + Nginx
├── infrastructure/
│   ├── docker-compose.yml          # Điều phối toàn bộ hệ thống Microservices & mạng nội bộ
│   └── .env.example                # Mẫu biến môi trường cho Docker Compose
├── docs/                           # Tài liệu phân tích & thiết kế hệ thống
├── .env.example                    # Mẫu biến môi trường gốc
├── DOCKER_GUIDE.md                 # Hướng dẫn vận hành Docker Compose
├── PROJECT_OVERVIEW.md             # Hồ sơ tổng quan kiến trúc & chi tiết kỹ thuật
└── README.md                       # Tài liệu hướng dẫn chính
```

---

## 8. Các hạn chế đã biết & Lưu ý vận hành

1. **Yêu cầu đăng nhập lại đối với JWT Token cũ:**
   - Các token phát hành ở phiên bản Monolith cũ không chứa claim `userId`. `api-gateway` bắt buộc claim `userId` để gắn header `X-User-Id` chống giả mạo, do đó người dùng giữ token cũ trong `localStorage` cần đăng nhập lại một lần.
2. **Giới hạn tần suất (Rate Limit) của Google Gemini API:**
   - Gói miễn phí của Google Gemini có giới hạn RPM (Requests Per Minute). `ai-service` đã giảm thiểu tối đa nhờ: (a) bộ lọc SHA-256 `contentHash` chỉ gọi lại embedding cho chunk thực sự thay đổi, (b) cache query embedding trên Redis, (c) cấu hình `AI_BACKFILL_THROTTLE_MS` (mặc định `250ms`), và (d) cơ chế Deterministic Semantic Vector Fallback khi không có `GEMINI_API_KEY` hoặc vượt quota.
3. **Lưu trữ File Upload cục bộ trên `core-business-service`:**
   - Ảnh tải lên (`/uploads/**`) hiện được lưu tại thư mục cục bộ của `core-business-service` và định tuyến qua `api-gateway`. Khi mở rộng nhiều replica cho `core-business-service`, cần chuyển sang Object Storage dùng chung (như S3/MinIO).

---

## 9. Đội ngũ thực hiện & Thông tin học thuật

- **Đề tài:** Xây dựng hệ thống website giới thiệu cơ sở vật chất và đặt phòng trực tuyến MeGo
- **Đơn vị:** Trường Đại học Công nghiệp TP. Hồ Chí Minh (IUH)
- **Giảng viên hướng dẫn:** TS. Nguyễn Vũ Lâm
- **Nhóm thực hiện (Nhóm 3):**
  1. Nguyễn Nam Trung Nguyên (`23640731`)
  2. Trương Trần Hùng (`23653111`)
  3. Chìu Kim Thi (`23633041`)
  4. Huỳnh Minh Khánh (`23659841`)
  5. Dương Vân Anh (`23652611`)
