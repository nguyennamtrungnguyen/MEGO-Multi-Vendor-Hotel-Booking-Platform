# AI SERVICE: TRỢ LÝ ẢO, TÌM KIẾM VECTOR & POSTGRESQL PGVECTOR

> **Tài liệu thuộc:** Thư mục `docs/02-services-and-database`  
> **Source code:** `ai-service/`  
> **Kiến trúc:** Layered Architecture (Kiến trúc phân tầng)  
> **Cơ sở dữ liệu:** PostgreSQL 16 (`pgvector`) & Redis 7

---

## 1. Vai trò của `ai-service` trong Nền tảng MEGO

`ai-service` chịu trách nhiệm cung cấp 2 tính năng thông minh vượt trội:
1. **Tìm kiếm ngữ nghĩa (Semantic Vector Search):** Khách hàng có thể tìm kiếm bằng ngôn ngữ tự nhiên (ví dụ: *"khu nghỉ dưỡng yên tĩnh có hồ bơi riêng gần biển cho gia đình có trẻ nhỏ"*), hệ thống sẽ tính toán độ tương đồng và gợi ý đúng khách sạn phù hợp nhất dù tên khách sạn không chứa từ khóa tìm kiếm.
2. **Trợ lý ảo AI & RAG (Retrieval-Augmented Generation):** Chatbot tương tác tự nhiên với người dùng bằng Google Gemini, trả lời chính xác thông tin phòng, giá và tồn kho thực tế, hỗ trợ gợi ý tạo đơn đặt phòng trực tiếp trong khung chat.

---

## 2. Kiến trúc Phân tầng (Layered Architecture)

Dự án được tổ chức theo chuẩn kiến trúc phân tầng:

```text
com.mego.ai/
├── controller/          # Tầng Presentation: ChatController, HotelVectorSearchController, AiRecommendationController
├── context/             # Tầng Strategy theo Role: CustomerChatContextProvider, PartnerChatContextProvider, AdminChatContextProvider
├── service/             # Tầng Business Logic: AiChatService, HotelVectorSearchService, RagContextService, RedisConversationMemoryService...
├── repository/          # Tầng Data Access: PgHotelVectorDao, ConversationRepository, ChatMessageRepository, ProcessedEventRepository
├── entity/              # Tầng Domain Entity: ConversationEntity, ChatMessageEntity, ProcessedEventEntity
├── dto/                 # Tầng Data Transfer Objects: ChatRequestDto, ChatResponseDto, CoreRealtimeContextResponse...
├── client/              # Tầng Client: CoreBusinessClient (Resilience4j gọi Core), GeminiEmbeddingClient (batchEmbedContents gọi Gemini)
├── consumer/            # Tầng Message Consumer: HotelChangedEventConsumer (nhận HOTEL_CHANGED từ RabbitMQ)
└── config/              # Tầng Cấu hình: AiRabbitMqConfig, RequestCorrelationFilter
```

---

## 3. Cơ chế Tìm kiếm Ngữ nghĩa với `pgvector`

```mermaid
flowchart TD
    subgraph DataSync["1. Luồng Đồng bộ Khách sạn vào Vector DB"]
        CoreAPI["Core Business Service<br/>GET /internal/api/hotels"]
        ChunkBuilder["HotelChunkBuilder<br/>Tạo 4 chunk + SHA-256 hash/khách sạn"]
        GeminiEmbed["Gemini Embedding Model<br/>(gemini-embedding-001 / 768 dims / batchEmbedContents)"]
        PgVectorTable[("Bảng hotel_vector_chunks<br/>(PostgreSQL + HNSW Index)")]

        CoreAPI --> ChunkBuilder --> GeminiEmbed --> PgVectorTable
    end

    subgraph QueryFlow["2. Luồng Người dùng Tìm kiếm"]
        UserQuery["Khách hàng gõ: 'tìm phòng ở Đà Lạt'"]
        RedisQueryCache{"Redis Cache<br/>ai:embed:query:{sha256}?"}
        EmbedUser["Gemini Embedding Client<br/>Tạo vector truy vấn 768 chiều"]
        CosineSearch["PgHotelVectorDao<br/>Lọc địa danh (nếu có) + Cosine: 1 - (embedding <=> ?::vector)"]
        Result["Top Khách sạn Phù hợp Nhất"]

        UserQuery --> RedisQueryCache
        RedisQueryCache -- "Chưa có" --> EmbedUser --> CosineSearch
        RedisQueryCache -- "Đã có" --> CosineSearch
        PgVectorTable -. "Duyệt Cosine Distance" .-> CosineSearch --> Result
    end
```

