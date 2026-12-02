# MEGO – ĐÁNH GIÁ HIỆN TRẠNG KIẾN TRÚC & LỘ TRÌNH MỞ RỘNG PRODUCTION
## (Comprehensive Architectural Audit, Implemented Milestones & Future Roadmap)

---

## 1. Tổng kết Các Hạng mục Kỹ thuật Đã Hoàn thiện (Microservices v2.0)

Qua quá trình tiến hóa từ **Layered Monolith → Spring Modulith → Microservices**, nền tảng **MEGO – Multi-Vendor Hotel Booking Platform** đã hoàn thiện các trụ cột kỹ thuật sau:
1. **Kiến trúc Đa cơ sở dữ liệu chuyên biệt (Polyglot Persistence / Database-per-Service):** Tách bạch **MariaDB 11.7** (giao dịch ACID), **PostgreSQL 16 + `pgvector`** (Vector `768` chiều + chỉ mục HNSW Cosine `<=>`), **MongoDB 7.0** (Clickstream chịu tải ghi cao + TTL 90 ngày) và **Redis 7** (In-Memory `< 1ms`).
2. **Đồng bộ Bất đồng bộ Tin cậy (Transactional Outbox + RabbitMQ):** Loại bỏ hoàn toàn bài toán *Dual-Write* nhờ bảng `outbox_events` ghi chung transaction MariaDB, kết hợp Retry Exponential Backoff, Dead-Letter Queue (`DLQ`) và kiểm tra Idempotency (`processed_events`).
3. **Kỹ thuật Phân đoạn Ngữ nghĩa & Batch Embedding:** Chia mỗi khách sạn thành 4 Chunks (`HOTEL_PROFILE`, `AMENITIES_AND_SERVICES`, `ROOM_CATALOG`, `HOTEL_POLICIES`), băm **SHA-256 (`content_hash`)** chống gọi thừa API và đồng bộ lô qua `:batchEmbedContents`.
4. **Phòng chống Ảo giác Đa tầng (Anti-Hallucination RAG) theo 3 Vai trò:** Kết hợp Vector Search trên `pgvector` với dữ liệu giá & tồn kho thực tế từ Core (`/internal/api/**` được bảo vệ bởi **Resilience4j `CircuitBreaker`, `Retry`, `TimeLimiter`**), tách ngữ cảnh độc lập cho `Customer`, `Partner` và `Admin`.
5. **Khai thác Redis 7 toàn diện ở 3 tầng:** Giữ chỗ phòng tạm thời 10 phút chống Overbooking (`hold:room:*`), bộ nhớ ngắn hạn 10 câu chat gần nhất tách theo Role (`chat:{role}:*`), và cache Vector câu truy vấn (`ai:embed:query:{sha256}`).

---

## 2. Bảng Phân tích Điểm Cần Mở rộng Khi Lên Quy mô Lớn (Future Gap Analysis)

| Hạng mục kỹ thuật | Trạng thái hiện tại trong mã nguồn | Hướng nâng cấp khi mở rộng quy mô lớn | Mức độ ưu tiên |
| :--- | :--- | :--- | :--- |
| **Lưu trữ File Upload** | Lưu cục bộ tại volume `/app/uploads` của `core-business-service` và proxy qua Gateway. | Chuyển sang Object Storage phân tán (**AWS S3 / MinIO / Cloudinary**) để chạy nhiều replica cho Core. | **Cao (P1)** |
| **Giao thức phản hồi Chat**| HTTP POST Request-Response đồng bộ (~1.3s với `gemini-flash-lite-latest`). | Bổ sung **SSE (Server-Sent Events)** streaming token thời gian thực để giảm độ trễ cảm nhận xuống `< 300ms`. | **Trung bình (P2)** |
| **Tìm kiếm Lai nâng cao** | Kết hợp lọc địa danh tiếng Việt + Cosine Similarity trên `pgvector`. | Kết hợp Full-Text Search (`tsvector` BM25) và Vector Search bằng thuật toán **Reciprocal Rank Fusion (RRF)**. | **Trung bình (P2)** |
| **Giám sát tập trung** | Truy vết phân tán qua `X-Request-Id` trên SLF4J MDC & Spring Actuator Healthcheck. | Bổ sung **Micrometer + Prometheus + Grafana** và OpenTelemetry Tracing trực quan. | **Trung bình (P2)** |

---

## 3. Sơ đồ Lộ trình Mở rộng Tiếp theo (Next-Step Production Roadmap)

```mermaid
flowchart LR
    subgraph Current ["Đã Hoàn Thành (v2.0)"]
        C1["Spring Cloud Gateway + RBAC"]
        C2["Spring Modulith Core + Outbox RabbitMQ"]
        C3["pgvector HNSW + Redis 3 Tầng + Resilience4j"]
    end

    subgraph NextPhase ["Lộ Trình Mở Rộng Tiếp Theo (v3.0)"]
        N1["Object Storage S3 / MinIO cho Multi-Replica"]
        N2["SSE Streaming Chat + Hybrid RRF Search"]
        N3["Prometheus + Grafana + Bucket4j Rate Limiting"]
    end

    Current --> NextPhase
```
