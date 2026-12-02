# Hướng dẫn Vận hành Hệ thống Microservices MeGo bằng Docker Compose

Dự án **MeGo – Multi-Vendor Hotel Booking Platform** vận hành trên kiến trúc **Microservices** được điều phối tập trung tại [`../infrastructure/docker-compose.yml`](../infrastructure/docker-compose.yml).

---

## 1. Danh sách Container trong Hệ thống

| Container | Image / Build Context | Cổng nội bộ (`mego_internal_net`) | Cổng publish ra Host | Vai trò |
| :--- | :--- | :---: | :---: | :--- |
| `mego_api_gateway` | `../api-gateway` | `8080` | **`8080:8080`** | Điểm vào duy nhất cho REST API, xác thực JWT, gắn `X-User-Id`/`X-Request-Id`, chặn `/internal/**` |
| `mego_core_business_service` | `../core-business-service` | `8081` | *Không publish* | Nghiệp vụ cốt lõi (12 module Spring Modulith), Transactional Outbox, Internal REST API |
| `mego_ai_service` | `../ai-service` | `8082` | *Không publish* | AI Chatbox, Anti-Hallucination RAG, Vector Search (`pgvector`), RabbitMQ Consumer (`HOTEL_CHANGED`) |
| `mego_tracking_service` | `../tracking-service` | `8083` | *Không publish* | Thu thập hành vi người dùng & thống kê, RabbitMQ Consumer (`BOOKING_CONFIRMED`, `CANCEL_BOOKING`) |
| `mego_frontend` | `../frontend` | `80` | **`5173:80`** | Giao diện React 19 + TypeScript + Nginx Reverse Proxy |
| `mego_mariadb` | `mariadb:11.7` | `3306` | *Không publish* | CSDL quan hệ dành riêng cho `core-business-service` |
| `mego_postgres_ai` | `pgvector/pgvector:pg16` | `5432` | *Không publish* | CSDL PostgreSQL 16 + `pgvector` (768 chiều) dành riêng cho `ai-service` |
| `mego_redis` | `redis:7-alpine` | `6379` | *Không publish* | Giữ phòng tạm thời 10 phút (`core-business-service`), lưu 10 tin nhắn hội thoại gần nhất & cache query embedding (`ai-service`) |
| `mego_mongodb` | `mongo:7.0` | `27017` | *Không publish* | CSDL NoSQL lưu sự kiện hành vi người dùng cho `tracking-service` |
| `mego_rabbitmq` | `rabbitmq:3.13-management-alpine` | `5672` | `15672:15672` | Message Broker (`mego.events.exchange` + Dead-Letter Queues) |
| `mego_mailpit` | `axllent/mailpit:latest` | `1025` | `8025:8025`, `1025:1025` | Mock SMTP Server để kiểm tra email OTP trong môi trường phát triển |

---

## 2. Khởi chạy Toàn bộ Hệ thống bằng 1 Lệnh

Từ thư mục gốc của dự án:

```bash
# (Tuỳ chọn) Tạo file .env từ mẫu .env.example nếu muốn tuỳ chỉnh GEMINI_API_KEY hoặc mật khẩu
cp .env.example .env
cp .env.example infrastructure/.env

# Khởi chạy toàn bộ hệ thống Microservices
docker compose -f infrastructure/docker-compose.yml up -d --build
```

---

## 3. Kiểm tra Trạng thái & Truy vết Log (`X-Request-Id`)

```bash
# Kiểm tra trạng thái healthcheck của toàn bộ container
docker compose -f infrastructure/docker-compose.yml ps

# Theo dõi log thời gian thực (có kèm [req:<X-Request-Id>])
docker compose -f infrastructure/docker-compose.yml logs -f api-gateway core-business-service ai-service tracking-service

# Dừng hệ thống
docker compose -f infrastructure/docker-compose.yml down
```
