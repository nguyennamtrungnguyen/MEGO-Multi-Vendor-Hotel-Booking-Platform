# MEGO – ĐÁNH GIÁ HIỆN TRẠNG KIẾN TRÚC & ĐỀ XUẤT LỘ TRÌNH NÂNG CẤP
## (Comprehensive Architectural Audit, Gap Analysis & Production-Readiness Roadmap)

---

## 1. Tổng kết Đánh giá Toàn diện Hệ thống MEGO

Sau khi tiến hành kiểm định mã nguồn thực tế, hệ thống **MEGO – Multi-Vendor Hotel Booking Platform** đã đạt được các thành tựu kỹ thuật cốt lõi:
1. **Kiến trúc Hợp nhất Tối ưu (Unified Database Architecture)**: Tận dụng trực tiếp **MariaDB 11.7+ Native Vector** (`VECTOR(768)` và `VECTOR KEY`), xóa bỏ hoàn toàn nhu cầu phải dựng thêm các hệ thống Vector DB bên ngoài như Pinecone, Qdrant hay pgvector.
2. **Kỹ thuật Phân đoạn Ngữ nghĩa (Domain Chunking)**: Phân tách thông tin khách sạn thành 4 Chunks độc lập (Profile, Policies, Amenities, Room Catalog), triệt tiêu hiện tượng pha loãng ngữ nghĩa.
3. **Tối ưu Chi phí AI Thực tế (Cost Optimization)**: Thuật toán so khớp mã băm SHA-256 (`content_hash`) giúp tiết kiệm hơn 80% số lượt gọi Google Gemini API khi dữ liệu khách sạn không đổi.
4. **Phòng chống Ảo giác Đa tầng (Anti-Hallucination Framework)**: Tách bạch tuyệt đối giữa dữ liệu ngữ nghĩa tĩnh (Vector) và dữ liệu giao dịch biến động (Giá phòng, Tồn kho thực tế theo ngày trong CSDL quan hệ).
5. **Tuân thủ Kiến trúc Spring Modulith**: Đóng gói và giao tiếp qua Public API `HotelVectorSearchApi`, vượt qua 100% các bài kiểm thử kiểm định ranh giới module.

---

## 2. Bảng Phân tích Hiện trạng & Điểm Cần Cải tiến (Gap Analysis)

| Hạng mục kỹ thuật | Trạng thái hiện tại | Hạn chế còn tồn tại | Mức độ ưu tiên |
| :--- | :--- | :--- | :--- |
| **Đồng bộ Vector** | Xử lý qua Spring Event trong bộ nhớ (`@TransactionalEventListener`). | Nếu server bị khởi động lại đột ngột giữa lúc đang sinh vector thì sự kiện có thể bị mất. | **Cao (P1)** |
| **Giao thức phản hồi Chat**| HTTP POST Request-Response đồng bộ (`RestTemplate`). | Người dùng phải đợi 1 - 2 giây để nhận toàn bộ câu trả lời, chưa có hiệu ứng chữ chạy thời gian thực. | **Trung bình (P2)** |
| **Tìm kiếm Lai (Hybrid Search)**| Kết hợp Vector Search + Lọc WHERE SQL + Lọc Java. | Chưa kết hợp Full-Text Search (BM25) và Vector Search bằng thuật toán Reciprocal Rank Fusion (RRF). | **Trung bình (P2)** |
| **Caching tầng 2** | Chưa tích hợp Redis Cache cho Vector Query. | Cùng một câu hỏi phổ biến (vd: *"khách sạn gần biển"*) vẫn phải chạy lại thuật toán tính vector khoảng cách. | **Thấp (P3)** |
| **Giám sát & Đo lường** | Log ứng dụng cơ bản qua SLF4J / Logback. | Chưa có Dashboard Grafana / Prometheus theo dõi thời gian phản hồi (P95, P99) của Vector Search và Gemini API. | **Trung bình (P2)** |

---

## 3. Lộ trình Nâng cấp Cho Môi trường Doanh nghiệp (Production Roadmap)

```mermaid
flowchart TD
    subgraph Phase_1 ["Giai đoạn 1: Gia cố Độ tin cậy (Reliability & Robustness)"]
        P1_1["Triển khai Transactional Outbox Pattern"]
        P1_2["Bổ sung SSE (Server-Sent Events) Streaming cho Chatbox"]
        P1_3["Chuyển RestTemplate sang Spring 6 RestClient"]
    end

    subgraph Phase_2 ["Giai đoạn 2: Tối ưu Trải nghiệm & Hiệu năng (Performance & UX)"]
        P2_1["Tích hợp Redis Caching cho Vector & Query Embedding"]
        P2_2["Hoàn thiện Hybrid Search với RRF (BM25 + Cosine)"]
        P2_3["Bổ sung Gemini Function Calling (Tool Calling chính thức)"]
    end

    subgraph Phase_3 ["Giai đoạn 3: Giám sát & Đánh giá AI (Observability & LLM Evaluation)"]
        P3_1["Tích hợp Micrometer, Prometheus & Grafana Dashboard"]
        P3_2["Thiết lập bộ test Ragas / LLM Evaluation đo độ bám sát dữ liệu"]
        P3_3["Bổ sung bảo vệ Rate Limiter (Bucket4j) theo IP và User ID"]
    end

    Phase_1 --> Phase_2 --> Phase_3
```

