# HẠ TẦNG DOCKER & GIAO TIẾP MẠNG NỘI BỘ

> **Tài liệu thuộc:** Thư mục `docs/01-system-architecture`  
> **Cấu hình gốc:** `infrastructure/docker-compose.yml`

---

## 1. Toàn cảnh 11 Containers trong Hệ thống

Toàn bộ hệ thống MEGO gồm **11 containers** chạy trên cùng một mạng bridge Docker duy nhất mang tên **`mego_internal_net`**.

| STT | Tên Container | Image gốc | Port Host (Máy thật) | Port Container | Mục đích |
| :---: | :--- | :--- | :---: | :---: | :--- |
| **1** | `mego_mariadb` | `mariadb:11.7` | **`3307`** | `3306` | CSDL quan hệ chính cho `core-business-service`. |
| **2** | `mego_postgres_ai` | `pgvector/pgvector:pg16` | **`5432`** | `5432` | CSDL Vector Embeddings cho `ai-service`. |
| **3** | `mego_redis` | `redis:7-alpine` | *(Nội bộ)* | `6379` | Giữ chỗ phòng tạm thời (Core), bộ nhớ chat ngắn hạn & cache query vector (AI). |
| **4** | `mego_mongodb` | `mongo:7.0` | **`27017`** | `27017` | CSDL NoSQL lưu sự kiện tracking người dùng. |
| **5** | `mego_rabbitmq` | `rabbitmq:3.13-management-alpine`| **`15672`** | `5672`, `15672` | Message Broker & Web Console quản trị RabbitMQ. |
| **6** | `mego_mailpit` | `axllent/mailpit:latest` | **`8025`**, **`1025`** | `8025`, `1025` | Mock SMTP Server + Web UI xem email OTP/Booking. |
| **7** | `mego_core_business_service` | Build từ `core-business-service` | *(Qua Gateway)* | `8081` | Service nghiệp vụ lõi (Spring Boot Modulith). |
| **8** | `mego_tracking_service` | Build từ `tracking-service` | *(Qua Gateway)* | `8083` | Service theo dõi hành vi người dùng (Spring Boot). |
| **9** | `mego_ai_service` | Build từ `ai-service` | *(Qua Gateway)* | `8082` | Service trợ lý AI & Vector Search (Spring AI). |
| **10**| `mego_api_gateway` | Build từ `api-gateway` | **`8080`** | `8080` | Cổng vào Backend duy nhất ra thế giới bên ngoài. |
| **11**| `mego_frontend` | Build từ `frontend` (Nginx) | **`5173`** | `80` | Single Page App React 19 + Reverse Proxy Nginx. |

---

## 2. Quy tắc Phân quyền Cổng & Bảo mật Mạng (Port Exposure Strategy)

Hệ thống tuân thủ nguyên tắc **Bảo mật theo chiều sâu (Defense in Depth)**:

```mermaid
graph LR
    UserBrowser["Browser Người dùng<br/>(Internet / Máy Host)"]

    subgraph ExposedPorts["Cổng Công Khai (Host Exposed)"]
        P5173["Port 5173: Frontend Web UI"]
        P8080["Port 8080: API Gateway"]
        P8025["Port 8025: Mailpit Web UI"]
        P15672["Port 15672: RabbitMQ Dashboard"]
        P3307["Port 3307: MariaDB (Dev debug)"]
        P5432["Port 5432: PostgreSQL (Dev debug)"]
        P27017["Port 27017: MongoDB (Dev debug)"]
    end

    subgraph InternalOnly["Vùng An Toàn Nội Bộ (Không mở port ra Host)"]
        Core["core-business-service (8081)"]
        AI["ai-service (8082)"]
        Tracking["tracking-service (8083)"]
        Redis["redis (6379)"]
    end

    UserBrowser --> P5173
    UserBrowser --> P8080
    UserBrowser -. "Chỉ dành cho Dev" .-> P8025
    UserBrowser -. "Chỉ dành cho Dev" .-> P15672
    UserBrowser -. "HeidiSQL" .-> P3307
    UserBrowser -. "HeidiSQL" .-> P5432
    UserBrowser -. "Compass" .-> P27017

    P8080 --> Core
    P8080 --> AI
    P8080 --> Tracking
    AI --> Redis
```

