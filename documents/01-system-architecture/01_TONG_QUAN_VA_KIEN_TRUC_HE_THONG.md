# MEGO PLATFORM — TỔNG QUAN & KIẾN TRÚC TOÀN CẢNH HỆ THỐNG

> **Tài liệu dành cho:** Thành viên mới, Kỹ sư phát triển, Kiến trúc sư phần mềm, Hội đồng đánh giá đồ án.  
> **Phiên bản kiến trúc:** 2.0 (Microservices + Spring Modulith + Polyglot Persistence + Event-Driven).

---

## 1. Giới thiệu Dự án MEGO

**MEGO** (*Multi-Vendor Hotel Booking Platform*) là nền tảng thương mại điện tử chuyên biệt cho lĩnh vực **Đặt phòng khách sạn và Khu nghỉ dưỡng cao cấp**, hoạt động theo mô hình sàn đa người bán (**Multi-Vendor / B2B2C**).

### 1.1. Các nhóm người dùng chính
1. **Khách hàng (Customer / Guest):**
   * Tìm kiếm khách sạn theo địa điểm, ngày lưu trú, tiện ích, khoảng giá.
   * Tìm kiếm thông minh bằng ngữ nghĩa tự nhiên (**AI Semantic Search**).
   * Tương tác hỏi đáp, tư vấn phòng và đặt phòng tự động qua **Trợ lý ảo AI (Gemini Flash + RAG)**.
   * Đặt phòng, giữ phòng thời gian thực, tích điểm thành viên, áp dụng voucher khuyến mãi, đánh giá sau lưu trú.
2. **Đối tác Khách sạn (Partner / Vendor):**
   * Đăng ký trở thành đối tác, nộp hồ sơ pháp lý (giấy phép kinh doanh, PCCC, tài khoản ngân hàng).
   * Quản lý khách sạn, hạng phòng, chính sách hủy phòng, tồn kho phòng theo từng ngày, giá linh hoạt.
   * Theo dõi doanh thu, lịch sử đặt phòng, quản lý nhân viên và phân quyền chi nhánh.
3. **Quản trị viên (Admin):**
   * Duyệt hồ sơ đối tác lưu trú mới.
   * Quản lý danh mục điểm đến, tiện ích toàn hệ thống, chương trình khuyến mãi, hạng thẻ thành viên.
   * Theo dõi thống kê doanh thu toàn sàn, tỷ lệ chuyển đổi, log kiểm toán hệ thống.

---

## 2. Kiến trúc Tổng thể (High-Level Architecture)

Dự án được xây dựng theo mô hình **Microservices phân tán hiện đại**, kết hợp các công nghệ tiên tiến nhất của hệ sinh thái Java/Spring Boot và React:

```mermaid
flowchart TD
    Client["Trình duyệt Khách hàng / Đối tác / Admin<br/>(React 19 + TypeScript + Vite)"]

    Gateway["API Gateway<br/>(Spring Cloud Gateway - Port 8080)<br/>- Xác thực JWT tập trung<br/>- Reverse Proxy & CORS<br/>- Ngăn chặn truy cập /internal/**"]

    subgraph InternalNetwork["Mạng Nội Bộ Docker: mego_internal_net"]
        CoreSvc["Core Business Service<br/>(Spring Modulith - Port 8081)<br/>- 12 Domain Modules<br/>- Transactional Outbox"]
        AISvc["AI Service<br/>(Layered Architecture - Port 8082)<br/>- Gemini AI Chat & Embeddings<br/>- RAG Context Engine"]
        TrackingSvc["Tracking Service<br/>(Layered Architecture - Port 8083)<br/>- Thu thập sự kiện người dùng<br/>- Phân tích độ hot khách sạn"]

        RabbitMQ["RabbitMQ Broker (Port 5672)<br/>Exchange: mego.events.exchange"]
        Mailpit["Mailpit Mock SMTP<br/>(Port 1025 / Web 8025)"]

        MariaDB[("MariaDB 11.7<br/>mego_hotel_system<br/>Port 3307")]
        PostgresAI[("PostgreSQL 16 + pgvector<br/>mego_ai_db<br/>Port 5432")]
        RedisCache[("Redis 7 Cache<br/>Port 6379")]
        MongoDB[("MongoDB 7.0<br/>mego_tracking<br/>Port 27017")]
    end

    Client -- "HTTP Requests" --> Gateway
    Gateway -- "/api/** (Core API)" --> CoreSvc
    Gateway -- "/api/chat/**, /api/hotels/vector-search" --> AISvc
    Gateway -- "/api/tracking/**" --> TrackingSvc

    CoreSvc --> MariaDB
    CoreSvc --> RedisCache
    CoreSvc -- "Bắn sự kiện Outbox" --> RabbitMQ
    CoreSvc -- "Gửi email OTP/Booking" --> Mailpit

    AISvc --> PostgresAI
    AISvc --> RedisCache
    AISvc -- "REST /internal/api/** (Dữ liệu thật)" --> CoreSvc
    RabbitMQ -- "Lắng nghe sự kiện khách sạn" --> AISvc

    TrackingSvc --> MongoDB
    RabbitMQ -- "Lắng nghe sự kiện đặt phòng" --> TrackingSvc
```