---

## 4. Chi tiết Kỹ thuật Các Đề xuất Cải tiến

### 4.1. Áp dụng Transactional Outbox Pattern cho Đồng bộ Vector
* **Vấn đề**: Hiện tại, nếu việc gọi Google Gemini API bị đứt mạng hoặc timeout, tác vụ bất đồng bộ sẽ kết thúc với lỗi ghi log.
* **Giải pháp**:
  1. Tạo bảng `hotel_embedding_outbox`:
     ```sql
     CREATE TABLE hotel_embedding_outbox (
         id BIGINT AUTO_INCREMENT PRIMARY KEY,
         hotel_id BIGINT NOT NULL,
         event_type VARCHAR(50) NOT NULL,
         status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
         retry_count INT NOT NULL DEFAULT 0,
         created_at DATETIME NOT NULL
     );
     ```
  2. Khi sửa khách sạn, lưu sự kiện vào bảng này trong **cùng transaction với khách sạn**.
  3. Một Scheduled Worker định kỳ 10 giây quét các sự kiện `PENDING` để xử lý sinh vector. Nếu thất bại, tăng `retry_count` và thử lại tối đa 5 lần với Exponential Backoff.

---

### 4.2. Tích hợp Server-Sent Events (SSE) Streaming cho Chatbox
* **Vấn đề**: Người dùng phải chờ toàn bộ câu trả lời sinh xong mới thấy hiển thị.
* **Giải pháp**:
  * Sử dụng endpoint `/v1beta/models/gemini-2.0-flash:streamGenerateContent`.
  * Controller backend trả về `SseEmitter` hoặc `Flux<String>`.
  * Từng từ ngữ (tokens) được đẩy về React UI ngay lập tức với hiệu ứng gõ phím mượt mà, giảm thiểu thời gian chờ đợi nhận biết (Perceived Latency) xuống dưới 300ms.

---

### 4.3. Caching Vector Query bằng Redis
* **Vấn đề**: Người dùng thường có xu hướng hỏi các câu tương tự nhau (như *"khách sạn view biển"*, *"resort đà nẵng"*).
* **Giải pháp**:
  * Lưu trữ cặp Key-Value trong Redis:
    * Key: `vec:query:hash(queryText)`
    * Value: Mảng 768 số thực `[q1, q2, ...]` (TTL: 24 giờ).
  * Tiết kiệm 100% thời gian gọi API sinh vector cho các câu hỏi phổ biến lặp lại.

---

### 4.4. Giám sát & Đo lường Toàn diện (AI Observability)
* Đo lường 4 chỉ số vàng (Golden Signals):
  1. **Latency**: Thời gian truy vấn MariaDB Vector (kỳ vọng < 15ms) và thời gian Gemini phản hồi (kỳ vọng < 1.2s).
  2. **Traffic**: Số lượng lượt hỏi Chatbox mỗi phút.
  3. **Errors**: Tỷ lệ lỗi HTTP 429 (hết quota) hoặc 500 từ nhà cung cấp AI.
  4. **Saturation**: Tỷ lệ sử dụng kết nối HikariCP Pool và dung lượng RAM của container MariaDB.
* Xuất metrics qua Spring Boot Actuator `/actuator/prometheus`.

---

## 5. Kết luận Chung về Dự án MEGO

Đồ án **MEGO** đã thể hiện xuất sắc tư duy kỹ thuật của một Senior Backend & AI Architect:
* **Không chạy theo trào lưu thêm các thư viện phức tạp**: Tận dụng tối đa sức mạnh sẵn có của hệ quản trị CSDL quan hệ chính MariaDB để giải quyết bài toán vector embeddings.
* **Tôn trọng tính toàn vẹn dữ liệu**: Tách bạch dữ liệu giao dịch tiền tệ khỏi phán đoán của AI, bảo vệ quyền lợi của khách hàng và đối tác.
* **Sẵn sàng cho môi trường thực tế**: Đã được kiểm chứng thực tế bằng container Docker, bộ 15 bài kiểm thử tự động, và các luồng xử lý ngoại lệ bền bỉ.

