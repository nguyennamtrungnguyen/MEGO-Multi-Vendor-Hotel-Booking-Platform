# HƯỚNG DẪN KHỞI ĐỘNG NHANH CHO THÀNH VIÊN MỚI (ONBOARDING QUICKSTART)

> **Tài liệu thuộc:** Thư mục `docs/03-onboarding-and-development`  
> **Mục tiêu:** Giúp thành viên mới cài đặt, cấu hình và chạy thành công toàn bộ hệ thống MEGO trong vòng 10 phút.

---

## 1. Yêu cầu Tiên quyết về Phần mềm (Prerequisites)

Trước khi bắt đầu, hãy đảm bảo máy tính của bạn đã cài đặt các công cụ sau:

1. **Git:** Để quản lý mã nguồn.
2. **Docker Desktop:** Phiên bản 24.0+ (Bắt buộc bật tính năng Docker Compose v2).
3. **Java Development Kit (JDK):** **Java 21** (Khuyên dùng Eclipse Temurin JDK 21 hoặc Oracle JDK 21).
4. **Apache Maven:** Phiên bản 3.9+ (để build backend).
5. **Node.js:** Phiên bản 20+ LTS và npm (để phát triển frontend).
6. **Công cụ Quản trị Cơ sở Dữ liệu (GUI):**
   * **HeidiSQL** hoặc **DBeaver**: Để xem MariaDB và PostgreSQL.
   * **MongoDB Compass**: Để xem MongoDB.

---

## 2. Các Bước Khởi chạy Hệ thống Chỉ với 1 Lệnh

### Bước 1: Sao chép repository về máy
```bash
git clone <URL_CUA_REPO>
cd MEGO–Multi-Vendor-Hotel-Booking-Platform
```

### Bước 2: Chuẩn bị file biến môi trường (`.env`)
Dự án đã có sẵn file mẫu `.env.example`. Hãy tạo file `.env` ở thư mục gốc:
```bash
cp .env.example .env
cp .env.example infrastructure/.env
```

*(Tuỳ chọn) Nếu bạn muốn kiểm tra tính năng AI sinh nội dung thực tế từ Google Gemini, hãy mở file `.env` và điền khoá API cá nhân vào dòng:*
```env
GEMINI_API_KEY=AIzaSy...
```

### Bước 3: Khởi chạy toàn bộ hệ thống bằng Docker Compose
Đứng tại thư mục gốc của dự án, mở Terminal / PowerShell và chạy:

```powershell
docker compose -f infrastructure/docker-compose.yml up -d --build
```

Lệnh này sẽ tự động:
1. Tạo mạng nội bộ `mego_internal_net` và các Docker Named Volumes.
2. Khởi động 6 dịch vụ hạ tầng (MariaDB, PostgreSQL pgvector, Redis, MongoDB, RabbitMQ, Mailpit).
3. Biên dịch và đóng gói 4 dịch vụ Backend (`core`, `ai`, `tracking`, `gateway`).
4. Build ứng dụng React 19 Frontend và khởi chạy web server Nginx.
5. `CoreDataSeeder` sẽ tự động nạp sẵn dữ liệu mẫu (8 khách sạn, hạng phòng, tiện ích, voucher, tài khoản test).

---

## 3. Danh sách Địa chỉ Truy cập Ứng dụng & Dịch vụ

Sau khi khởi chạy thành công, bạn có thể mở trình duyệt để truy cập:

| Ứng dụng / Công cụ | Địa chỉ URL | Ghi chú |
| :--- | :--- | :--- |
| **Giao diện Web MEGO** | **`http://localhost:5173`** | Trang chủ đặt phòng khách sạn, giao diện người dùng. |
| **API Gateway** | `http://localhost:8080` | Điểm vào chính của toàn bộ Backend API. |
| **RabbitMQ Management** | **`http://localhost:15672`** | Đăng nhập: user `guest` / pass `guest`. |
| **Mailpit Web UI (Mock Email)** | **`http://localhost:8025`** | Hộp thư xem mã OTP xác thực email và email booking. |
| **MariaDB (Core Database)** | `127.0.0.1:3307` | Kết nối qua HeidiSQL (user `root`, pass mặc định `sapassword`). |
| **PostgreSQL (AI Vector DB)** | `127.0.0.1:5432` | Kết nối qua HeidiSQL/DBeaver (user `mego_ai`, pass `mego_ai_pass_2026`). |
| **MongoDB (Tracking DB)** | `mongodb://127.0.0.1:27017` | Kết nối qua MongoDB Compass (database `mego_tracking`). |

---

## 4. Danh sách Tài khoản Kiểm thử Có sẵn (Test Credentials)

Hệ thống đã được nạp sẵn 4 tài khoản đại diện cho đầy đủ các nhóm quyền để bạn đăng nhập ngay:

| Vai trò (Role) | Email đăng nhập | Mật khẩu | Mục đích kiểm thử |
| :--- | :--- | :--- | :--- |
| **ADMIN** | `admin@mego.vn` | `Admin@123` | Quản trị sàn, duyệt hồ sơ đối tác, quản lý danh mục. |
| **CUSTOMER** | `customer@mego.vn` | `Customer@123` | Khách hàng VIP có sẵn 1500 điểm thưởng, đặt phòng, chat AI. |
| **CUSTOMER (2)** | `khachhang@gmail.com` | `12345678` | Khách hàng phổ thông có sẵn 350 điểm thưởng. |
| **PARTNER (Approved)** | `partner@mego.vn` | `Partner@123` | Đối tác đã được duyệt (Furama Resort & Sunrise Group), xem phòng và doanh thu. |
| **PARTNER (Pending)** | `partner.pending@mego.vn`| `Partner@123` | Đối tác đang chờ Admin duyệt hồ sơ pháp lý. |
| **PARTNER (Rejected)** | `partner.rejected@mego.vn`| `Partner@123` | Đối tác bị từ chối duyệt (xem lý do từ chối). |

---

## 5. Các Lệnh Thường dùng Khi Vận hành

```powershell
# 1. Kiểm tra trạng thái sức khỏe toàn bộ containers
docker compose -f infrastructure/docker-compose.yml ps

# 2. Xem log theo thời gian thực của một service cụ thể (VD: core-business-service)
docker compose -f infrastructure/docker-compose.yml logs -f core-business-service

# 3. Xem log tất cả các services
docker compose -f infrastructure/docker-compose.yml logs -f

# 4. Khởi động lại một service cụ thể sau khi chỉnh sửa
docker compose -f infrastructure/docker-compose.yml restart ai-service

# 5. Dừng toàn bộ hệ thống
docker compose -f infrastructure/docker-compose.yml down

# 6. Dừng toàn bộ hệ thống VÀ xóa sạch dữ liệu volumes để nạp lại từ đầu
docker compose -f infrastructure/docker-compose.yml down -v
```

