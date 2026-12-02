# MEGO – PHÂN TÍCH CHI TIẾT 3 LUỒNG DỮ LIỆU CỐT LÕI (DATA FLOWS)
## (Hotel Creation/Update, Chatbox Request Lifecycle & Natural-Language Vector Search)

---

## LUỒNG 1: TẠO/CẬP NHẬT KHÁCH SẠN VÀ ĐỒNG BỘ VECTOR EMBEDDINGS

### 1. Sơ đồ Tuần tự Chi tiết (Sequence Trace)

```mermaid
sequenceDiagram
    autonumber
    actor Partner as Đối tác Khách sạn (Partner)
    participant Ctrl as PartnerHotelController
    participant Svc as PartnerHotelService
    participant Repo as HotelRepository
    participant EventPub as ApplicationEventPublisher
    participant EmbedSvc as HotelEmbeddingService
    participant GemEmbed as GeminiEmbeddingService
    participant Dao as HotelEmbeddingDao
    participant MariaDB as MariaDB 11.7 (hotel_embeddings)

    Partner->>Ctrl: PUT /api/partner/hotels/{id} (HotelUpdateRequest)
    Ctrl->>Svc: updateHotel(hotelId, req)
    Svc->>Repo: findById(hotelId)
    Repo-->>Svc: Hotel Entity
    Svc->>Svc: Cập nhật các trường (name, address, description...)
    Svc->>Repo: save(Hotel)
    Repo-->>Svc: Saved Hotel Entity
    
    rect rgb(230, 245, 255)
        Note over Svc,EventPub: Kích hoạt sự kiện bất đồng bộ
        Svc->>EventPub: publishEvent(HotelChangedEvent[hotelId, UPDATED])
    end
    
    Svc-->>Ctrl: HotelDto
    Ctrl-->>Partner: HTTP 200 OK (HotelDto)

    rect rgb(255, 250, 240)
        Note over EmbedSvc,MariaDB: Xử lý sau khi Transaction Commit (AFTER_COMMIT)
        EventPub->>EmbedSvc: handleHotelChanged(HotelChangedEvent)
        EmbedSvc->>Repo: findByIdWithDetails(hotelId)
        Repo-->>EmbedSvc: Hotel (kèm Destination, Amenities, Policies, Rooms)
        
        loop Cho từng Chunk (PROFILE, POLICIES, AMENITIES, ROOMS)
            EmbedSvc->>Dao: findContentHash(hotelId, docType)
            Dao-->>EmbedSvc: existingHash (từ MariaDB)
            alt Hash không đổi
                EmbedSvc->>EmbedSvc: Bỏ qua (Skip Gemini API call)
            else Hash thay đổi hoặc Mới
                EmbedSvc->>GemEmbed: embedText(chunkContent)
                GemEmbed-->>EmbedSvc: List<Double> (768 chiều)
                EmbedSvc->>Dao: upsertEmbedding(hotelId, docType, vector, hash)
                Dao->>MariaDB: INSERT ... ON DUPLICATE KEY UPDATE
            end
        end
    end
```

### 2. Bảng Phân rã Kỹ thuật Luồng 1

| Bước | Thành phần gửi | Thành phần nhận | Phương thức & Tham số | Kiểu trả về |
| :--- | :--- | :--- | :--- | :--- |
| **1**| Partner UI | `PartnerHotelController` | `PUT /api/partner/hotels/{id}` (`@RequestBody HotelUpdateRequest`) | `ResponseEntity<HotelDto>` |
| **2**| Controller | `PartnerHotelService` | `updateHotel(Long hotelId, HotelUpdateRequest req)` | `HotelDto` |
| **3**| Service | `HotelRepository` | `hotelRepository.save(h)` | `Hotel` |
| **4**| Service | `ApplicationEventPublisher`| `publishEvent(new HotelChangedEvent(id, ChangeType.UPDATED))` | `void` |
| **5**| Spring Core | `HotelEmbeddingService` | `@Async @TransactionalEventListener handleHotelChanged(event)` | `void` |
| **6**| Service | `GeminiEmbeddingService` | `embedText(String content)` | `List<Double>` (768 chiều) |
| **7**| Service | `HotelEmbeddingDao` | `upsertEmbedding(id, type, text, vector, model, 768, hash)` | `void` |
| **8**| DAO | MariaDB 11.7 Engine | `VEC_FromText(?)` vào cột `VECTOR(768)` | Số hàng ảnh hưởng (`int`) |

