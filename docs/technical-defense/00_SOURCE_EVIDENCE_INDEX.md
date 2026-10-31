# MEGO – MỤC LỤC CHỨNG CỨ MÃ NGUỒN THỰC TẾ
## (Source Code Evidence Index & Implementation Verification)

> **Tài liệu tham chiếu thẩm định kỹ thuật (Technical Defense Protocol)**  
> Toàn bộ các phát biểu trong tài liệu phản biện kỹ thuật của MEGO đều bắt buộc phải được dẫn xuất từ mã nguồn thực tế đang tồn tại trong repository.  
> Ngày thẩm định: 31/10/2026. Phiên bản hệ thống: Spring Boot 4.1.1, Java 21, MariaDB 11.7.2.

---

## 1. Bảng phân loại trạng thái tính năng (Feature Status Matrix)

| Trọng tâm kỹ thuật | Trạng thái thẩm định | Minh chứng mã nguồn (File, Class, Method) | Ghi chú kiến trúc |
| :--- | :--- | :--- | :--- |
| **Model Embedding** | `VERIFIED IMPLEMENTED` | [`GeminiEmbeddingService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/GeminiEmbeddingService.java#L31-L32) | Sử dụng `text-embedding-004`, 768 dimensions qua Gemini REST API. |
| **Kiểu lưu trữ Vector** | `VERIFIED IMPLEMENTED` | [`HotelEmbeddingDao.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/repository/HotelEmbeddingDao.java#L39-L56) | Kiểu dữ liệu bản địa Native `VECTOR(768)` trên MariaDB 11.7+, bảng `hotel_embeddings`. |
| **Chỉ mục Vector** | `VERIFIED IMPLEMENTED` | [`schema-mariadb-vector.sql`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/resources/schema-mariadb-vector.sql#L23) | `VECTOR KEY idx_hotel_embeddings_vector (embedding)` tối ưu tìm kiếm HNSW. |
| **Đo độ tương đồng** | `VERIFIED IMPLEMENTED` | [`HotelEmbeddingDao.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/repository/HotelEmbeddingDao.java#L125-L135) | Hàm SQL bản địa `(1.0 - VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(?)))`. |
| **Document Chunking** | `VERIFIED IMPLEMENTED` | [`HotelEmbeddingService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelEmbeddingService.java#L28-L32) | 4 loại Chunks: `HOTEL_PROFILE`, `HOTEL_POLICIES`, `HOTEL_AMENITIES`, `ROOM_CATALOG`. |
| **Tối ưu chi phí AI** | `VERIFIED IMPLEMENTED` | [`HotelEmbeddingService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelEmbeddingService.java#L162-L170) | Băm SHA-256 (`content_hash`), nếu nội dung không đổi thì bỏ qua gọi API Gemini. |
| **Đồng bộ sự kiện** | `VERIFIED IMPLEMENTED` | [`HotelChangedEvent.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/HotelChangedEvent.java#L8-L15) | Phát sự kiện `AFTER_COMMIT` khi Tạo/Sửa/Đổi trạng thái/Xóa khách sạn. |
| **RAG Chatbox** | `VERIFIED IMPLEMENTED` | [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L128-L133) | Vector Search truy xuất Top hotel IDs &rarr; Nạp dữ liệu xác thực &rarr; Prompt Gemini. |
| **Phân cách dữ liệu thực** | `VERIFIED IMPLEMENTED` | [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L450-L465) | Tồn kho và giá phòng lấy trực tiếp từ `inventory_room_inventories` ngày hôm nay. |
| **Ranh giới Spring Modulith**| `VERIFIED IMPLEMENTED` | [`HotelVectorSearchApi.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/HotelVectorSearchApi.java#L10-L19) | Giao diện công khai nằm tại root module `hotel`, không vi phạm package `internal`. |
| **Reranking nâng cao** | `PROPOSED IMPROVEMENT` | [`HotelVectorSearchService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelVectorSearchService.java#L70-L80) | Hiện đang rank thuần theo Cosine Similarity cao nhất trong các chunks. |
| **Transactional Outbox Table**| `PROPOSED IMPROVEMENT` | [`HotelEmbeddingService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelEmbeddingService.java#L64) | Hiện xử lý qua Event Listener bộ nhớ; cần bảng Outbox vật lý cho scale lớn. |

---

## 2. Chỉ mục chi tiết các tệp nguồn & Phương thức cốt lõi

### 2.1. Nhóm Trí tuệ Nhân tạo & Vector (AI & Vector Core)

1. **[`com.mego.backend.hotel.internal.service.GeminiEmbeddingService`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/GeminiEmbeddingService.java)**
   * `embedText(String text)` (Dòng 43-67): Nhận văn bản, cắt tối đa 2500 ký tự, gọi REST API Gemini hoặc fallback thuật toán deterministic 768 chiều.
   * `formatVectorForMariaDb(List<Double> vector)` (Dòng 52-62): Chuyển List số thực sang định dạng chuỗi `[0.123456, -0.654321, ...]`.
   * `computeSha256(String text)` (Dòng 67-80): Băm chuỗi UTF-8 sang Hex 64 ký tự để kiểm tra tính toàn vẹn.
   * `cosineSimilarity(List<Double> v1, List<Double> v2)` (Dòng 82-108): Hàm tính độ tương đồng Cosine trong Java.

2. **[`com.mego.backend.hotel.internal.repository.HotelEmbeddingDao`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/repository/HotelEmbeddingDao.java)**
   * `ensureTableExists()` (Dòng 30-58): Tự động tạo bảng `hotel_embeddings` với cột `VECTOR(768)` và `VECTOR KEY`.
   * `upsertEmbedding(...)` (Dòng 63-99): Thực thi `INSERT INTO hotel_embeddings ... ON DUPLICATE KEY UPDATE` với `VEC_FromText(?)`.
   * `searchSimilar(...)` (Dòng 118-148): Thực thi truy vấn `(1.0 - VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(?)))` kết hợp `JOIN hotel_hotels h` lọc khách sạn `active = 1 AND approval_status = 'APPROVED'`.

3. **[`com.mego.backend.hotel.internal.service.HotelEmbeddingService`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelEmbeddingService.java)**
   * `onStartup()` (Dòng 47-60): Kiểm tra số lượng vector lúc khởi động, tự động đồng bộ nếu CSDL trống.
   * `handleHotelChanged(HotelChangedEvent event)` (Dòng 65-80): Lắng nghe sự kiện bất đồng bộ `@TransactionalEventListener(phase = AFTER_COMMIT)`.
   * `indexAllHotels()` (Dòng 85-101): Duyệt qua danh sách khách sạn đã duyệt và đánh chỉ mục.
   * `indexSingleHotel(Long hotelId)` (Dòng 106-121): Truy xuất khách sạn bằng `findByIdWithDetails` và phân tách 4 Chunks.
   * `buildProfileChunk()`, `buildPoliciesChunk()`, `buildAmenitiesChunk()`, `buildRoomCatalogChunk()` (Dòng 168-278): Trích xuất văn bản có cấu trúc chuẩn ngữ nghĩa.

4. **[`com.mego.backend.hotel.internal.service.HotelVectorSearchService`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelVectorSearchService.java)**
   * `searchByVector(String query, int limit, Double minScore)` (Dòng 44-118): Vector hóa câu truy vấn, gọi MariaDB, gom nhóm chunks, tính điểm tương quan phần trăm (matchScore 70% - 99%) và lý do phù hợp (matchReason).
   * `findTopHotelIdsForQuery(String query, int limit)` (Dòng 123-138): Triển khai `HotelVectorSearchApi`, trích xuất danh sách ID khách sạn cho Chatbox.

---

### 2.2. Nhóm Tư vấn Chatbox & RAG Pipeline (Chat & Business Concierge)

1. **[`com.mego.backend.chat.internal.controller.ChatController`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/controller/ChatController.java)**
   * `POST /api/chat` (Dòng 31-35): Nhận tin nhắn chat, trả về văn bản trợ lý kèm mảng `matchingCards`.
   * `POST /api/chat/book` (Dòng 37-41): Đặt phòng tương tác từ khung chat, trừ trực tiếp tồn kho MariaDB.

2. **[`com.mego.backend.chat.internal.service.ChatService`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java)**
   * `processChat(ChatRequestDto request)` (Dòng 123-162): Điểm điều phối chính của RAG.
   * `queryHotelsFromDb(List<Long> matchedHotelIds)` (Dòng 413-485): Nạp thông tin khách sạn từ CSDL theo danh sách ID do Vector Search trả về.
   * `queryRoomsByHotelFromDb()` (Dòng 487-515): Truy vấn tồn kho `inventory_room_inventories` và giá phòng thực tế theo ngày `CURDATE()`.
   * `buildDatabaseContextSnapshot(...)` (Dòng 588-636): Đóng gói toàn bộ sự kiện CSDL thành khối văn bản có cấu trúc cung cấp cho Gemini.
   * `callGeminiWithDatabaseContext(...)` (Dòng 639-695): Xây dựng System Instruction Concierge 5 sao, cấm bịa đặt, gọi Gemini Flash qua HTTP.
   * `createBookingFromChat(ChatBookingRequestDto request)` (Dòng 217-268): Kiểm tra số phòng trống và thực hiện giữ phòng an toàn.

---

### 2.3. Nhóm Giao diện Người dùng (Frontend React Clients)

1. **[`frontend/src/services/chatService.ts`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/frontend/src/services/chatService.ts)**
   * `sendMessage(request, options)` (Dòng 57-73): Gửi HTTP `POST /api/chat` kèm `AbortSignal`.
   * `bookRoom(request)` (Dòng 75-88): Gửi HTTP `POST /api/chat/book`.

2. **[`frontend/src/services/hotels.service.ts`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/frontend/src/services/hotels.service.ts)**
   * `searchByVector(q, limit)` (Dòng 111-125): Gọi `GET /api/hotels/vector-search?q=...&limit=...`.

3. **[`frontend/src/components/chat/ChatWidget.tsx`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/frontend/src/components/chat/ChatWidget.tsx)**
   * Khung điều khiển Chatbox nổi (Floating Widget), duy trì lịch sử hội thoại cục bộ và mở thẻ phòng tương tác.

---

## 3. Bản đồ quan hệ CSDL MariaDB cho Vector & Nghiệp vụ

```mermaid
erDiagram
    hotel_hotels ||--o{ hotel_embeddings : "1 : N (Chunks)"
    hotel_hotels ||--o{ hotel_policies : "1 : 1"
    hotel_hotels ||--o{ inventory_room_types : "1 : N"
    inventory_room_types ||--o{ inventory_room_inventories : "1 : N (Theo ngày)"

    hotel_embeddings {
        bigint id PK
        bigint hotel_id FK
        varchar document_type
        longtext content
        vector embedding "VECTOR(768) Native"
        varchar content_hash "SHA-256"
        datetime created_at
        datetime updated_at
    }

    hotel_hotels {
        bigint id PK
        varchar name
        varchar address
        int star_rating
        boolean active
        varchar approval_status
    }

    inventory_room_inventories {
        bigint id PK
        bigint room_type_id FK
        date date
        int available_rooms "Tồn kho thực tế"
        decimal price "Giá phòng thời gian thực"
    }
```

