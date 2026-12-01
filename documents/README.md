# TÀI LIỆU DỰ ÁN MEGO (MEGO KNOWLEDGE BASE)

Chào mừng bạn đến với kho tài liệu kỹ thuật toàn diện của nền tảng **MEGO – Multi-Vendor Hotel Booking Platform**.

Kho tài liệu này được cấu trúc thành **4 nhóm chính** bao quát toàn bộ kiến trúc, cơ sở dữ liệu, hướng dẫn vận hành và tài liệu thuyết trình bảo vệ đồ án:

---

## 🎤 0. `04-presentation-and-defense/` — Tài liệu Thuyết trình & Bảo vệ Đồ án (Khuyên đọc đầu tiên)
Tổng hợp cô đọng phục vụ làm Slide thuyết trình và hỏi – đáp phản biện trước Hội đồng:

* [**01. Tài liệu Thuyết trình & Bảo vệ Đồ án MEGO**](./04-presentation-and-defense/01_TAI_LIEU_THUYET_TRINH_DO_AN_MEGO.md): Hành trình tiến hóa kiến trúc 3 giai đoạn (Layered → Spring Modulith → Microservices), hệ sinh thái công nghệ FE–BE–DB, phân tích chuyên sâu 3 tác vụ Redis, cơ chế `ai-service` đọc dữ liệu thực tế từ `core-business-service` (MariaDB) chống ảo giác, và bộ câu hỏi phản biện trọng tâm.
* [Tổng quan Chi tiết Toàn Dự án (`PROJECT_OVERVIEW.md`)](./PROJECT_OVERVIEW.md): Đặc tả chi tiết từng microservice và cấu trúc dự án.
* [Bộ 71 Ảnh Giao diện Thực tế (`image-review-project/`)](./image-review-project/): Hình ảnh toàn bộ màn hình của 4 phân hệ `guest`, `customer`, `partner`, `admin`.

---

## 📁 1. `01-system-architecture/` — Kiến trúc Hệ thống & Hạ tầng
Thư mục này dành cho việc nắm bắt bức tranh toàn cảnh, kiến trúc phân tán và mô hình mạng của hệ thống:

* [01. Tổng quan & Kiến trúc Toàn cảnh Hệ thống](./01-system-architecture/01_TONG_QUAN_VA_KIEN_TRUC_HE_THONG.md): Giới thiệu các nhóm người dùng (Guest, Customer, Partner, Admin), sơ đồ High-level Microservices, các nguyên tắc thiết kế Bounded Context và Polyglot Persistence.
* [02. Hạ tầng Docker & Giao tiếp Mạng Nội bộ](./01-system-architecture/02_HA_TANG_DOCKER_VA_GIAO_TIEP_MANG.md): Phân tích chi tiết 11 Docker containers, mạng bridge `mego_internal_net`, chiến lược phân quyền cổng, Named Volumes và thứ tự khởi động kiểm tra sức khỏe (xem thêm [`DOCKER_GUIDE.md`](./DOCKER_GUIDE.md)).
* [03. Kiến trúc Hướng sự kiện: RabbitMQ & Transactional Outbox](./01-system-architecture/03_EVENT_DRIVEN_RABBITMQ_VA_OUTBOX.md): Cơ chế giải quyết bài toán Dual-Write bằng Transactional Outbox Pattern, cấu hình Topic Exchange (`HOTEL_CHANGED`, `BOOKING_CONFIRMED`, `CANCEL_BOOKING`), Dead Letter Queue (DLQ) và tính Idempotency.
* [04. Bảo mật Hệ thống: Stateless JWT & API Gateway](./01-system-architecture/04_SECURITY_JWT_VA_API_GATEWAY.md): Cơ chế xác thực JWT không trạng thái, phân quyền người dùng RBAC, ngăn chặn truy cập trái phép vào `/internal/**`, và truy vết phân tán với `X-Request-Id`.

---

## 📁 2. `02-services-and-database/` — Chi tiết Dịch vụ & Cơ sở Dữ liệu
Thư mục đi sâu vào chi tiết mã nguồn, logic nghiệp vụ và lược đồ cơ sở dữ liệu của từng Microservice:

* [01. Core Business Service & Spring Modulith](./02-services-and-database/01_CORE_BUSINESS_SERVICE.md): Phân tích 12 domain modules, quy trình giữ phòng chống Overbooking, logic tính toán giá phòng và chiết khấu voucher (xem thêm [`api-payment-flow.md`](./api-payment-flow.md) và [`ADMIN_GUIDE.md`](./ADMIN_GUIDE.md)).
* [02. AI Service & PostgreSQL pgvector](./02-services-and-database/02_AI_SERVICE_VA_PGVECTOR.md): Kiến trúc phân tầng Layered + Strategy 3 vai trò (`Customer`, `Partner`, `Admin`), kỹ thuật Semantic Vector Search (`gemini-embedding-001` 768 chiều, Cosine Distance), chu trình RAG chống bịa đặt (Anti-Hallucination) và Circuit Breaker Resilience4j.
* [03. Tracking Service & MongoDB](./02-services-and-database/03_TRACKING_SERVICE_VA_MONGODB.md): Kiến trúc phân tầng Layered, cấu trúc tài liệu sự kiện người dùng (Clickstream), thuật toán tính điểm độ hot khách sạn (Popularity Score).
* [04. Thiết kế Cơ sở Dữ liệu & Từ điển Dữ liệu (Data Dictionary)](./02-services-and-database/04_DATABASE_DESIGN_VA_DATA_DICTIONARY.md): Đặc tả chi tiết 4 CSDL: MariaDB (40+ bảng), PostgreSQL (`pgvector` HNSW index), MongoDB (collection `tracking_events`) và Redis 7 (3 mẫu key cốt lõi).
* [05. API Gateway & Frontend React 19](./02-services-and-database/05_API_GATEWAY_VA_FRONTEND.md): Cấu hình định tuyến Spring Cloud Gateway, CORS tập trung, kiến trúc 4 phân hệ Frontend (React 19, Redux Toolkit, React Router v7, i18n).

---

## 📁 3. `03-onboarding-and-development/` — Hướng dẫn Phát triển & Xử lý Sự cố
Thư mục hướng dẫn chi tiết cho thành viên phát triển và vận hành hệ thống:

* [01. Hướng dẫn Khởi động Nhanh (Quickstart)](./03-onboarding-and-development/01_QUICKSTART_CHO_THANH_VIEN_MOI.md): Cài đặt môi trường từ A-Z, chạy toàn bộ dự án chỉ bằng 1 lệnh duy nhất, danh sách tài khoản kiểm thử có sẵn đầy đủ các quyền.
* [02. Hướng dẫn Kết nối Database & Debug](./03-onboarding-and-development/02_HUONG_DAN_KET_NOI_DATABASE_VA_DEBUG.md): Cách kết nối HeidiSQL (MariaDB port `3307`, PostgreSQL port `5432`), MongoDB Compass (port `27017`), RabbitMQ Dashboard (port `15672`) và Mailpit (port `8025`).
* [03. Quy trình Phát triển Tính năng Mới (Development Workflow)](./03-onboarding-and-development/03_QUY_TRINH_PHAT_TRIEN_TINH_NANG_MOI.md): Quy ước phân tầng Layered Architecture bắt buộc, quy trình 5 bước thêm API mới, phát sinh sự kiện Outbox, kiểm tra đóng gói Maven.
* [04. Xử lý Sự cố Thường gặp (Troubleshooting & FAQ)](./03-onboarding-and-development/04_TROUBLESHOOTING_VA_FAQ.md): Hướng dẫn giải quyết các lỗi hay gặp khi chạy môi trường Docker và local.

---

*(Ngoài ra, thư mục [`technical-defense/`](./technical-defense/00_SOURCE_EVIDENCE_INDEX.md) chứa chỉ mục chứng cứ mã nguồn thực tế và bộ câu hỏi chuyên sâu về giải pháp kỹ thuật AI/RAG).*