---

## LUỒNG 2: VÒNG ĐỜI TRUY VẤN CỦA CHATBOX CONCIERGE

### 1. Sơ đồ Tuần tự Chi tiết (Sequence Trace)

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Khách hàng (User)
    participant UI as ChatWidget (React)
    participant Ctrl as ChatController
    participant ChatSvc as ChatService
    participant VecApi as HotelVectorSearchApi
    participant VecDao as HotelEmbeddingDao
    participant MariaDB as MariaDB 11.7
    participant Gemini as Gemini 2.0 Flash REST API

    Customer->>UI: Gửi câu hỏi: "Resort nào có hồ bơi và bãi biển riêng ở Phú Quốc?"
    UI->>Ctrl: POST /api/chat (ChatRequestDto)
    Ctrl->>ChatSvc: processChat(request)
    
    rect rgb(240, 248, 255)
        Note over ChatSvc,VecDao: 1. Semantic Vector Retrieval
        ChatSvc->>VecApi: findTopHotelIdsForQuery(userMessage, 8)
        VecApi->>VecDao: searchSimilar(queryVector, 24, 0.05)
        VecDao->>MariaDB: SELECT hotel_id ... 1.0 - VEC_DISTANCE_COSINE(...)
        MariaDB-->>VecDao: Top matching chunks
        VecDao-->>VecApi: List<VectorSearchResult>
        VecApi-->>ChatSvc: List<Long> matchedHotelIds
    end

    rect rgb(255, 250, 240)
        Note over ChatSvc,MariaDB: 2. Authoritative Database Grounding
        ChatSvc->>MariaDB: SELECT * FROM hotel_hotels WHERE id IN (matchedIds)
        ChatSvc->>MariaDB: SELECT * FROM inventory_room_inventories WHERE date = CURDATE()
        MariaDB-->>ChatSvc: Danh sách khách sạn & Tồn kho/Giá phòng thực tế hôm nay
    end

    rect rgb(245, 255, 250)
        Note over ChatSvc,Gemini: 3. Sinh phản hồi với Verified Context
        ChatSvc->>ChatSvc: buildDatabaseContextSnapshot(...)
        ChatSvc->>Gemini: POST generateContent (System Instruction + Snapshot)
        Gemini-->>ChatSvc: Câu trả lời Concierge thuần túy (không Markdown)
    end

    ChatSvc->>ChatSvc: Lọc thẻ phòng matchingCards
    ChatSvc-->>Ctrl: ChatResponseDto (reply, matchingCards, triggerBookingWizard)
    Ctrl-->>UI: HTTP 200 OK
    UI-->>Customer: Hiển thị lời tư vấn và danh sách thẻ phòng