---

## 3. Các thành phần chính trong hệ thống

| Tên Dịch vụ | Ngôn ngữ / Framework | Cơ sở dữ liệu | Vai trò chính |
| :--- | :--- | :--- | :--- |
| **`frontend`** | React 19, TypeScript, Vite, Tailwind | Browser Storage | Giao diện duy nhất phục vụ cả 3 phân hệ: Khách hàng, Đối tác khách sạn và Quản trị viên. |
| **`api-gateway`** | Java 21, Spring Cloud Gateway | Không lưu trữ (Stateless) | Điểm vào duy nhất (Single Point of Entry) cho toàn bộ backend; xác thực JWT, phân luồng request, kiểm soát CORS, chặn rò rỉ endpoint nội bộ. |
| **`core-business-service`** | Java 21, Spring Boot 4.1.1, Spring Modulith | **MariaDB 11.7** | Trung tâm xử lý toàn bộ nghiệp vụ khách sạn, phòng, đặt phòng, đối tác, thanh toán, khuyến mãi; quản lý Transactional Outbox. |
| **`ai-service`** | Java 21, Spring Boot 4.0.9, Spring AI 2.0.2 | **PostgreSQL 16 (pgvector)** & **Redis 7** | Trợ lý ảo AI, Tìm kiếm vector tương đồng Cosine, RAG kết hợp dữ liệu kho phòng thời gian thực, lưu ngữ cảnh hội thoại vào Redis. |
| **`tracking-service`** | Java 21, Spring Boot 4.0.9, Spring Data Mongo | **MongoDB 7.0** | Thu thập hành vi người dùng dạng Big Data theo batch (lượt xem trang, xem phòng, tìm kiếm); tổng hợp báo cáo phân tích khách sạn hot. |
| **`rabbitmq`** | RabbitMQ 3.13 Management | Volume nội bộ | Event Broker phục vụ kiến trúc hướng sự kiện bất đồng bộ giữa Core $\rightarrow$ AI và Core $\rightarrow$ Tracking. |
| **`mailpit`** | Mailpit Mock Server | In-memory | Giả lập SMTP server bắt email xác thực OTP và thông báo đặt phòng mà không cần tài khoản SMTP thật trong môi trường dev/test. |

---

## 4. Các Nguyên tắc Thiết kế Cốt lõi (Design Principles)

1. **Database-per-Service (Độc lập cơ sở dữ liệu):**
   * Mỗi microservice sở hữu cơ sở dữ liệu riêng phù hợp với đặc thù nghiệp vụ (**Polyglot Persistence**):
     * Quan hệ ACID khắt khe: MariaDB (Core).
     * Tìm kiếm vector đa chiều: PostgreSQL + pgvector (AI).
     * Dữ liệu phi cấu trúc, ghi khối lượng lớn: MongoDB (Tracking).
     * Bộ nhớ tạm, TTL: Redis (AI Cache).
   * Không có service nào được query chéo trực tiếp vào DB của service khác. Dữ liệu liên service được chia sẻ thông qua **REST API nội bộ** và **Message Broker**.

2. **Zero-Fake Data (Dữ liệu thật 100% từ Core):**
   * Toàn bộ dữ liệu của `ai-service` (vector khách sạn) và `tracking-service` (sự kiện đặt phòng) đều được trích xuất hoặc đồng bộ từ cơ sở dữ liệu chính của `core-business-service`.
   * Tuyệt đối không hardcode, mock hay bịa dữ liệu giả lập trong code nghiệp vụ.

3. **Loose Coupling & High Cohesion (Liên kết lỏng, gắn kết cao):**
   * Giao tiếp đồng bộ (Synchronous): Dùng cho các luồng đòi hỏi kết quả ngay lập tức (UI gọi qua Gateway, AI gọi Core lấy giá phòng thời gian thực).
   * Giao tiếp bất đồng bộ (Asynchronous): Dùng cho các luồng xử lý hậu kỳ, phân tích, đồng bộ dữ liệu (Transactional Outbox qua RabbitMQ).

4. **Zero-Trust Internal Network:**
   * Các endpoint nội bộ mang tiền tố `/internal/**` của các service chỉ chấp nhận request mang header `X-Internal-Token` hợp lệ.
   * API Gateway tự động lọc và từ chối mọi request từ bên ngoài internet cố tình gọi vào `/internal/**`.

