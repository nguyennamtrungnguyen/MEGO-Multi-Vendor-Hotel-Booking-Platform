# Hướng dẫn Chạy Dự án MeGo bằng Docker & Docker Compose

Dự án **MeGo Multi-Vendor Hotel Booking Platform** đã được cấu hình trọn bộ Docker gồm 3 dịch vụ chính:
1. **Database (`mego_mariadb`)**: MariaDB 11.4 lưu trữ dữ liệu bền vững (Persistent Volume).
2. **Backend (`mego_backend`)**: Spring Boot (Java 21) tự động khởi tạo kết nối MariaDB.
3. **Frontend (`mego_frontend`)**: React 19 + Vite được đóng gói và phân phối bằng Nginx Reverse Proxy.

---

## 🚀 1. Yêu cầu Tiền đề (Prerequisites)
- Đã cài đặt [Docker Desktop](https://www.docker.com/products/docker-desktop/) (trên Windows / macOS) hoặc [Docker Engine & Compose](https://docs.docker.com/engine/install/) (trên Linux).
- Đảm bảo Docker Daemon đang chạy (`docker --version` và `docker compose version`).

---

## ⚡ 2. Khởi chạy Nhanh Toàn bộ Hệ thống

Từ thư mục gốc của dự án (`MEGO–Multi-Vendor-Hotel-Booking-Platform`):

```bash
# 1. Build image và khởi động các container ở chế độ background (detached mode)
docker compose up -d --build
```

> **Ghi chú**: Lần đầu tiên chạy lệnh này sẽ mất khoảng 2-4 phút để tải base image, cài đặt npm packages và Maven dependencies.

---

## 🌐 3. Địa chỉ Truy cập Dịch vụ

| Phân hệ / Dịch vụ | URL truy cập | Ghi chú |
| :--- | :--- | :--- |
| **Frontend Web** (Guest / Customer / Partner / Admin) | [http://localhost:5173](http://localhost:5173) | Giao diện chính của nền tảng |
| **Backend REST API** | [http://localhost:8080/api](http://localhost:8080/api) | Spring Boot REST endpoints |
| **Mailpit (Hộp thư kiểm tra Email)** | [http://localhost:8025](http://localhost:8025) | Giao diện xem email OTP / thông báo tức thì |
| **MariaDB Database** | `localhost:3306` | User: `root`, Password: `rootpassword` |

---

## 🛠️ 4. Các Lệnh Quản trị Thông dụng

### Xem trạng thái các container:
```bash
docker compose ps
```

### Theo dõi log thời gian thực:
```bash
# Xem log tất cả các dịch vụ
docker compose logs -f

# Xem log riêng Backend Spring Boot
docker compose logs -f backend

# Xem log riêng Database
docker compose logs -f mariadb

# Xem log riêng Frontend Nginx
docker compose logs -f frontend
```

### Khởi động lại một dịch vụ cụ thể:
```bash
docker compose restart backend
```

### Dừng toàn bộ hệ thống:
```bash
# Dừng nhưng giữ nguyên dữ liệu trong database
docker compose down

# Dừng và xóa toàn bộ dữ liệu database (Reset sạch từ đầu)
docker compose down -v
```

---

## 📁 5. Cấu trúc Cấu hình Docker trong Dự án

```text
MEGO–Multi-Vendor-Hotel-Booking-Platform/
├── docker-compose.yml           # File điều phối khởi chạy toàn bộ 3 container
├── .env.example                 # Mẫu biến môi trường
├── DOCKER_GUIDE.md              # File hướng dẫn này
│
├── backend/
│   ├── Dockerfile               # Multi-stage build (Maven JDK 21 -> Eclipse Temurin JRE 21)
│   └── .dockerignore            # Bỏ qua target/, .mvn, file rác
│
└── frontend/
    ├── Dockerfile               # Multi-stage build (Node.js 20 Alpine -> Nginx Alpine)
    ├── nginx.conf               # Cấu hình Single Page App routing & /api/ reverse proxy
    └── .dockerignore            # Bỏ qua node_modules/, dist/
```