```

### 2. Bảng Phân rã Kỹ thuật Luồng 2

| Bước | Thành phần gửi | Thành phần nhận | Phương thức & Tham số | Kiểu trả về |
| :--- | :--- | :--- | :--- | :--- |
| **1**| Frontend `chatService.ts`| `ChatController` | `POST /api/chat` (`@RequestBody ChatRequestDto`) | `ResponseEntity<ChatResponseDto>` |
| **2**| Controller | `ChatService` | `processChat(ChatRequestDto request)` | `ChatResponseDto` |
| **3**| Service | `HotelVectorSearchApi` | `findTopHotelIdsForQuery(String query, int limit=8)` | `List<Long>` (IDs phù hợp) |
| **4**| Service | `JdbcTemplate` (MariaDB) | `SELECT ... FROM inventory_room_inventories WHERE date=CURDATE()` | `Map<Long, List<RoomRow>>` |
| **5**| Service | Nội bộ `ChatService` | `buildDatabaseContextSnapshot(hotels, rooms, tiers, stats)` | `String` (Database Context) |
| **6**| Service | Google Gemini API | `POST /v1beta/models/gemini-2.0-flash:generateContent` | `String` (Văn bản câu trả lời) |
| **7**| Service | Controller | Đóng gói DTO | `ChatResponseDto` |

---

## LUỒNG 3: TÌM KIẾM KHÁCH SẠN BẰNG NGÔN NGỮ TỰ NHIÊN (VECTOR SEARCH PAGE)

### 1. Kịch bản Người dùng Thực tế:
Người dùng nhập vào ô tìm kiếm:
> *"Tìm cho tôi khách sạn ở Đà Lạt có hồ bơi, view đẹp và không gian yên tĩnh."*

### 2. Sơ đồ Tuần tự Chi tiết (Sequence Trace)

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Khách du lịch
    participant Page as HotelsPage (React)
    participant ApiSvc as hotels.service.ts
    participant Ctrl as HotelVectorSearchController
    participant SearchSvc as HotelVectorSearchService
    participant EmbedSvc as GeminiEmbeddingService
    participant Dao as HotelEmbeddingDao
    participant MariaDB as MariaDB 11.7
    participant HotelRepo as HotelRepository
    participant GuestSvc as HotelGuestService

    Guest->>Page: Nhập câu truy vấn ngữ nghĩa
    Page->>ApiSvc: searchByVector(query, limit=10)
    ApiSvc->>Ctrl: GET /api/hotels/vector-search?q=...&limit=10
    Ctrl->>SearchSvc: searchByVector(q, 10, minScore=0.05)
    
    SearchSvc->>EmbedSvc: embedText(query)
    EmbedSvc-->>SearchSvc: List<Double> queryVector (768 dims)
    
    SearchSvc->>Dao: searchSimilar(queryVector, limit=40, threshold=0.05)
    Dao->>MariaDB: SELECT e.hotel_id, (1.0 - VEC_DISTANCE_COSINE(...)) AS similarity
    MariaDB-->>Dao: Danh sách các Chunks thỏa mãn và điểm tương đồng
    Dao-->>SearchSvc: List<VectorSearchResult>
    
    SearchSvc->>SearchSvc: Gom nhóm chunks theo hotel_id, lấy max(similarity)
    SearchSvc->>HotelRepo: findAllByIdWithDetails(topHotelIds)
    HotelRepo-->>SearchSvc: List<Hotel> (kèm Destination, Amenities, Policies)
    
    loop Cho từng Khách sạn lọt vào Top
        SearchSvc->>GuestSvc: mapToSummaryDto(hotel)
        GuestSvc-->>SearchSvc: HotelSummaryDto
        SearchSvc->>SearchSvc: Tính matchScore (%) và buildMatchReason()
    end
    
    SearchSvc-->>Ctrl: List<HotelSummaryDto>
    Ctrl-->>ApiSvc: HTTP 200 OK (JSON)
    ApiSvc-->>Page: Danh sách khách sạn sắp xếp theo điểm phù hợp
    Page-->>Guest: Hiển thị thẻ khách sạn kèm badge điểm % phù hợp
```

### 3. Phân biệt Rạch ròi giữa 4 Khâu trong Luồng Tìm kiếm

1. **Semantic Retrieval (Truy xuất Ngữ nghĩa)**:
   * Chuyển đổi câu hỏi thành vector 768 chiều.
   * MariaDB quét chỉ mục `VECTOR KEY` để tìm các đoạn tài liệu có hướng vector gần nhất bằng hàm `VEC_DISTANCE_COSINE`.
2. **Structured SQL Filtering (Lọc CSDL có cấu trúc)**:
   * Câu lệnh SQL lập tức áp dụng điều kiện quan hệ: `h.active = 1 AND h.approval_status = 'APPROVED'`.
   * Khách sạn bị tạm dừng (`SUSPENDED`) hoặc đang chờ duyệt (`PENDING`) bị loại bỏ ngay tại tầng CSDL.
3. **Business Validation (Xác thực Nghiệp vụ Quan hệ)**:
   * Sau khi có Top IDs, hệ thống dùng JPA nạp lại thực thể quan hệ `Hotel` để kiểm tra các thông tin cập nhật mới nhất.
4. **Scoring & Highlighting (Chấm điểm & Trích xuất Lý do)**:
   * Điểm tương đồng được quy đổi sang thang % trực quan (`matchScore` từ 70.0% đến 99.0%).
   * Phân tích nội dung chunk khớp ngữ nghĩa để sinh ra `matchReason` (VD: *"View biển & gần bãi biển • Không gian lãng mạn cho cặp đôi"*).

