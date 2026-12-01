# TÀI LIỆU THUYẾT TRÌNH & BẢO VỆ ĐỒ ÁN MEGO
## (Kiến trúc Tiến hóa · Hệ sinh thái Công nghệ · Chuyên sâu Redis · Giao tiếp AI – Core)

> **Mục đích tài liệu:** Tổng hợp cô đọng, bám sát 100% mã nguồn thực tế để đội ngũ sử dụng trực tiếp khi làm Slide thuyết trình và trả lời phản biện trước Hội đồng.

---

## PHẦN 1: Hành trình Tiến hóa Kiến trúc của Dự án (3 Giai đoạn)

Dự án **MeGo – Multi-Vendor Hotel Booking Platform** không nhảy vọt ngay lên Microservices mà trải qua **3 giai đoạn tiến hóa thực tế** gắn liền với quy mô làm việc nhóm (5 thành viên) và yêu cầu bài toán:

```mermaid
flowchart LR
    S1["Giai đoạn 1:<br/>Layered Monolith<br/>(Chia theo tầng kỹ thuật:<br/>controller / service / repo)"]
    S2["Giai đoạn 2:<br/>Modular Monolith<br/>(Spring Modulith 12 Modules<br/>chia theo Domain nghiệp vụ)"]
    S3["Giai đoạn 3:<br/>Microservices Hybrid<br/>(1 API Gateway + 3 Services<br/>+ Database-per-Service)"]

    S1 -- "Giải quyết xung đột Git<br/>khi 5 thành viên cùng code" --> S2
    S2 -- "Tách tải AI Vector &<br/>Big Data Clickstream" --> S3
```

### 1.1. Giai đoạn 1: Layered Architecture (Kiến trúc Phân tầng truyền thống)
* **Cách tổ chức:** Toàn bộ code đặt chung trong các package kỹ thuật ngang hàng (`controller/`, `service/`, `repository/`, `entity/`).
* **Vấn đề thực tế gặp phải:** Khi **5 thành viên** cùng phát triển song song nhiều nghiệp vụ (Khách hàng, Chủ khách sạn, Admin, Đặt phòng, Thanh toán, Khuyến mãi...), các thành viên liên tục đụng độ trên cùng một thư mục và sửa chung các class lớn → **Xung đột code (Git Merge Conflict) thường xuyên**, các tầng gọi chéo Repository/Entity lẫn nhau (*tight coupling*), rất khó kiểm soát ranh giới công việc.

