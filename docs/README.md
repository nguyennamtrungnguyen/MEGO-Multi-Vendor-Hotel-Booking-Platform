# TÀI LIỆU DỰ ÁN MEGO (MEGO KNOWLEDGE BASE)

Chào mừng bạn đến với kho tài liệu kỹ thuật toàn diện của nền tảng **MEGO – Multi-Vendor Hotel Booking Platform**.

Kho tài liệu này được cấu trúc thành **3 thư mục chính** bao quát toàn bộ vòng đời phát triển, kiến trúc, cơ sở dữ liệu và hướng dẫn vận hành hệ thống:

---

## 📁 1. `01-system-architecture/` — Kiến trúc Hệ thống & Hạ tầng
Thư mục này dành cho việc nắm bắt bức tranh toàn cảnh, kiến trúc phân tán và mô hình mạng của hệ thống:

* [01. Tổng quan & Kiến trúc Toàn cảnh Hệ thống](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/01-system-architecture/01_TONG_QUAN_VA_KIEN_TRUC_HE_THONG.md): Giới thiệu các nhóm người dùng (Guest, Customer, Partner, Admin), sơ đồ High-level Microservices, các nguyên tắc thiết kế Bounded Context và Polyglot Persistence.
* [02. Hạ tầng Docker & Giao tiếp Mạng Nội bộ](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/01-system-architecture/02_HA_TANG_DOCKER_VA_GIAO_TIEP_MANG.md): Phân tích chi tiết 11 Docker containers, mạng bridge `mego_internal_net`, chiến lược phân quyền cổng, Named Volumes và thứ tự khởi động kiểm tra sức khỏe.
* [03. Kiến trúc Hướng sự kiện: RabbitMQ & Transactional Outbox](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/01-system-architecture/03_EVENT_DRIVEN_RABBITMQ_VA_OUTBOX.md): Cơ chế giải quyết bài toán Dual-Write bằng Transactional Outbox Pattern, cấu hình Topic Exchange, Dead Letter Queue (DLQ) và tính Idempotency.
* [04. Bảo mật Hệ thống: Stateless JWT & API Gateway](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/01-system-architecture/04_SECURITY_JWT_VA_API_GATEWAY.md): Cơ chế xác thực JWT không trạng thái, phân quyền người dùng RBAC, ngăn chặn truy cập trái phép vào `/internal/**`, và truy vết phân tán với `X-Request-Id`.

---

## 📁 2. `02-services-and-database/` — Chi tiết Dịch vụ & Cơ sở Dữ liệu
Thư mục đi sâu vào chi tiết mã nguồn, logic nghiệp vụ và lược đồ cơ sở dữ liệu của từng Microservice:

* [01. Core Business Service & Spring Modulith](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/02-services-and-database/01_CORE_BUSINESS_SERVICE.md): Phân tích 12 domain modules, quy trình giữ phòng chống Overbooking, logic tính toán giá phòng và chiết khấu voucher.
* [02. AI Service & PostgreSQL pgvector](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/02-services-and-database/02_AI_SERVICE_VA_PGVECTOR.md): Kiến trúc phân tầng Layered, kỹ thuật Semantic Vector Search (768 chiều, Cosine Distance), chu trình RAG chống bịa đặt (Anti-Hallucination), cơ chế Circuit Breaker Resilience4j.
* [03. Tracking Service & MongoDB](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/02-services-and-database/03_TRACKING_SERVICE_VA_MONGODB.md): Kiến trúc phân tầng Layered, cấu trúc tài liệu sự kiện người dùng (Clickstream), thuật toán tính điểm độ hot khách sạn (Popularity Score).
* [04. Thiết kế Cơ sở Dữ liệu & Từ điển Dữ liệu (Data Dictionary)](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/02-services-and-database/04_DATABASE_DESIGN_VA_DATA_DICTIONARY.md): Đặc tả chi tiết 4 CSDL: MariaDB (40+ bảng), PostgreSQL (pgvector HNSW index), MongoDB (collection `tracking_events`) và Redis Cache.
* [05. API Gateway & Frontend React 19](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/02-services-and-database/05_API_GATEWAY_VA_FRONTEND.md): Cấu hình định tuyến Spring Cloud Gateway, CORS tập trung, kiến trúc 4 phân hệ Frontend (Guest, Customer, Partner, Admin).

---

## 📁 3. `03-onboarding-and-development/` — Hướng dẫn Phát triển & Xử lý Sự cố
Thư mục "cầm tay chỉ việc" cho bất kỳ thành viên mới nào gia nhập dự án:

* [01. Hướng dẫn Khởi động Nhanh (Quickstart)](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/03-onboarding-and-development/01_QUICKSTART_CHO_THANH_VIEN_MOI.md): Cài đặt môi trường từ A-Z, chạy toàn bộ dự án chỉ bằng 1 lệnh duy nhất, danh sách tài khoản kiểm thử có sẵn đầy đủ các quyền.
* [02. Hướng dẫn Kết nối Database & Debug](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/03-onboarding-and-development/02_HUONG_DAN_KET_NOI_DATABASE_VA_DEBUG.md): Cách kết nối HeidiSQL (MariaDB port 3307, PostgreSQL port 5432), MongoDB Compass (port 27017), RabbitMQ Dashboard (port 15672) và Mailpit (port 8025).
* [03. Quy trình Phát triển Tính năng Mới (Development Workflow)](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/03-onboarding-and-development/03_QUY_TRINH_PHAT_TRIEN_TINH_NANG_MOI.md): Quy ước phân tầng Layered Architecture bắt buộc, quy trình 5 bước thêm API mới, phát sinh sự kiện Outbox, kiểm tra đóng gói Maven.
* [04. Xử lý Sự cố Thường gặp (Troubleshooting & FAQ)](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/docs/03-onboarding-and-development/04_TROUBLESHOOTING_VA_FAQ.md): Hướng dẫn giải quyết các lỗi hay gặp: Database trống trong HeidiSQL, lỗi Connection Refused ban đầu, lỗi UTF-8 BOM, lỗi bộ nhớ Java CDS, xung đột cổng.

---

*(Ngoài ra, thư mục `technical-defense/` chứa các tài liệu chuyên sâu phục vụ thuyết minh và bảo vệ giải pháp kỹ thuật AI/RAG trước hội đồng).*