### Chiến lược 4 Chunks cho mỗi khách sạn:
Để đảm bảo tìm kiếm chính xác theo nhiều góc độ ngữ nghĩa khác nhau của người dùng, mỗi khách sạn được `HotelChunkBuilder` chia làm 4 bản ghi vector độc lập kèm mã băm **SHA-256 (`content_hash`)**:
1. **`HOTEL_PROFILE` (Tổng quan):** Tên khách sạn, điểm đến/thành phố, hạng sao, mô tả chung, bối cảnh không gian.
2. **`AMENITIES_AND_SERVICES` (Tiện ích):** Hồ bơi vô cực, bãi biển, ăn sáng buffet, spa, phòng gym, xe đưa đón.
3. **`ROOM_CATALOG` (Hạng phòng):** Tên các loại phòng, diện tích, sức chứa, loại giường, mức giá tham khảo.
4. **`HOTEL_POLICIES` (Chính sách):** Giờ check-in/check-out, quy định hoàn hủy miễn phí, quy định trẻ em và thú cưng.

---

## 4. Kiến trúc RAG (Retrieval-Augmented Generation) & Anti-Hallucination

Khi khách hàng hỏi Chatbot: *"Furama Resort giá bao nhiêu 1 đêm, còn phòng ngày mai không?"*, hệ thống kích hoạt chu trình RAG bảo đảm **không bịa đặt thông tin (Anti-Hallucination)**:

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Khách hàng
    participant ChatCtrl as ChatController
    participant ChatSvc as AiChatService
    participant RagSvc as RagContextService
    participant CoreClient as CoreBusinessClient
    participant Core as core-business-service
    participant Gemini as Google Gemini AI API

    Customer->>ChatCtrl: "Khách sạn X có phòng Deluxe cho 2 người đêm mai không?"
    ChatCtrl->>ChatSvc: Xử lý tin nhắn
    ChatSvc->>RagSvc: Thu thập ngữ cảnh thời gian thực (Realtime Context)
    
    activate RagSvc
    RagSvc->>CoreClient: fetchRealtimeContext(hotelId, checkIn, checkOut)
    CoreClient->>Core: POST /internal/api/hotels/realtime-context (kèm X-Internal-Token)
    Core-->>CoreClient: Dữ liệu thật từ MariaDB (Giá niêm yết, số phòng trống thực tế)
    CoreClient-->>RagSvc: Trả về Realtime Context
    deactivate RagSvc

    ChatSvc->>ChatSvc: Lắp ghép System Prompt chứa Context thật vừa lấy
    ChatSvc->>Gemini: Gửi Prompt + Context thực tế + Lịch sử trò chuyện
    Gemini-->>ChatSvc: Câu trả lời chính xác, kèm gợi ý bấm đặt phòng
    ChatSvc-->>Customer: Trả về câu trả lời & Card đặt phòng trực tiếp
```

---

## 5. Resilience & Fault Tolerance (Resilience4j)

Trong `CoreBusinessClient.java`, mọi lời gọi REST sang Core đều được bọc bởi **Resilience4j**:
* **CircuitBreaker:** Nếu Core quá tải hoặc sập (tỷ lệ lỗi > 50%), Circuit Breaker tự động bật trạng thái `OPEN` trong 15 giây để ngăn chặn tắc nghẽn tài nguyên (Cascading Failure).
* **TimeLimiter:** Giới hạn thời gian chờ phản hồi tối đa là 4.5 giây (chạy trên Java 21 Virtual Threads).
* **Safe Fallback:** Nếu Core không phản hồi kịp, hệ thống tự động rơi về fallback đọc dữ liệu mô tả cơ bản từ pgvector để trả lời khách hàng thay vì báo lỗi 500.