> [!IMPORTANT]
> **Quy tắc bảo mật Production:**
> 1. Ba microservices nội bộ (`core-business-service`, `ai-service`, `tracking-service`) **chỉ expose cổng trong mạng nội bộ**, tuyệt đối không publish port ra host. Mọi truy cập của khách hàng và đối tác bắt buộc phải đi qua cổng `8080` của `api-gateway`.
> 2. Các cổng Database (`3307`, `5432`, `27017`) được mở nhằm mục đích hỗ trợ lập trình viên (Developer) sử dụng công cụ đồ họa như HeidiSQL, MongoDB Compass để kiểm tra dữ liệu. Trên môi trường Production thực tế, các cổng này có thể đóng lại bằng cách xóa mục `ports:` trong Compose.

---

## 3. Quản lý Dữ liệu Bền vững (Docker Named Volumes)

Để dữ liệu không bị mất khi container bị tắt hoặc xóa, Compose định nghĩa 6 Named Volumes:

1. **`mariadb_data`**: Gắn vào `/var/lib/mysql` trong `mego_mariadb` (lưu trữ toàn bộ bảng nghiệp vụ, tài khoản, khách sạn, booking).
2. **`postgres_ai_data`**: Gắn vào `/var/lib/postgresql/data` trong `mego_postgres_ai` (lưu trữ vector embeddings 768 chiều và lịch sử chat).
3. **`redis_data`**: Gắn vào `/data` trong `mego_redis` (lưu cache truy vấn vector và bộ nhớ hội thoại).
4. **`mongodb_data`**: Gắn vào `/data/db` trong `mego_mongodb` (lưu trữ log sự kiện tracking hành vi người dùng).
5. **`rabbitmq_data`**: Gắn vào `/var/lib/rabbitmq` trong `mego_rabbitmq` (lưu trữ hàng đợi tin nhắn bền vững).
6. **`uploads_data`**: Gắn vào `/app/uploads` trong `mego_core_business_service` (lưu trữ ảnh đại diện, ảnh phòng, hồ sơ pháp lý đối tác).

---

## 4. Cơ chế Healthcheck & Thứ tự Khởi động

Hệ thống được thiết kế với cơ chế kiểm tra sức khỏe tự động (`healthcheck`) và mối quan hệ phụ thuộc (`depends_on: condition: service_healthy`):

1. **Giai đoạn 1:** Khởi động 6 dịch vụ nền tảng:
   * MariaDB $\rightarrow$ Kiểm tra bằng lệnh `healthcheck.sh --connect --innodb_initialized`.
   * PostgreSQL $\rightarrow$ Kiểm tra bằng lệnh `pg_isready`.
   * Redis $\rightarrow$ Kiểm tra bằng `redis-cli ping`.
   * MongoDB $\rightarrow$ Kiểm tra bằng `mongosh --eval "db.adminCommand('ping')"`.
   * RabbitMQ $\rightarrow$ Kiểm tra bằng `rabbitmq-diagnostics -q ping`.
2. **Giai đoạn 2:** Khởi động Microservices nghiệp vụ:
   * `core-business-service`: Chỉ khởi động sau khi **MariaDB** và **RabbitMQ** đã Healthy.
   * `tracking-service`: Chỉ khởi động sau khi **MongoDB** và **RabbitMQ** đã Healthy.
   * `ai-service`: Chỉ khởi động sau khi **PostgreSQL**, **Redis**, **RabbitMQ** và **Core Business Service** đã Healthy.
3. **Giai đoạn 3:** Khởi động Gateway & Frontend:
   * `api-gateway`: Chỉ mở cổng sau khi cả 3 services nghiệp vụ đã sẵn sàng.
   * `frontend`: Khởi động sau khi Gateway đã Healthy.