### 1.2. Giai đoạn 2: Chuyển sang Modular Monolith với Spring Modulith (`2.1.1`)
* *(Lưu ý thuật ngữ ghi điểm khi thuyết trình: Gọi chính xác là **Modular Monolith / Spring Modulith** — tức vẫn đóng gói 1 khối để giữ giao dịch ACID đơn giản, nhưng bên trong chia nhỏ thành các module độc lập theo Domain).*
* **Cách giải quyết:** Tái cấu trúc mã nguồn theo **Bounded Context** thành **12 module nghiệp vụ độc lập**: `auth`, `hotel`, `inventory`, `booking`, `customer`, `partner`, `payment`, `promotion`, `review`, `notification`, `admin`, `shared`.
* **Cơ chế kỷ luật kiến trúc:**
  * Toàn bộ `entity`, `repository`, `controller` của mỗi module được đóng gói kín trong sub-package `internal` (ví dụ: [`BookingInventoryService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/core-business-service/src/main/java/com/mego/backend/booking/BookingInventoryService.java)). Module bên ngoài chỉ được phép giao tiếp qua **Public Service API** hoặc **Domain Events**.
  * Kiểm soát tự động bằng [`ModularityTests.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/core-business-service/src/test/java/com/mego/backend/ModularityTests.java) để chặn mọi phụ thuộc vòng (*circular dependencies*).
* **Kết quả:** Phân công rõ từng thành viên phụ trách từng module riêng biệt → **triệt tiêu xung đột code Git**, dễ bảo trì và tạo ranh giới cực sạch để tách Microservices ở giai đoạn 3 (được lưu dấu tại git tag `monolith-final`).

### 1.3. Giai đoạn 3: Nâng cấp lên Microservices (Kiến trúc Lai – Hybrid Architecture)
* **Động lực tách Microservices:** Khi tích hợp thêm **Trợ lý AI / Tìm kiếm ngữ nghĩa Vector (`pgvector`)** và **Hệ thống thu thập hành vi người dùng (`Clickstream Tracking`)**, hai bài toán này có đặc thù tải khác hẳn giao dịch đặt phòng (AI tốn I/O xử lý LLM & Vector đa chiều; Tracking có tần suất ghi liên tục khối lượng lớn).
* **Kiến trúc hiện tại (1 API Gateway + 3 Microservices chuyên biệt):**
  1. **`api-gateway` (`:8080`):** Cổng giao tiếp duy nhất ra bên ngoài, xác thực JWT, chống giả mạo header, chặn `/internal/**`.
  2. **`core-business-service` (`:8081` – Giữ nguyên Spring Modulith 12 modules):** Giữ trọn vẹn giao dịch **ACID** cho Đặt phòng – Trừ tồn kho – Voucher – Thanh toán trên cùng 1 CSDL MariaDB (tránh lỗi chia quá vụn thành hàng chục nano-services gây chậm mạng).
  3. **`ai-service` (`:8082` – Layered Architecture):** Đảm nhận AI Chat đa vai trò, Anti-Hallucination RAG và Semantic Vector Search.
  4. **`tracking-service` (`:8083` – Layered Architecture):** Chuyên trách ghi nhận clickstream tốc độ cao và phân tích độ phổ biến khách sạn.

---

## PHẦN 2: Hệ sinh thái Công nghệ & Kỹ thuật Sử dụng (FE – BE – DB – Hạ tầng)

### 2.1. Tầng Frontend (`frontend/` — [`package.json`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/frontend/package.json))
* **Core:** **React `19.2`**, **TypeScript `6`**, **Vite `8`** (Single Page Application phục vụ 4 phân hệ: Guest, Customer, Partner, Admin).
* **Giao diện & Trải nghiệm:** **Tailwind CSS `v4`** kết hợp **Material UI (MUI)**, đồng bộ giao diện sáng/tối.
* **Quản lý State, Định tuyến & Form:** **Redux Toolkit** (`auth`, `chat`), **React Router `v7`**, **Axios** (Interceptors gắn Bearer JWT), **Formik + Yup**.
* **Tiện ích nghiệp vụ:** **`react-i18next`** (đa ngôn ngữ Việt – Anh), **`qrcode`** (sinh mã thanh toán VietQR), **`xlsx` / `xlsx-js-style`** (xuất báo cáo Excel), **Nginx** (Reverse Proxy trong container).

### 2.2. Tầng API Gateway & Backend (`api-gateway/`, `core-business-service/`, `ai-service/`, `tracking-service/`)
* **Ngôn ngữ & Nền tảng:** **Java 21** (khai thác Virtual Threads), chiến lược **Hybrid Spring Boot** (`4.1.1` cho Core chạy **Spring Modulith `2.1.1`**; `4.0.9` cho các service mới tương thích GA với **Spring Cloud Gateway `2025.1.4`** và **Spring AI `2.0.2`**).
* **Bảo mật Biên & Truy vết Phân tán:**
  * **Stateless JWT (`HMAC-SHA256`) + RBAC tại Gateway** ([`JwtAuthenticationGlobalFilter.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/api-gateway/src/main/java/com/mego/gateway/security/JwtAuthenticationGlobalFilter.java)).
  * **Header Sanitization:** Tự động tước bỏ mọi header `X-User-Id`, `X-User-Role`, `X-Internal-Token` do client cố tình giả mạo gửi từ ngoài vào.
  * **Correlation ID (`X-Request-Id`):** Gắn mã truy vết xuyên suốt trên SLF4J MDC qua toàn bộ các service.
* **Kiến trúc Hướng sự kiện Tin cậy (Event-Driven Architecture):**
  * **Transactional Outbox Pattern + RabbitMQ `3.13`:** Lưu sự kiện (`HOTEL_CHANGED`, `BOOKING_CONFIRMED`, `CANCEL_BOOKING`) vào bảng `outbox_events` trong cùng transaction MariaDB với nghiệp vụ chính; `OutboxPublisherScheduler` quét mỗi 5 giây đẩy lên `mego.events.exchange` kèm Retry Exponential Backoff.
  * **Dead-Letter Queue (DLQ) & Idempotent Consumer:** Đảm bảo *At-least-once delivery* mà không bao giờ xử lý trùng lặp nhờ bảng `processed_events` (PostgreSQL) và unique index `eventId` (MongoDB).
* **Khả năng Chịu lỗi Liên dịch vụ (Resilience & Fault Tolerance):**
  * Giao tiếp nội bộ `/internal/api/**` được bọc bởi **Resilience4j `2.3.0`** (`CircuitBreaker`, `Retry`, `TimeLimiter`) kèm khóa bí mật `X-Internal-Token` so sánh hằng thời gian (`MessageDigest.isEqual`).
* **Trí tuệ Nhân tạo & Anti-Hallucination RAG:**
  * Tích hợp **Google Gemini API** (`gemini-flash-lite-latest` cho hội thoại tốc độ cao ~1.3s và `gemini-embedding-001` tạo vector `768` chiều hỗ trợ đồng bộ lô `:batchEmbedContents`).
  * **4 Semantic Chunks + SHA-256 Content Hash** + **Strategy Pattern 3 vai trò (`Customer`, `Partner`, `Admin`)**.

### 2.3. Tầng Cơ sở Dữ liệu – Polyglot Persistence (4 Hệ quản trị CSDL chuyên biệt)

| Cơ sở dữ liệu | Dịch vụ sở hữu | Lý do lựa chọn & Bài toán giải quyết |
| :--- | :--- | :--- |
| **MariaDB `11.7`** | `core-business-service` | Đảm bảo toàn vẹn giao dịch **ACID** và khóa bi quan (`SELECT ... FOR UPDATE`) cho ~40 bảng nghiệp vụ đặt phòng, lịch tồn kho theo ngày, voucher, thanh toán và bảng `outbox_events`. |
| **PostgreSQL `16` + `pgvector`** | `ai-service` | Lưu trữ vector `768` chiều với chỉ mục **HNSW Cosine Distance (`<=>`)** tìm kiếm ngữ nghĩa tốc độ cao, quản lý migration bằng **Flyway**, và lưu bền vững lịch sử hội thoại (`conversations`, `chat_messages`). |
| **MongoDB `7.0`** | `tracking-service` | NoSQL Document DB tối ưu cho tải ghi tần suất cao (*write-heavy clickstream*), cấu trúc `payload` động, đánh Compound Index & **TTL Index tự động xóa sau 90 ngày**. |
| **Redis `7`** | `core-business-service` & `ai-service` | In-Memory Data Store tốc độ `< 1ms` phục vụ giữ chỗ phòng tạm thời, bộ nhớ ngắn hạn hội thoại AI và cache vector câu hỏi. |

### 2.4. Hạ tầng Triển khai (`infrastructure/` — [`docker-compose.yml`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/infrastructure/docker-compose.yml))
* Điều phối **11 Docker Containers** chỉ bằng **1 lệnh duy nhất**, có Healthcheck kiểm soát thứ tự khởi động và mạng nội bộ cô lập `mego_internal_net` (ẩn hoàn toàn các cổng `8081`, `8082`, `8083` khỏi máy host).

---

## PHẦN 3: Chuyên sâu Sử dụng Redis trong Dự án (Ở đâu – Như thế nào – Lợi ích)

Trong dự án MeGo, **Redis 7** được sử dụng ở **3 vị trí cốt lõi** trải trên cả `core-business-service` và `ai-service`:

### 3.1. Vị trí 1 (`core-business-service`): Giữ chỗ phòng tạm thời chống tranh chấp (`Temporary Room Hold`)
* **Mã nguồn:** [`RedisBookingHoldService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/core-business-service/src/main/java/com/mego/backend/customer/internal/service/RedisBookingHoldService.java), [`HotelGuestService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/core-business-service/src/main/java/com/mego/backend/hotel/internal/service/HotelGuestService.java), [`BookingPaymentFlowService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/core-business-service/src/main/java/com/mego/backend/payment/internal/service/BookingPaymentFlowService.java).
* **Dùng khi nào?** Ngay khoảnh khắc khách hàng bấm **"Chọn phòng"** ở trang chi tiết khách sạn để chuyển sang màn hình điền thông tin đặt phòng (`BookingForm`).
* **Cơ chế hoạt động:**
  * Lưu kiểu **Redis String** theo từng đêm lưu trú:
    `hold:room:{roomTypeId}:date:{yyyy-MM-dd}:user:{userId}` = `<số phòng giữ>` với **`TTL = 600 giây (10 phút)`**.
  * Số phòng trống thực tế hiển thị cho các khách hàng khác = `Tồn kho MariaDB - Tổng số phòng các user khác đang giữ trên Redis`. Nếu không đủ phòng ở bất kỳ đêm nào → trả ngay lỗi `409 Conflict` (kèm xóa rollback các key của những đêm vừa tạo trước đó).
  * Khi khách bấm chốt tạo đơn đặt phòng xuống MariaDB (`inventoryReservationService.hold`), hệ thống gọi `releaseTemporaryHold()` **xóa ngay khóa Redis** để tránh trừ trùng 2 lần. Nếu khách đóng tab bỏ dở, sau 10 phút Redis tự hết hạn trả lại phòng.

### 3.2. Vị trí 2 (`ai-service`): Bộ nhớ ngắn hạn cho lịch sử hội thoại AI đa vai trò (`Short-Term Conversation Memory`)
* **Mã nguồn:** [`RedisConversationMemoryService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/ai-service/src/main/java/com/mego/ai/service/RedisConversationMemoryService.java).
* **Dùng khi nào?** Ở mỗi lượt người dùng trò chuyện với Trợ lý AI (`Customer`, `Partner`, `Admin`) để bot nhớ mạch câu chuyện trước đó.
* **Cơ chế hoạt động:**
  * Kiến trúc **Bộ nhớ 2 tầng (Two-Tier Memory)**: Lưu vĩnh viễn toàn bộ lịch sử vào bảng `chat_messages` (PostgreSQL), đồng thời đẩy vào cấu trúc **Redis List** theo key cô lập quyền:
    `chat:{role}:{userId|guest}:{conversationId}`
  * Dùng `RPUSH` + **`LTRIM -10 -1`** để luôn giữ đúng **10 tin nhắn gần nhất** (cửa sổ trượt – *Sliding Window*) kèm **`TTL = 24 giờ`**.
  * Khi đọc ngữ cảnh: Đọc thẳng từ RAM bằng `LRANGE`. Nếu hết TTL (cache miss), tự động đọc 10 câu mới nhất từ PostgreSQL rồi nạp ngược lại (warm-up) lên Redis.

### 3.3. Vị trí 3 (`ai-service`): Bộ nhớ đệm Vector câu hỏi tìm kiếm (`Query Embedding Cache`)
* **Mã nguồn:** [`GeminiEmbeddingClient.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/ai-service/src/main/java/com/mego/ai/client/GeminiEmbeddingClient.java).
* **Dùng khi nào?** Khi người dùng gõ thanh tìm kiếm thông minh MeGo AI hoặc gửi câu hỏi vào khung Chat RAG.
* **Cơ chế hoạt động:**
  * Chuẩn hóa câu hỏi (`trim` + chữ thường), băm bằng **SHA-256**, lưu kiểu **Redis String**:
    `ai:embed:query:{sha256}` = `<JSON mảng vector 768 chiều>` với **`TTL = 24 giờ`**.
  * Nếu câu hỏi phổ biến đã từng được hỏi (ví dụ: *"tìm phòng ở Đà Lạt"*), hệ thống lấy ngay vector 768 chiều từ Redis trong `< 1ms` mà không cần gọi ra ngoài tới Google Gemini API.

### 3.4. Bốn Lợi ích Cốt lõi của Redis trong Dự án
1. **Giảm độ trễ xuống dưới `1ms`:** Truy xuất ngữ cảnh hội thoại và vector câu hỏi trực tiếp trên RAM thay vì đọc ổ đĩa SQL hay chờ hàng trăm mili-giây gọi API Gemini.
2. **Tiết kiệm chi phí & chống chạm ngưỡng Rate Limit API Gemini:** Nhờ tái sử dụng vector của các câu truy vấn trùng lặp trong 24 giờ.
3. **Giải bài toán giữ phòng sạch sẽ nhờ TTL tự hủy:** Khách xem thử rồi thoát không làm khóa cứng dòng dữ liệu trong MariaDB và không cần viết Cronjob quét xóa bản ghi tạm.
4. **Thiết kế Chịu lỗi (Graceful Degradation):** Cả 3 nơi dùng Redis đều bọc `try-catch` an toàn — nếu container Redis dừng hoạt động, hệ thống **không sập** mà tự động chuyển về kiểm tra MariaDB, đọc lịch sử từ PostgreSQL và gọi tính vector trực tiếp.

---

## PHẦN 4: Cơ chế `ai-service` Đọc Dữ liệu từ `core-business-service` (MariaDB) & Hiển thị cho AI

Do tuân thủ **Database-per-Service**, `ai-service` không kết nối thẳng vào MariaDB mà đọc dữ liệu của `core-business-service` qua **2 luồng kết hợp**:

```mermaid
sequenceDiagram
    autonumber
    participant User as Người dùng (FE)
    participant GW as api-gateway (:8080)
    participant AI as ai-service (:8082)
    participant PG as PostgreSQL (pgvector)
    participant MQ as RabbitMQ
    participant Core as core-business-service (:8081)

    Note over Core,PG: LUỒNG 1: Đồng bộ dữ liệu ngữ nghĩa (Khởi động Batch & Sự kiện HOTEL_CHANGED)
    Core->>MQ: Outbox phát sự kiện HOTEL_CHANGED
    MQ->>AI: HotelChangedEventConsumer nhận hotelId (Idempotent)
    AI->>Core: GET /internal/api/hotels/{id} (Header: X-Internal-Token)
    Core-->>AI: Chi tiết khách sạn, tiện ích, chính sách, hạng phòng
    AI->>PG: Chia 4 chunks + đối chiếu SHA-256 + lưu Vector 768 chiều

    Note over User,Core: LUỒNG 2: Đọc dữ liệu thời gian thực ngay lúc Chat (Anti-Hallucination RAG)
    User->>GW: POST /api/chat/customer ("Tìm phòng ở Đà Lạt")
    GW->>AI: Chuyển tiếp kèm X-User-Id, X-User-Role, X-Request-Id
    AI->>PG: 1. Lọc địa danh + Cosine (<=>) lấy Top hotelIds phù hợp
    AI->>Core: 2. POST /internal/api/hotels/realtime-context (danh sách hotelIds)
    Core-->>AI: Trả VERIFIED_CONTEXT (giá & phòng trống thật từ MariaDB) + DTO phòng/ảnh thật
    AI->>AI: 3. Ghép VERIFIED_CONTEXT + Chunks + Redis Memory gửi Gemini Flash
    AI-->>User: Trả câu trả lời tự nhiên + Thẻ phòng trực quan (roomCards) mở đúng link phòng thật
```

1. **Luồng 1 – Đồng bộ dữ liệu tĩnh sang `pgvector` ([`HotelVectorSyncService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/ai-service/src/main/java/com/mego/ai/service/HotelVectorSyncService.java)):**
   * Lúc khởi động (nếu bảng trống hoặc lệch số lượng/slug với MariaDB), `ai-service` gọi `GET /internal/api/hotels` lấy toàn bộ khách sạn đã duyệt từ Core và nhúng hàng loạt qua `:batchEmbedContents`.
   * Khi Partner/Admin thêm, sửa, xóa khách sạn trên MariaDB, sự kiện `HOTEL_CHANGED` qua RabbitMQ kích hoạt [`HotelChangedEventConsumer.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/ai-service/src/main/java/com/mego/ai/consumer/HotelChangedEventConsumer.java) gọi `GET /internal/api/hotels/{id}` cập nhật đúng chunk có mã băm SHA-256 thay đổi.
2. **Luồng 2 – Đọc giá & tồn kho "nóng" từ MariaDB ngay lúc Chat ([`RagContextService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/ai-service/src/main/java/com/mego/ai/service/RagContextService.java)):**
   * **Với Khách hàng (`Customer`/`Guest`):** Dùng `pgvector` lọc ra `matchedHotelIds`, sau đó gọi **`POST /internal/api/hotels/realtime-context`** sang [`InternalCoreApiController.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/core-business-service/src/main/java/com/mego/backend/shared/internalapi/InternalCoreApiController.java) để lấy giá phòng, ảnh phòng thật và số phòng trống chính xác ngay giây phút đó từ MariaDB → vừa ép Gemini trả lời chuẩn xác (`VERIFIED_CONTEXT`), vừa dựng mảng thẻ phòng **`cards` (`ChatRoomCardDto`)** bấm mở thẳng trang chi tiết phòng hoặc đặt phòng nhanh trên chat.
   * **Với Đối tác (`Partner`) & Quản trị viên (`Admin`):** Dùng Strategy Pattern gọi thẳng `POST /internal/api/partners/{partnerId}/chat-context` và `POST /internal/api/admin/chat-context` ở chế độ **chỉ đọc (Read-only)**, cô lập dữ liệu kinh doanh giữa các đối tác.

---

## PHẦN 5: Gợi ý Trả lời Nhanh các Câu hỏi Phản biện Thường gặp

| Câu hỏi của Hội đồng | Ý chính trả lời ngắn gọn, đắt giá |
| :--- | :--- |
| **1. Tại sao không tách hết 12 module trong Core thành 12 Microservices luôn?** | Đặt phòng, trừ tồn kho theo đêm, áp mã giảm giá và tạo thanh toán đòi hỏi **toàn vẹn giao dịch ACID tức thời**. Giữ chúng trong `core-business-service` theo chuẩn **Spring Modulith** giúp tránh Distributed Transaction (2PC/Saga phức tạp) và giảm độ trễ mạng, trong khi vẫn tách riêng được `ai-service` và `tracking-service` là 2 phần có tải và loại CSDL khác biệt. |
| **2. Mở API `/internal/api/**` cho AI đọc dữ liệu Core thì bảo mật thế nào?** | Bảo vệ **3 lớp**: (1) Cổng `8081` chỉ mở trong mạng nội bộ Docker `mego_internal_net`, (2) `api-gateway` chặn cứng mọi URL `/internal/**` từ ngoài vào bằng lỗi `403 Forbidden`, (3) Request nội bộ bắt buộc có khóa `X-Internal-Token` so sánh hằng thời gian. |
| **3. Nếu khách giữ phòng trên Redis 10 phút rồi chốt đơn xuống MariaDB thì có bị trừ phòng 2 lần không?** | Không. Ngay trong bước tạo đơn giữ tồn kho xuống MariaDB (`BookingPaymentFlowService`), hệ thống gọi `redisBookingHoldService.releaseTemporaryHold()` xóa ngay khóa Redis của khách đó để bàn giao quyền kiểm soát tồn kho sang MariaDB. |
| **4. Nếu `core-business-service` hoặc `Redis` bị quá tải/sập thì `ai-service` có chết theo không?** | Không bị lỗi dây chuyền (*Cascading Failure*). `CoreBusinessClient` có **Resilience4j `CircuitBreaker` + `TimeLimiter`** tự động chuyển sang *Safe Fallback* từ metadata của `pgvector` (kèm lệnh cấm AI bịa số phòng trống), còn các thao tác Redis đều có fallback tự động về PostgreSQL/MariaDB. |
