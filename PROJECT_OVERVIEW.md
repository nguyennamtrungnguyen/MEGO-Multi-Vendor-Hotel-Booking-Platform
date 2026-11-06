# TỔNG QUAN & PHÂN TÍCH CHI TIẾT KIẾN TRÚC DỰ ÁN MEGO – MULTI-VENDOR HOTEL BOOKING PLATFORM

> **Tài liệu đặc tả kiến trúc Microservices toàn diện:** Giải thích chi tiết từng Service làm gì, sử dụng cơ sở dữ liệu nào, có cấu trúc thư mục ra sao, và chức năng cụ thể của từng file mã nguồn trong dự án để bất kỳ thành viên hoặc người đọc mới nào cũng có thể nắm bắt ngay lập tức.

---

## MỤC LỤC
1. [Giới thiệu Dự án & Bài toán Nghiệp vụ](#1-giới-thiệu-dự-án--bài-toán-nghiệp-vụ)
2. [Kiến trúc Tổng thể Microservices & Sơ đồ Luồng Dữ liệu](#2-kiến-trúc-tổng-thể-microservices--sơ-đồ-luồng-dữ-liệu)
3. [Phân tích Chi tiết Service 1: `api-gateway` (Cổng Giao tiếp & Bảo mật Biên)](#3-phân-tích-chi-tiết-service-1-api-gateway)
4. [Phân tích Chi tiết Service 2: `core-business-service` (Nghiệp vụ Cốt lõi & Transactional Outbox)](#4-phân-tích-chi-tiết-service-2-core-business-service)
5. [Phân tích Chi tiết Service 3: `ai-service` (Trợ lý AI, Vector Search `pgvector` & RAG Chống Ảo giác)](#5-phân-tích-chi-tiết-service-3-ai-service)
6. [Phân tích Chi tiết Service 4: `tracking-service` (Thu thập Hành vi & Phân tích Thời gian thực)](#6-phân-tích-chi-tiết-service-4-tracking-service)
7. [Phân tích Chi tiết Service 5: `frontend` (Ứng dụng Giao diện React 19 + TypeScript)](#7-phân-tích-chi-tiết-service-5-frontend)
8. [Phân tích Chi tiết `infrastructure` (Docker Compose 11 Containers Chạy 1 Lệnh)](#8-phân-tích-chi-tiết-infrastructure-docker-compose-11-containers)
9. [Hợp đồng Giao tiếp Liên Dịch vụ (Internal REST API & RabbitMQ Events)](#9-hợp-đồng-giao-tiếp-liên-dịch-vụ-internal-rest-api--rabbitmq-events)

---

## 1. Giới thiệu Dự án & Bài toán Nghiệp vụ

### 1.1. Mô hình Hoạt động
**MeGo (Multi-Vendor Hotel Booking Platform)** là nền tảng đặt phòng khách sạn trực tuyến đa đối tác (**Multi-Vendor Direct Booking**), kết nối trực tiếp khách du lịch với hàng trăm chủ khách sạn/resort trên cùng một sàn giao dịch thống nhất. Hệ thống phục vụ 4 phân hệ người dùng:
- **Guest (Khách vãng lai):** Tìm kiếm khách sạn theo bộ lọc truyền thống hoặc tìm kiếm ngữ nghĩa bằng AI (Vector Search), xem chi tiết phòng, trò chuyện với trợ lý ảo AI; hành vi được theo dõi ẩn danh qua `anonymousId`.
- **Customer (Khách hàng thành viên):** Đăng ký/đăng nhập (xác thực OTP email), đặt phòng trực tuyến hoặc đặt phòng trực tiếp ngay trong khung Chat AI, áp dụng voucher/điểm thưởng hạng thẻ **MeGo Club**, thanh toán, huỷ phòng, lưu danh sách yêu thích (`Wishlist`), viết đánh giá (`Review`).
- **Partner (Đối tác chủ khách sạn):** Đăng ký cơ sở lưu trú (Onboarding), quản lý hồ sơ khách sạn, thiết lập hạng phòng (`RoomType`), phòng vật lý (`Room`), lịch giá & tồn kho theo từng ngày (`RoomInventory`), quản lý đơn đặt phòng, tạo khuyến mãi riêng, yêu cầu đối soát & rút tiền (`Payout`), gửi phiếu hỗ trợ (`SupportTicket`).
- **Admin (Quản trị viên toàn sàn):** Phê duyệt hồ sơ đối tác & khách sạn, quản lý tài khoản & phân quyền động (`AdminRole`), kiểm duyệt đánh giá, quản lý chiến dịch khuyến mãi toàn sàn, duyệt lệnh chi trả (`Payout`), theo dõi nhật ký kiểm toán (`AuditLog`) và xem thống kê hành vi người dùng từ `tracking-service`.

### 1.2. Thông tin Học thuật & Đội ngũ Phát triển
- **Đề tài:** Xây dựng hệ thống website giới thiệu cơ sở vật chất và đặt phòng trực tuyến MeGo
- **Đơn vị:** Trường Đại học Công nghiệp TP. Hồ Chí Minh (IUH)
- **Giảng viên hướng dẫn:** TS. Nguyễn Vũ Lâm
- **Nhóm thực hiện (Nhóm 3):**
  1. Nguyễn Nam Trung Nguyên – `23640731`
  2. Trương Trần Hùng – `23653111`
  3. Chìu Kim Thi – `23633041`
  4. Huỳnh Minh Khánh – `23659841`
  5. Dương Vân Anh – `23652611`

---

## 2. Kiến trúc Tổng thể Microservices & Sơ đồ Luồng Dữ liệu

Dự án đã được nâng cấp hoàn chỉnh từ kiến trúc **Modular Monolith** (được lưu giữ nguyên trạng tại git tag `monolith-final`) sang kiến trúc **Microservices** gồm **1 API Gateway + 3 Microservices chuyên biệt + 1 Frontend SPA**, áp dụng nguyên lý **Database-per-Service** và đồng bộ sự kiện qua **Transactional Outbox + RabbitMQ**.

### 2.1. Bảng Tổng hợp Các Dịch vụ trong Hệ thống

| Dịch vụ | Thư mục | Cổng Nội bộ | Cổng Public | Stack Công nghệ & Phiên bản | Cơ sở Dữ liệu Riêng |
| :--- | :--- | :---: | :---: | :--- | :--- |
| **`api-gateway`** | `api-gateway/` | `8080` | **`8080`** | Java 21, **Spring Boot `4.0.9`**, **Spring Cloud Gateway `2025.1.4`** (Reactive WebFlux) | *Stateless* (Không lưu DB) |
| **`core-business-service`** | `core-business-service/` | `8081` | *Ẩn* | Java 21, **Spring Boot `4.1.1`**, **Spring Modulith `2.1.1`**, Spring Data JPA, Spring AMQP | **MariaDB `11.7`** (`mego_hotel_system`) |
| **`ai-service`** | `ai-service/` | `8082` | *Ẩn* | Java 21, **Spring Boot `4.0.9`**, **Spring AI `2.0.2`**, Flyway, **Resilience4j `2.3.0`** | **PostgreSQL `16` + `pgvector`** (`mego_ai_db`) & **Redis `7`** |
| **`tracking-service`** | `tracking-service/` | `8083` | *Ẩn* | Java 21, **Spring Boot `4.0.9`**, Spring Data MongoDB, Spring AMQP | **MongoDB `7.0`** (`mego_tracking`) |
| **`frontend`** | `frontend/` | `80` | **`5173`** | **React `19.2.8`**, **TypeScript**, **Vite `8`**, **Tailwind CSS v4**, **MUI**, Nginx | Browser `localStorage` |

> **Lý do chọn chiến lược phiên bản lai (Hybrid Spring Boot `4.1.1` + `4.0.9`):**
> - `core-business-service` giữ nguyên **Spring Boot `4.1.1` + Spring Modulith `2.1.1`** để đảm bảo tương thích 100% với 12 module nghiệp vụ hiện hữu và giữ bộ kiểm thử kiến trúc `ModularityTests` xanh tuyệt đối.
> - `api-gateway`, `ai-service`, `tracking-service` sử dụng **Spring Boot `4.0.9`** để tương thích GA chính thức trên Maven Central với **Spring Cloud `2025.1.4`** và **Spring AI `2.0.2`** mà không cần tắt bộ kiểm tra tương thích (`spring.cloud.compatibility-verifier`).

### 2.2. Sơ đồ Kiến trúc Tổng thể (Mermaid)

```mermaid
flowchart LR
    subgraph Client ["Tầng Giao diện (Client)"]
        FE["React 19 Frontend\n(Host Port :5173 -> Nginx :80)"]
    end

    subgraph Edge ["Tầng Biên (Host Port :8080)"]
        GW["api-gateway (:8080)\nJWT Verify + Chống giả mạo Header\n+ Gắn X-User-* & X-Request-Id"]
    end

    subgraph Internal ["Mạng Nội bộ Docker (mego_internal_net — Không mở port microservice ra Host)"]
        Core["core-business-service (:8081)\nSpring Modulith (12 Modules)\n+ Transactional Outbox"]
        AI["ai-service (:8082)\nSpring AI 2.0.2 + Gemini 2.5 Flash\n+ Resilience4j CircuitBreaker"]
        Track["tracking-service (:8083)\n6 Modules Tracking & Analytics"]

        MariaDB[("MariaDB 11.7\n(27 bảng nghiệp vụ +\noutbox_events)")]
        PG[("PostgreSQL 16 + pgvector\n(conversations, chat_messages,\nhotel_vector_chunks,\nprocessed_events)")]
        Redis[("Redis 7\n(Bộ nhớ ngắn hạn N câu chat\n+ Cache Vector Query)")]
        Mongo[("MongoDB 7.0\n(tracking_events + TTL 90 ngày)")]
        MQ[["RabbitMQ 3.13\nmego.events.exchange"]]
    end

    FE -->|"HTTP /api/**\nBearer JWT / X-Anonymous-Id"| GW
    GW -->|"/api/chat/**\n/api/hotels/vector-search/**\n/api/ai/**"| AI
    GW -->|"/api/tracking/**"| Track
    GW -->|"/api/**, /uploads/**"| Core

    Core --> MariaDB
    Core -->|"OutboxPublisherScheduler"| MQ
    MQ -->|"HOTEL_CHANGED"| AI
    MQ -->|"BOOKING_CONFIRMED\nCANCEL_BOOKING"| Track

    AI -->|"/internal/api/**\n(X-Internal-Token + X-Request-Id)"| Core
    AI --> PG
    AI --> Redis
    Track --> Mongo
```

---

## 3. Phân tích Chi tiết Service 1: `api-gateway`

### 3.1. Chức năng & Vai trò
`api-gateway` là **điểm vào duy nhất (Single Entry Point)** ở cổng `8080` cho toàn bộ yêu cầu từ Frontend hoặc ứng dụng bên ngoài. Service này chịu trách nhiệm:
1. **Chặn truy cập trái phép vào API nội bộ:** Mọi request từ bên ngoài có đường dẫn `/internal/**` đều bị chặn ngay lập tức với mã `403 Forbidden`.
2. **Chống giả mạo định danh (Header Sanitization):** Xoá bỏ hoàn toàn các header `X-User-Id`, `X-User-Email`, `X-User-Role`, `X-Internal-Token` nếu client cố tình tự gửi lên.
3. **Xác thực JWT tập trung & Phân quyền RBAC tại biên:** Giải mã và kiểm tra chữ ký HMAC-SHA256 của JWT bằng `JWT_SECRET` dùng chung với Core; kiểm tra quyền truy cập theo đường dẫn (`/api/admin/**` và `/api/tracking/stats/**` yêu cầu `ROLE_ADMIN`; `/api/partner/**` yêu cầu `ROLE_PARTNER`/`ROLE_ADMIN`; `/api/chat/book` bắt buộc đăng nhập).
4. **Lan truyền Định danh & Correlation ID:** Sau khi xác thực hợp lệ, gắn `X-User-Id`, `X-User-Email`, `X-User-Role` và mã vết `X-Request-Id` xuống các microservice phía sau.
5. **Quản lý CORS tập trung:** Cấu hình `CorsWebFilter` tại một nơi duy nhất để tránh trùng lặp header CORS.

### 3.2. Cấu trúc Thư mục & Chức năng Từng File trong `api-gateway/`

```text
api-gateway/
├── Dockerfile                                               # Đóng gói Multi-stage Maven JDK 21 -> JRE 21 Alpine (cổng 8080)
├── pom.xml                                                  # Khai báo Spring Boot 4.0.9, Spring Cloud Gateway 2025.1.4, JJWT
└── src/
    ├── main/
    │   ├── java/com/mego/gateway/
    │   │   ├── ApiGatewayApplication.java                   # Điểm khởi chạy ứng dụng Spring Cloud Gateway
    │   │   ├── config/
    │   │   │   └── GatewayRoutesConfig.java                 # Định nghĩa bảng định tuyến (RouteLocator) & CORS tập trung
    │   │   └── security/
    │   │       └── JwtAuthenticationGlobalFilter.java       # GlobalFilter xác thực JWT, lọc header giả mạo, gắn X-Request-Id
    │   └── resources/
    │       └── application.yml                              # Cấu hình cổng 8080, URI tới 3 service đích, định dạng log MDC
    └── test/
        └── java/com/mego/gateway/
            └── ApiGatewayTests.java                         # 7 kịch bản test: chặn /internal/**, chống giả mạo header, RBAC, định tuyến
```

| Tên File | Đường dẫn | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`ApiGatewayApplication.java`** | `src/main/java/com/mego/gateway/ApiGatewayApplication.java` | Class `@SpringBootApplication` khởi chạy `api-gateway`. |
| **`GatewayRoutesConfig.java`** | `src/main/java/com/mego/gateway/config/GatewayRoutesConfig.java` | Khai báo bean `RouteLocator` định tuyến: `/api/chat/**`, `/api/hotels/vector-search/**`, `/api/ai/**` sang `ai-service:8082`; `/api/tracking/**` sang `tracking-service:8083`; `/api/**` và `/uploads/**` sang `core-business-service:8081`. Đồng thời cấu hình `CorsWebFilter` tập trung. |
| **`JwtAuthenticationGlobalFilter.java`** | `src/main/java/com/mego/gateway/security/JwtAuthenticationGlobalFilter.java` | Thực thi ở độ ưu tiên cao nhất (`Ordered.HIGHEST_PRECEDENCE`): (1) Sinh hoặc giữ nguyên `X-Request-Id`, (2) Chặn `/internal/**` trả `403`, (3) Xoá các header `X-User-*` từ client, (4) Xác thực chữ ký JWT và trích xuất `userId`, `email`, `authorities` để gắn vào header chuyển tiếp. |
| **`application.yml`** | `src/main/resources/application.yml` | Khai báo biến môi trường `JWT_SECRET`, `CORE_SERVICE_URI`, `AI_SERVICE_URI`, `TRACKING_SERVICE_URI`, mở endpoint `/actuator/health` và mẫu log `[req:%X{requestId:-none}]`. |
| **`ApiGatewayTests.java`** | `src/test/java/com/mego/gateway/ApiGatewayTests.java` | Kiểm thử tích hợp với `WebTestClient`: xác nhận client gửi `X-User-Id: 999` giả mạo bị loại bỏ, `/internal/api/hotels` bị chặn `403`, token hợp lệ được gắn đúng header và chuyển tới đúng service. |

---

## 4. Phân tích Chi tiết Service 2: `core-business-service`

### 4.1. Chức năng & Vai trò
`core-business-service` là **trái tim giao dịch (Transactional Core)** của toàn hệ thống, chạy trên cổng nội bộ `8081` với **MariaDB 11.7**. Bên trong service này áp dụng kiến trúc **Spring Modulith** gồm **12 module nghiệp vụ độc lập** (đã tách hoàn toàn module `chat` và bảng `hotel_embeddings` sang `ai-service`):
- Đảm bảo tính toàn vẹn ACID khi đặt phòng, giữ chỗ, trừ tồn kho phòng theo ngày, áp dụng mã giảm giá và thanh toán.
- Đảm bảo phát sự kiện tin cậy (**Transactional Outbox Pattern**): mỗi khi khách sạn thay đổi (`HOTEL_CHANGED`) hoặc đơn đặt phòng được xác nhận/huỷ (`BOOKING_CONFIRMED`, `CANCEL_BOOKING`), sự kiện được ghi vào bảng `outbox_events` trong **cùng một transaction MariaDB** với nghiệp vụ chính, sau đó được `OutboxPublisherScheduler` đẩy lên RabbitMQ.
- Cung cấp các **Internal REST API (`/internal/api/**`)** được bảo vệ bằng khoá bí mật `X-Internal-Token` để `ai-service` lấy chi tiết khách sạn, kiểm tra phòng trống/giá thực tế theo thời gian thực (`realtime-context`), và thực hiện đặt phòng từ khung chat (`chat-book`).

### 4.2. Cấu trúc 12 Module Spring Modulith trong `core-business-service/`

```text
core-business-service/
├── Dockerfile                                               # Multi-stage Maven JDK 21 -> JRE 21 Alpine + quyền thư mục /app/uploads
├── pom.xml                                                  # Spring Boot 4.1.1, Spring Modulith 2.1.1, MariaDB, RabbitMQ, JJWT
└── src/
    ├── main/java/com/mego/backend/
    │   ├── BackendApplication.java                          # Điểm khởi chạy Core (@EnableScheduling cho OutboxPublisherScheduler)
    │   ├── admin/                                           # [Module 1] Quản trị toàn sàn (10 Controllers, 10 Services, 2 Entities)
    │   ├── auth/                                            # [Module 2] Xác thực, OTP, cấp phát JWT (AuthController, AuthService, EmailService)
    │   ├── booking/                                         # [Module 3] Quản lý đơn đặt phòng (Booking, BookingEvent, BookingSurcharge)
    │   ├── customer/                                        # [Module 4] Nghiệp vụ khách hàng (Đặt/huỷ phòng, Wishlist, Voucher, Điểm thưởng)
    │   ├── hotel/                                           # [Module 5] Khách sạn, Điểm đến, Tiện ích, Chính sách & phát HotelChangedEvent
    │   ├── inventory/                                       # [Module 6] Hạng phòng (RoomType), Phòng vật lý (Room), Lịch giá & tồn kho (RoomInventory)
    │   ├── notification/                                    # [Module 7] Định nghĩa loại thông báo hệ thống
    │   ├── partner/                                         # [Module 8] Cổng đối tác chủ khách sạn (4 Controllers, 10 Services, 6 Entities)
    │   ├── payment/                                         # [Module 9] Quản lý thanh toán, hoàn tiền & lệnh rút tiền đối tác (Payout)
    │   ├── promotion/                                       # [Module 10] Voucher khuyến mãi & Hạng thẻ hội viên (MemberTier)
    │   ├── review/                                          # [Module 11] Đánh giá khách sạn & phản hồi từ chủ khách sạn
    │   └── shared/                                          # [Module 12 - Open Module] Bảo mật, Transactional Outbox, Internal API, Upload file
    └── test/java/com/mego/backend/
        ├── BackendApplicationTests.java                     # Kiểm thử khởi tạo ApplicationContext
        ├── ModularityTests.java                             # Kiểm thử ranh giới kiến trúc 12 module Spring Modulith
        ├── shared/outbox/OutboxAndInternalApiTest.java      # Kiểm thử Transactional Outbox & bảo mật /internal/api/**
        └── shared/security/JwtAndGatewayAuthTest.java       # Kiểm thử xác thực qua Header Gateway (X-User-*) & tương thích ngược JWT
```

### 4.3. Phân tích Chi tiết Chức năng Từng Module & File Quan trọng trong `core-business-service`

#### A. Module `shared` (Open Module — Bảo mật, Outbox, Internal API & Tiện ích dùng chung)
| Tên File | Đường dẫn trong `com/mego/backend/shared/` | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`AppConfig.java`** | `config/AppConfig.java` | Cấu hình `SecurityFilterChain`: cho phép nhận định danh từ Gateway (`GatewayHeaderAuthFilter`) hoặc JWT Bearer (`JwtTokenValidator`), bảo vệ `/internal/**` bằng `InternalApiTokenFilter`, phân quyền `/api/admin/**` và `/api/partner/**`. |
| **`JwtProvider.java`** | `security/JwtProvider.java` | Ký và phát hành JWT chuẩn HMAC-SHA256 chứa các claim `userId`, `email`, `authorities` từ biến môi trường `JWT_SECRET`. |
| **`JwtTokenValidator.java`** | `security/JwtTokenValidator.java` | Filter đọc header `X-User-Id`, `X-User-Email`, `X-User-Role` do `api-gateway` truyền xuống (và hỗ trợ cả `Authorization: Bearer <token>` để tương thích ngược). |
| **`RequestCorrelationFilter.java`** | `internalapi/RequestCorrelationFilter.java` | Đọc `X-Request-Id` từ request, gắn vào SLF4J MDC (`[req:%X{requestId:-none}]`) để đồng bộ log truy vết với Gateway và AI Service. |
| **`OutboxEvent.java`** | `outbox/OutboxEvent.java` | Thực thể JPA ánh xạ bảng `outbox_events` (`event_id` UUID unique, `event_type`, `aggregate_id`, `payload` JSON, `status` `PENDING/PUBLISHED/FAILED`, `retry_count`, `next_retry_at`). |
| **`OutboxEventService.java`** | `outbox/OutboxEventService.java` | Ghi bản ghi `OutboxEvent` ở trạng thái `PENDING` trong cùng transaction(`Propagation.MANDATORY`/`REQUIRED`) khi có sự kiện `HOTEL_CHANGED`, `BOOKING_CONFIRMED`, `CANCEL_BOOKING`. |
| **`OutboxPublisherScheduler.java`** | `outbox/OutboxPublisherScheduler.java` | Tác vụ chạy định kỳ mỗi 5 giây quét các bản ghi `PENDING`, gửi lên RabbitMQ exchange `mego.events.exchange`, cập nhật `PUBLISHED`, hoặc tăng `retry_count` kèm exponential backoff (chuyển sang `FAILED` khi vượt quá số lần thử). |
| **`InternalCoreApiController.java`** | `internalapi/InternalCoreApiController.java` | Cung cấp 4 API nội bộ cho `ai-service`: `GET /internal/api/hotels`, `GET /internal/api/hotels/{id}`, `POST /internal/api/hotels/realtime-context`, `POST /internal/api/bookings/chat-book` (lấy `userId` từ header `X-User-Id`). |
| **`InternalCoreService.java`** | `internalapi/InternalCoreService.java` | Xử lý logic truy vấn chi tiết khách sạn, tính toán số phòng trống và giá thực tế theo ngày (`VERIFIED_CONTEXT`), và tạo đơn đặt phòng trực tiếp từ yêu cầu của `ai-service`. |
| **`CoreDataSeeder.java`** | `internalapi/CoreDataSeeder.java` | Tự động xoá bảng vector cũ `hotel_embeddings` (nếu còn trên MariaDB) và khởi tạo dữ liệu mẫu (điểm đến, khách sạn, hạng phòng, lịch tồn kho 60 ngày) khi DB trống. |
| **`FileUploadController.java` & `FileStorageService.java`** | `controller/FileUploadController.java`, `service/FileStorageService.java` | Xử lý tải ảnh khách sạn/phòng lên thư mục `/app/uploads` và phục vụ tĩnh qua `/uploads/**`. |
| **`HealthCheckController.java`** | `controller/HealthCheckController.java` | Cung cấp endpoint `GET /actuator/health` cho Docker Compose kiểm tra trạng thái sẵn sàng của container. |

#### B. Module `auth` (Xác thực & Quản lý Tài khoản)
| Tên File | Đường dẫn trong `com/mego/backend/auth/` | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`AuthController.java`** | `internal/controller/AuthController.java` | Cung cấp các API `/api/auth/register`, `/api/auth/verify-otp`, `/api/auth/login`, `/api/auth/forgot-password`, `/api/auth/reset-password`, `/api/auth/me`. |
| **`AuthService.java`** | `internal/service/AuthService.java` | Xử lý đăng ký tài khoản, sinh mã OTP 6 số, kiểm tra mật khẩu BCrypt, cấp phát JWT có `userId` và `role`, khôi phục mật khẩu. |
| **`EmailService.java`** | `internal/service/EmailService.java` | Gửi email chứa mã OTP xác thực và email thông báo đặt phòng qua SMTP / Mailpit. |
| **`User.java`, `EmailOtpCode.java`, `PasswordResetToken.java`** | `internal/entity/*` | Các bảng lưu thông tin người dùng (`users`), mã OTP xác thực email (`email_otp_codes`), và token đặt lại mật khẩu (`password_reset_tokens`). |

#### C. Module `hotel` & `inventory` (Khách sạn, Hạng phòng & Lịch Tồn kho)
| Tên File | Đường dẫn | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`HotelGuestController.java` & `HotelGuestService.java`** | `hotel/internal/controller/HotelGuestController.java`, `hotel/internal/service/HotelGuestService.java` | API công khai cho khách tìm kiếm khách sạn theo điểm đến, ngày nhận/trả phòng, số khách, khoảng giá, số sao, tiện ích (`GET /api/hotels/search`, `GET /api/hotels/{id}`). |
| **`DestinationController.java` & `AmenityPublicController.java`** | `hotel/internal/controller/*` | API lấy danh sách địa điểm du lịch nổi bật (`/api/destinations`) và danh mục tiện nghi (`/api/amenities`). |
| **`HotelChangedEvent.java`** | `hotel/HotelChangedEvent.java` | Sự kiện miền phát ra khi thông tin khách sạn hoặc loại phòng được tạo/cập nhật/xoá để ghi vào bảng `outbox_events` (`HOTEL_CHANGED`). |
| **`Hotel.java`, `HotelImage.java`, `HotelPolicy.java`, `Destination.java`, `Amenity.java`** | `hotel/internal/entity/*` | Các thực thể JPA lưu thông tin cơ sở lưu trú, bộ sưu tập ảnh, chính sách nhận/trả/huỷ phòng, địa điểm và tiện nghi. |
| **`RoomType.java`, `Room.java`, `RoomInventory.java`, `RoomTypeImage.java`** | `inventory/internal/entity/*` | Quản lý danh mục hạng phòng (`room_types`), phòng vật lý (`rooms`), và bảng tồn kho/giá theo từng ngày (`room_inventories`: `available_rooms`, `price`, `status`). |

#### D. Module `customer` & `booking` (Đặt phòng, Huỷ phòng, Wishlist & Hội viên)
| Tên File | Đường dẫn | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`CustomerController.java`** | `customer/internal/controller/CustomerController.java` | Cung cấp toàn bộ API cho khách hàng `/api/customer/**`: hồ sơ cá nhân, đặt phòng, huỷ phòng, thanh toán, lịch sử booking, đánh giá, wishlist, ví voucher và điểm thưởng. |
| **`CustomerService.java`** | `customer/internal/service/CustomerService.java` | Xử lý giao dịch đặt phòng (kiểm tra & trừ `RoomInventory` theo từng ngày lưu trú, tính chiết khấu voucher/hạng thẻ, tạo `Booking`, ghi `OutboxEvent(BOOKING_CONFIRMED)`), và xử lý huỷ phòng (hoàn lại tồn kho, ghi `OutboxEvent(CANCEL_BOOKING)`). |
| **`Booking.java`, `BookingEvent.java`, `BookingSurcharge.java`** | `booking/internal/entity/*` | Thực thể lưu đơn đặt phòng (`bookings`), lịch sử trạng thái đơn (`booking_events`), và phụ phí phát sinh (`booking_surcharges`). |
| **`CustomerWishlist.java`, `CustomerVoucher.java`, `PointHistory.java`, `SavedPaymentMethod.java`** | `customer/internal/entity/*` | Lưu khách sạn yêu thích, voucher đã thu thập, lịch sử cộng/trừ điểm MeGo Club và phương thức thanh toán đã lưu. |

#### E. Module `partner` (Cổng Đối tác Chủ Khách sạn)
| Tên File | Đường dẫn trong `com/mego/backend/partner/` | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`PartnerHotelController.java`** | `internal/controller/PartnerHotelController.java` | API cho đối tác đăng ký Onboarding, tạo/cập nhật khách sạn, tiện ích, chính sách, hạng phòng và phòng vật lý. |
| **`PartnerOpsController.java`** | `internal/controller/PartnerOpsController.java` | API vận hành hàng ngày: cập nhật lịch giá/tồn kho theo ngày (`RoomInventory`), xác nhận Check-in / Check-out đơn đặt phòng, quản lý nhân viên (`PartnerStaff`). |
| **`PartnerFinancePromotionController.java`** | `internal/controller/PartnerFinancePromotionController.java` | API quản lý doanh thu đối tác, gửi yêu cầu rút tiền (`Payout`) và tạo mã khuyến mãi riêng của khách sạn. |
| **`PartnerReviewSupportController.java`** | `internal/controller/PartnerReviewSupportController.java` | API phản hồi đánh giá của khách hàng và gửi/nhận tin nhắn phiếu hỗ trợ (`SupportTicket`) với Admin. |
| **`PartnerHotelService.java` & `PartnerRoomService.java`** | `internal/service/*` | Khi Partner thêm/sửa/xoá thông tin khách sạn hoặc loại phòng, tự động ghi `OutboxEvent(HOTEL_CHANGED)` để `ai-service` cập nhật lại vector. |
| **`PartnerInventoryService.java`** | `internal/service/PartnerInventoryService.java` | Cập nhật giá và số lượng phòng trống theo ngày; **không** phát `HOTEL_CHANGED` để tránh gọi lại Gemini Embedding không cần thiết. |

#### F. Module `admin` (Cổng Quản trị Toàn Sàn)
| Tên File | Đường dẫn trong `com/mego/backend/admin/` | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`AdminDashboardController.java` & `AdminDashboardService.java`** | `internal/controller/*`, `internal/service/*` | Thống kê tổng quan doanh thu toàn sàn, tổng số đơn đặt phòng, tỷ lệ lấp đầy, biểu đồ tăng trưởng. |
| **`AdminPartnerController.java` & `AdminHotelController.java`** | `internal/controller/*` | Phê duyệt hoặc từ chối hồ sơ đăng ký đối tác (`PartnerApplication`) và kiểm duyệt trạng thái hoạt động của khách sạn (`APPROVED`, `SUSPENDED`). |
| **`AdminUserController.java` & `AdminRoleController.java`** | `internal/controller/*` | Quản lý danh sách người dùng, khoá/mở khoá tài khoản và cấu hình ma trận phân quyền động (`AdminRole`). |
| **`AdminBookingController.java`, `AdminFinanceController.java`, `AdminPromotionController.java`, `AdminReviewController.java`, `AdminAuditLogController.java`** | `internal/controller/*` | Quản lý toàn bộ đơn đặt phòng trên sàn, duyệt lệnh chi trả `Payout` cho đối tác, tạo chiến dịch khuyến mãi toàn sàn, ẩn/duyệt đánh giá vi phạm, và tra cứu nhật ký hệ thống (`AuditLog`). |

---

## 5. Phân tích Chi tiết Service 3: `ai-service`

### 5.1. Chức năng & Vai trò
`ai-service` chạy ở cổng nội bộ `8082`, sử dụng **PostgreSQL 16 (`pgvector`)** và **Redis 7**, tích hợp **Spring AI 2.0.2** với **Google Gemini** (`gemini-embedding-001` và `gemini-2.5-flash`). Service này đảm nhận 4 nhiệm vụ chính:
1. **Chia 4 Chunk Ngữ nghĩa & Cache SHA-256:** Mỗi khách sạn được chia thành 4 đoạn văn bản độc lập (`HOTEL_PROFILE`, `AMENITIES_AND_SERVICES`, `ROOM_CATALOG`, `HOTEL_POLICIES`). Trước khi gọi Gemini Embedding (`768` chiều), hệ thống băm nội dung bằng **SHA-256 (`content_hash`)** — nếu hash trùng với bản ghi hiện có trong `pgvector`, hệ thống bỏ qua việc gọi API giúp tiết kiệm chi phí và tránh Rate Limit.
2. **Đồng bộ Bất đồng bộ qua RabbitMQ (`HOTEL_CHANGED`):** Lắng nghe duy nhất sự kiện `HOTEL_CHANGED`, kiểm tra chống trùng lặp qua bảng `processed_events`, gọi REST nội bộ sang Core lấy dữ liệu khách sạn mới nhất để cập nhật vector. Có Dead-Letter Queue (`mego.ai.dlq`) và cơ chế tự động backfill có throttle khi khởi động lần đầu.
3. **Kiến trúc RAG Chống Ảo giác (Anti-Hallucination):** Khi người dùng hỏi trợ lý AI, `ai-service` dùng Cosine Similarity (`<=>`) trên `pgvector` để tìm các khách sạn phù hợp ngữ nghĩa, sau đó **bắt buộc gọi REST nội bộ (`POST /internal/api/hotels/realtime-context`)** sang `core-business-service` (được bảo vệ bởi **Resilience4j CircuitBreaker + Retry + Timeout**) để lấy **số phòng trống và giá tiền thực tế theo ngày** từ MariaDB, đóng gói vào khối `VERIFIED_CONTEXT` ép Gemini chỉ được báo giá và tư vấn các phòng thực sự còn trống.
4. **Quản lý Hội thoại Đa tầng (PostgreSQL + Redis) & Đặt phòng qua Chat:** Lưu toàn bộ lịch sử hội thoại bền vững trên PostgreSQL (`conversations`, `chat_messages`), đồng thời lưu $N$ tin nhắn gần nhất trên Redis để truy xuất ngữ cảnh tức thời. Hỗ trợ đặt phòng trực tiếp qua `POST /api/chat/book` (lấy `userId` từ header `X-User-Id` của Gateway).

### 5.2. Cấu trúc Thư mục & Chức năng Từng File trong `ai-service/`

```text
ai-service/
├── Dockerfile                                               # Multi-stage Maven JDK 21 -> JRE 21 Alpine (cổng 8082)
├── pom.xml                                                  # Spring Boot 4.0.9, Spring AI 2.0.2, pgvector, Redis, RabbitMQ, Flyway, Resilience4j
└── src/
    ├── main/
    │   ├── java/com/mego/ai/
    │   │   ├── AiServiceApplication.java                    # Điểm khởi chạy AI Service
    │   │   ├── chat/                                        # [Module 1] Xử lý hội thoại AI & đặt phòng qua chat
    │   │   ├── conversation/                                # [Module 2] Quản lý phiên hội thoại trên PostgreSQL
    │   │   ├── message/                                     # [Module 3] Lưu tin nhắn PostgreSQL & bộ nhớ đệm Redis
    │   │   ├── embedding/                                   # [Module 4] Chia 4 chunk, SHA-256, Gemini Embedding, RabbitMQ Consumer
    │   │   ├── vectorsearch/                                # [Module 5] Tìm kiếm tương đồng Cosine trên pgvector
    │   │   ├── rag/                                         # [Module 6] Ghép ngữ cảnh VERIFIED_CONTEXT & Resilience4j Client gọi Core
    │   │   └── recommendation/                              # [Module 7] Gợi ý khách sạn cá nhân hoá bằng AI
    │   └── resources/
    │       ├── application.yml                              # Cấu hình PostgreSQL, Redis, RabbitMQ, Gemini, Resilience4j
    │       └── db/migration/
    │           └── V1__init_ai_schema.sql                   # Flyway tạo extension vector và 4 bảng trên PostgreSQL
    └── test/
        └── java/com/mego/ai/
            └── AiServiceTests.java                          # 7 bài test: 4-chunk SHA-256, RAG chống ảo giác, X-User-Id, RabbitMQ idempotency, CircuitBreaker
```

| Tên File | Đường dẫn trong `com/mego/ai/` | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`V1__init_ai_schema.sql`** | `resources/db/migration/V1__init_ai_schema.sql` | Script Flyway khởi tạo `CREATE EXTENSION IF NOT EXISTS vector` và 4 bảng: `conversations`, `chat_messages`, `hotel_vector_chunks` (`embedding vector(768)` + HNSW Cosine Index), `processed_events`. |
| **`ChatController.java`** | `chat/ChatController.java` | Cung cấp các API: `POST /api/chat` (chat với trợ lý AI), `GET /api/chat/health`, `POST /api/chat/book` (đặt phòng qua chat, bắt buộc lấy `userId` từ header `X-User-Id`). |
| **`AiChatService.java`** | `chat/AiChatService.java` | Điều phối luồng chat: phân tích câu hỏi (trích xuất ngày nhận/trả phòng, số khách, địa điểm), gọi `RagContextService` dựng khối `VERIFIED_CONTEXT`, ghép lịch sử hội thoại từ Redis, gọi `gemini-2.5-flash` và trả về câu trả lời kèm danh sách thẻ phòng (`roomCards`). |
| **`ConversationEntity.java`, `ConversationRepository.java`, `ConversationService.java`** | `conversation/*` | Quản lý vòng đời phiên hội thoại (`conversations`) theo `sessionId` và `userId` trên PostgreSQL. |
| **`ChatMessageEntity.java`, `ChatMessageRepository.java`, `RedisConversationMemoryService.java`** | `message/*` | Lưu tin nhắn vĩnh viễn vào bảng `chat_messages` (PostgreSQL) và đẩy song song vào danh sách Redis (`ai:conv:msgs:{sessionId}`) giới hạn $N$ tin nhắn gần nhất kèm TTL. |
| **`HotelChunkBuilder.java`** | `embedding/HotelChunkBuilder.java` | Chuyển đổi `CoreHotelDto` thành 4 chunk chuẩn (`HOTEL_PROFILE`, `AMENITIES_AND_SERVICES`, `ROOM_CATALOG`, `HOTEL_POLICIES`) và tính mã băm SHA-256 `contentHash` cho từng chunk. |
| **`GeminiEmbeddingClient.java`** | `embedding/GeminiEmbeddingClient.java` | Gọi Google Gemini API (`gemini-embedding-001`) sinh vector `768` chiều, tự động chuẩn hoá L2, cache vector câu truy vấn trên Redis (`ai:emb:query:{sha256}`) và có thuật toán sinh vector ngữ nghĩa dự phòng khi chạy offline/chưa điền key. |
| **`PgHotelVectorDao.java`** | `embedding/PgHotelVectorDao.java` | Thực thi truy vấn SQL thuần trên PostgreSQL `pgvector`: kiểm tra `content_hash`, `INSERT ... ON CONFLICT (hotel_id, chunk_type) DO UPDATE`, xoá vector khi khách sạn bị ẩn/xoá, và tìm kiếm khoảng cách Cosine (`embedding <=> CAST(? AS vector)`). |
| **`HotelVectorSyncService.java`** | `embedding/HotelVectorSyncService.java` | Đồng bộ 4 chunk của khách sạn vào `pgvector` (chỉ gọi Gemini khi SHA-256 thay đổi), tự động backfill toàn bộ khách sạn có throttle (`ai.embedding.backfill-throttle-ms`) khi bảng `hotel_vector_chunks` trống. |
| **`AiRabbitMqConfig.java` & `HotelChangedEventConsumer.java`** | `embedding/*` | Khai báo queue `mego.ai.hotel-changed.queue` (chỉ bind duy nhất routing key `HOTEL_CHANGED`) và Dead-Letter Queue `mego.ai.dlq`. Xử lý sự kiện idempotent qua bảng `processed_events` (`ProcessedEventEntity`). |
| **`HotelVectorSearchController.java` & `HotelVectorSearchService.java`** | `vectorsearch/*` | Cung cấp API tìm kiếm ngữ nghĩa `/api/hotels/vector-search`, `/api/hotels/vector-search/status` và endpoint nội bộ `/internal/api/ai/embeddings/backfill`. |
| **`CoreBusinessClient.java`** | `rag/CoreBusinessClient.java` | HTTP Client gọi sang `core-business-service` (`/internal/api/**`) đính kèm `X-Internal-Token` và `X-Request-Id`, được bọc bởi **Resilience4j `CircuitBreaker` + `Retry` + Timeout** để tự động fallback an toàn nếu Core quá tải. |
| **`RagContextService.java`** | `rag/RagContextService.java` | Kết hợp kết quả Vector Search trên `pgvector` với dữ liệu tồn kho/giá thực tế từ `CoreBusinessClient.fetchRealtimeContext()` để tạo khối dữ liệu xác thực `VERIFIED_CONTEXT` và danh sách `ChatRoomCardDto`. |
| **`RequestCorrelationFilter.java`** | `rag/RequestCorrelationFilter.java` | Lưu `X-Request-Id` vào SLF4J MDC và `ThreadLocal` để truyền tiếp sang các cuộc gọi nội bộ tới `core-business-service`. |
| **`AiRecommendationController.java` & `AiRecommendationService.java`** | `recommendation/*` | Cung cấp API `GET /api/ai/recommendations` gợi ý khách sạn tương đồng ngữ nghĩa theo sở thích hoặc câu truy vấn tự nhiên của người dùng. |

---

## 6. Phân tích Chi tiết Service 4: `tracking-service`

### 6.1. Chức năng & Vai trò
`tracking-service` chạy ở cổng nội bộ `8083`, sử dụng **MongoDB 7.0** để chịu tải ghi (write-heavy) tần suất cao cho mọi sự kiện tương tác của người dùng mà không làm ảnh hưởng tới cơ sở dữ liệu giao dịch MariaDB của Core:
1. **Thu thập sự kiện linh hoạt (Đơn lẻ & Batch):** Nhận sự kiện `PAGE_VIEW`, `VIEW_HOTEL`, `VIEW_ROOM`, `SEARCH_HOTEL`, `CLICK_RECOMMENDATION` qua `POST /api/tracking/events` cho cả khách đã đăng nhập (lấy `userId` từ header `X-User-Id` của Gateway) và khách vãng lai (`anonymousId` / `sessionId`).
2. **Tiêu thụ sự kiện Đặt/Huỷ phòng từ RabbitMQ:** Lắng nghe `BOOKING_CONFIRMED` và `CANCEL_BOOKING` từ exchange `mego.events.exchange` một cách **idempotent** (chống ghi trùng theo `eventId`) kèm Dead-Letter Queue (`mego.tracking.booking.dlq`).
3. **Phân tích & Thống kê Thời gian thực:** Cung cấp API thống kê top khách sạn được xem/đặt nhiều nhất (`popular-hotels`), tổng quan lưu lượng toàn sàn (`overview` — chỉ `ADMIN`), và danh sách khách sạn người dùng vừa xem gần đây (`recent-views` — chỉ chính chủ hoặc `ADMIN`).

### 6.2. Cấu trúc Thư mục & Chức năng Từng File trong `tracking-service/`

```text
tracking-service/
├── Dockerfile                                               # Multi-stage Maven JDK 21 -> JRE 21 Alpine (cổng 8083)
├── pom.xml                                                  # Spring Boot 4.0.9, Spring Data MongoDB, Spring AMQP
└── src/
    ├── main/
    │   ├── java/com/mego/tracking/
    │   │   ├── TrackingServiceApplication.java              # Điểm khởi chạy Tracking Service
    │   │   ├── RequestCorrelationFilter.java                # Filter gắn X-Request-Id vào MDC log
    │   │   ├── pagetracking/                                # [Module 1] Xử lý sự kiện xem trang (PageTrackingService)
    │   │   ├── hoteltracking/                               # [Module 2] Xử lý sự kiện xem khách sạn & hạng phòng (HotelTrackingService)
    │   │   ├── searchtracking/                              # [Module 3] Xử lý sự kiện tìm kiếm & bộ lọc (SearchTrackingService)
    │   │   ├── bookingtracking/                             # [Module 4] Consumer RabbitMQ nhận BOOKING_CONFIRMED & CANCEL_BOOKING
    │   │   ├── useractivity/                                # [Module 5] Document MongoDB, Repository, Controller thu thập sự kiện & lịch sử xem
    │   │   └── analytics/                                   # [Module 6] Thống kê khách sạn phổ biến & tổng quan cho Admin
    │   └── resources/
    │       └── application.yml                              # Cấu hình MongoDB URI, TTL 90 ngày, RabbitMQ queues & DLQ
    └── test/
        └── java/com/mego/tracking/
            └── TrackingServiceTests.java                    # 7 bài test: ingest đơn/batch, khách vãng lai/JWT, RBAC, RabbitMQ idempotency
```

| Tên File | Đường dẫn trong `com/mego/tracking/` | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`TrackingEventDocument.java`** | `useractivity/TrackingEventDocument.java` | Document MongoDB lưu vào collection `tracking_events` với các trường: `eventId` (unique index), `eventType`, `userId`, `anonymousId`, `sessionId`, `timestamp` (TTL index 90 ngày), `source`, `hotelId`, `payload` (`Map<String, Object>`). Kèm 4 compound index tối ưu truy vấn. |
| **`TrackingEventController.java`** | `useractivity/TrackingEventController.java` | Cung cấp API `POST /api/tracking/events` (hỗ trợ cả gửi 1 sự kiện hoặc mảng `events` tối đa 50 sự kiện/lần, giới hạn kích thước payload chống lạm dụng) và `GET /api/tracking/users/{userId}/recent-views` (kiểm tra quyền chính chủ `X-User-Id` hoặc `ROLE_ADMIN`). |
| **`UserActivityService.java`** | `useractivity/UserActivityService.java` | Điều phối lưu trữ sự kiện sang các module chuyên biệt (`PageTrackingService`, `HotelTrackingService`, `SearchTrackingService`, `BookingTrackingService`) và truy vấn lịch sử khách sạn vừa xem gần đây. |
| **`PageTrackingService.java`, `HotelTrackingService.java`, `SearchTrackingService.java`** | `pagetracking/*`, `hoteltracking/*`, `searchtracking/*` | Chuẩn hoá và làm giàu metadata cho từng nhóm sự kiện (`PAGE_VIEW`, `VIEW_HOTEL`/`VIEW_ROOM`, `SEARCH_HOTEL`). |
| **`BookingRabbitMqConfig.java` & `BookingEventConsumer.java`** | `bookingtracking/*` | Khai báo hàng đợi `mego.tracking.booking.queue` (bind với `BOOKING_CONFIRMED` và `CANCEL_BOOKING`) kèm DLQ `mego.tracking.booking.dlq`. Nhận message từ RabbitMQ và lưu idempotent vào MongoDB qua `BookingTrackingService`. |
| **`TrackingAnalyticsController.java` & `TrackingAnalyticsService.java`** | `analytics/*` | Cung cấp 2 API thống kê chỉ dành cho `ROLE_ADMIN`: `GET /api/tracking/stats/popular-hotels` (tổng hợp điểm trọng số từ lượt xem và lượt đặt phòng thành công) và `GET /api/tracking/stats/overview` (tổng sự kiện theo từng loại và số khách sạn được tương tác). |

---

## 7. Phân tích Chi tiết Service 5: `frontend`

### 7.1. Chức năng & Vai trò
`frontend/` là ứng dụng **Single Page Application (SPA)** viết bằng **React 19 + TypeScript + Vite 8 + Tailwind CSS v4 + Material UI**, phục vụ giao diện cho cả 4 phân hệ (**Guest**, **Customer**, **Partner**, **Admin**). Khi chạy trong Docker, ứng dụng được đóng gói cùng **Nginx** ở cổng `5173` (ánh xạ vào cổng `80` trong container) và tự động reverse-proxy mọi đường dẫn `/api/**`, `/uploads/**` sang `api-gateway:8080`.

### 7.2. Cấu trúc Thư mục & Chức năng Từng File Quan trọng trong `frontend/`

```text
frontend/
├── Dockerfile                                               # Stage 1: Node 20 build Vite SPA -> Stage 2: Nginx Alpine
├── nginx.conf                                               # Cấu hình SPA fallback (/index.html) & Reverse Proxy sang api-gateway:8080
├── package.json                                             # React 19.2.8, React Router 7, Axios, Lucide Icons, MUI, Tailwind v4
└── src/
    ├── App.tsx                                              # Định nghĩa toàn bộ Route cho Guest, Customer, Partner, Admin + PageViewTracker
    ├── services/                                            # Tầng giao tiếp API qua Gateway
    │   ├── apiClient.ts                                     # Axios instance tự động đính kèm Bearer JWT & xử lý lỗi tập trung
    │   ├── auth.service.ts                                  # Đăng nhập, đăng ký OTP, quên mật khẩu, lưu/xoá JWT
    │   ├── hotels.service.ts                                # Tìm kiếm khách sạn, lấy chi tiết khách sạn/phòng, tìm kiếm Vector AI
    │   ├── chatService.ts                                   # Gửi tin nhắn tới /api/chat và đặt phòng trực tiếp qua /api/chat/book
    │   └── trackingService.ts                               # Client gửi sự kiện hành vi bất đồng bộ (keepalive, quản lý anonymousId/sessionId)
    ├── components/
    │   ├── chat/AiAssistantWidget.tsx                       # Khung trợ lý ảo AI nổi ở góc màn hình (hiển thị roomCards & nút Đặt ngay)
    │   ├── layout/                                          # Header, Footer, PartnerSidebar, AdminSidebar
    │   └── common/                                          # Các component dùng chung (Modal, Pagination, ProtectedRoute)
    └── pages/
        ├── guest/                                           # Trang chủ, Tìm kiếm khách sạn, Chi tiết khách sạn, Xác nhận đặt phòng
        ├── auth/                                            # Đăng nhập, Đăng ký, Xác thực OTP, Quên mật khẩu
        ├── customer/                                        # Hồ sơ cá nhân, Lịch sử đặt phòng, Wishlist, Điểm thưởng & Voucher
        ├── partner/                                         # Dashboard đối tác, Quản lý khách sạn/phòng/tồn kho, Đơn đặt phòng, Tài chính
        └── admin/                                           # Dashboard Admin, Duyệt đối tác/khách sạn, Quản lý User/Role, Tài chính, Audit Log
```

| Tên File | Đường dẫn trong `frontend/src/` | Chức năng chi tiết |
| :--- | :--- | :--- |
| **`services/apiClient.ts`** | `services/apiClient.ts` | Khởi tạo Axios client trỏ về `api-gateway`, tự động gắn `Authorization: Bearer <token>` từ `localStorage` vào mọi request. |
| **`services/trackingService.ts`** | `services/trackingService.ts` | Tự sinh và lưu `anonymousId` (`localStorage`) cùng `sessionId` (`sessionStorage`), gửi bất đồng bộ (`fetch(..., { keepalive: true })`) các sự kiện `PAGE_VIEW`, `VIEW_HOTEL`, `VIEW_ROOM`, `SEARCH_HOTEL` tới `/api/tracking/events` mà **không bao giờ làm gián đoạn luồng UI nếu lỗi mạng**. |
| **`services/chatService.ts`** | `services/chatService.ts` | Giao tiếp với `ai-service` qua Gateway (`POST /api/chat`, `POST /api/chat/book`), quản lý `sessionId` hội thoại và truyền lịch sử tóm tắt. |
| **`components/chat/AiAssistantWidget.tsx`** | `components/chat/AiAssistantWidget.tsx` | Giao diện khung chat AI thông minh: hiển thị câu trả lời Markdown, danh sách thẻ phòng trống kèm giá thực tế (`roomCards`), và cho phép khách hàng bấm **"Đặt phòng ngay"** trực tiếp trong khung chat. |
| **`App.tsx`** | `App.tsx` | Cấu hình định tuyến (`react-router-dom`) cho toàn bộ trang Guest, Customer, Partner, Admin và gắn `PageViewTracker` tự động ghi nhận sự kiện chuyển trang. |

---

## 8. Phân tích Chi tiết `infrastructure` (Docker Compose 11 Containers)

Toàn bộ dự án được gom vào **1 file Docker Compose duy nhất** tại `infrastructure/docker-compose.yml`, tự động nạp biến môi trường từ `../.env` hoặc `infrastructure/.env` (và có sẵn giá trị mặc định an toàn) để khởi chạy **11 containers** chỉ bằng **1 lệnh duy nhất**:

```bash
docker compose -f infrastructure/docker-compose.yml up -d --build
```

### Thứ tự Khởi động Tự động (`depends_on: condition: service_healthy`) của 11 Containers

```mermaid
flowchart TD
    subgraph L1 ["Tầng 1: Cơ sở dữ liệu & Message Broker (Khởi chạy song song)"]
        C1["[1/11] mego_mariadb\n(MariaDB 11.7 :3306)"]
        C2["[2/11] mego_postgres_ai\n(PostgreSQL 16 + pgvector :5432)"]
        C3["[3/11] mego_redis\n(Redis 7 :6379)"]
        C4["[4/11] mego_mongodb\n(MongoDB 7.0 :27017)"]
        C5["[5/11] mego_rabbitmq\n(RabbitMQ 3.13 :5672 / UI :15672)"]
        C6["[6/11] mego_mailpit\n(Mailpit SMTP :1025 / UI :8025)"]
    end

    subgraph L2 ["Tầng 2: Core & Tracking Microservices"]
        C7["[7/11] mego_core_business_service (:8081)\nTạo bảng MariaDB + Seed dữ liệu khách sạn mẫu"]
        C8["[8/11] mego_tracking_service (:8083)\nTạo index MongoDB + Queue RabbitMQ"]
    end

    subgraph L3 ["Tầng 3: AI Microservice"]
        C9["[9/11] mego_ai_service (:8082)\nChạy Flyway pgvector + Tự động Backfill 4-chunk vectors từ Core"]
    end

    subgraph L4 ["Tầng 4: API Gateway"]
        C10["[10/11] mego_api_gateway (Public :8080)\nĐiểm vào Backend duy nhất"]
    end

    subgraph L5 ["Tầng 5: Giao diện Người dùng"]
        C11["[11/11] mego_frontend (Public :5173)\nReact 19 + Nginx Reverse Proxy"]
    end

    C1 & C5 --> C7
    C4 & C5 --> C8
    C2 & C3 & C5 & C7 --> C9
    C7 & C8 & C9 --> C10
    C10 --> C11
```

---

## 9. Hợp đồng Giao tiếp Liên Dịch vụ (Internal REST API & RabbitMQ Events)

### 9.1. Bảng Hợp đồng Internal REST API (`ai-service` ➔ `core-business-service`)
*Lưu ý bảo mật:* Các đường dẫn `/internal/**` bị `api-gateway` chặn `403` từ bên ngoài và bắt buộc phải có header `X-Internal-Token` khớp với biến môi trường `INTERNAL_API_TOKEN`.

| Endpoint trên `core-business-service` | Method | Header bắt buộc | Mục đích & Dữ liệu trả về |
| :--- | :---: | :--- | :--- |
| `/internal/api/hotels` | `GET` | `X-Internal-Token`, `X-Request-Id` | Trả về danh sách `List<InternalHotelDetailDto>` của toàn bộ khách sạn đang hoạt động để `ai-service` thực hiện backfill 4-chunk vector. |
| `/internal/api/hotels/{id}` | `GET` | `X-Internal-Token`, `X-Request-Id` | Trả về chi tiết 1 khách sạn khi `ai-service` nhận sự kiện `HOTEL_CHANGED` (hoặc `404` nếu khách sạn đã bị xoá/ẩn để xoá khỏi `pgvector`). |
| `/internal/api/hotels/realtime-context` | `POST` | `X-Internal-Token`, `X-Request-Id` | Nhận `{ hotelIds, checkIn, checkOut, guests }`, truy vấn trực tiếp bảng `room_inventories` trên MariaDB và trả về khối văn bản `VERIFIED_CONTEXT` kèm danh sách phòng trống/giá thực tế chống ảo giác AI. |
| `/internal/api/bookings/chat-book` | `POST` | `X-Internal-Token`, `X-User-Id`, `X-Request-Id` | Đặt phòng trực tiếp từ trợ lý AI cho người dùng có định danh trong header `X-User-Id` (không lấy `userId` từ body), trừ tồn kho và phát sự kiện `BOOKING_CONFIRMED`. |

### 9.2. Bảng Hợp đồng Sự kiện RabbitMQ (`mego.events.exchange` — Topic Exchange)

| Event Type (Routing Key) | Service Phát | Queue Nhận & Service Tiêu thụ | Dead-Letter Queue (DLQ) | Quy tắc Nghiệp vụ & Idempotency |
| :--- | :--- | :--- | :--- | :--- |
| **`HOTEL_CHANGED`** | `core-business-service` (`OutboxPublisherScheduler`) | `mego.ai.hotel-changed.queue` (**`ai-service`**) | `mego.ai.dlq` | **Chỉ phát** khi thêm/sửa/xoá khách sạn, tiện ích, chính sách hoặc loại phòng (`RoomType`). **Không phát** khi chỉ thay đổi giá/tồn kho theo ngày. Kiểm tra chống trùng lặp qua bảng `processed_events` và mã băm SHA-256 `content_hash`. |
| **`BOOKING_CONFIRMED`** | `core-business-service` (`OutboxPublisherScheduler`) | `mego.tracking.booking.queue` (**`tracking-service`**) | `mego.tracking.booking.dlq` | Phát trong cùng transaction khi đặt phòng hoặc thanh toán thành công. `tracking-service` kiểm tra trùng lặp theo `eventId` trước khi lưu vào `tracking_events`. |
| **`CANCEL_BOOKING`** | `core-business-service` (`OutboxPublisherScheduler`) | `mego.tracking.booking.queue` (**`tracking-service`**) | `mego.tracking.booking.dlq` | Phát trong cùng transaction khi khách hàng hoặc hệ thống huỷ đơn đặt phòng. `tracking-service` kiểm tra trùng lặp theo `eventId` trước khi lưu vào `tracking_events`. |
