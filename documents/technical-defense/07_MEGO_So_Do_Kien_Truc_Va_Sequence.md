# MEGO – TẬP HỢP 9 SƠ ĐỒ KIẾN TRÚC & TUẦN TỰ TOÀN HỆ THỐNG
## (Complete Mermaid Diagrams: AI Architecture, RAG, Vector Search & Data Lifecycle)

---

## SƠ ĐỒ 1: KIẾN TRÚC TỔNG THỂ HỆ THỐNG AI & DỮ LIỆU (OVERALL AI ARCHITECTURE)

```mermaid
graph TD
    subgraph Client_App ["Tầng Giao Diện Ứng Dụng (React 19 + TypeScript + Vite)"]
        UI_Guest["Khách du lịch (HotelsPage, SearchBar)"]
        UI_Chat["Khung Chat Concierge (ChatWidget, ChatWizard)"]
        UI_Partner["Quản trị Đối tác (Partner Dashboard)"]
        UI_Admin["Quản trị Hệ thống (Admin Portal)"]
    end

    subgraph API_Gateway ["Tầng Điều Hướng & Bảo Mật (Spring Security + JWT)"]
        GW["REST API Gateway (Port 8080)"]
        JWT["JwtTokenValidator & AppConfig"]
    end

    subgraph Business_Modules ["Tầng Nghiệp Vụ Ứng Dụng (Spring Modulith Modules)"]
        Mod_Hotel["Module Hotel (HotelService, GuestService)"]
        Mod_Inventory["Module Inventory (RoomType, Inventories)"]
        Mod_Booking["Module Booking (BookingService)"]
        Mod_Chat["Module Chat (ChatService, Concierge Engine)"]
    end

    subgraph AI_Vector_Engine ["Tầng Trí Tuệ Nhân Tạo & Vector Engine"]
        Emb_Svc["HotelEmbeddingService (Document Chunking)"]
        Gem_Embed["GeminiEmbeddingService (text-embedding-004)"]
        Vec_Search["HotelVectorSearchService (Cosine Matching)"]
        Vec_Dao["HotelEmbeddingDao (Native SQL Operations)"]
    end

    subgraph External_AI ["Dịch Vụ AI Đám Mây (Google Cloud Vertex / Gemini API)"]
        Gemini_Flash["Google Gemini 2.0 Flash (generateContent)"]
        Gemini_Embed_API["Google text-embedding-004 (embedContent)"]
    end

    subgraph Database_Storage ["Tầng Lưu Trữ Hợp Nhất (MariaDB 11.7+ LTS)"]
        DB_Relational[("Bảng Quan Hệ: hotel_hotels, inventory_*, booking_*")]
        DB_Vector[("Bảng hotel_embeddings: VECTOR(768) + VECTOR KEY")]
    end

    UI_Guest & UI_Chat & UI_Partner & UI_Admin --> GW
    GW --> JWT --> Business_Modules
    
    Mod_Hotel --> Emb_Svc
    Emb_Svc --> Gem_Embed --> Gemini_Embed_API
    Emb_Svc --> Vec_Dao --> DB_Vector
    
    Mod_Chat --> Vec_Search
    Vec_Search --> Gem_Embed
    Vec_Search --> Vec_Dao --> DB_Vector
    
    Mod_Chat --> DB_Relational
    Mod_Chat --> Gemini_Flash
```

---

## SƠ ĐỒ 2: QUY TRÌNH TẠO KHÁCH SẠN VÀ SINH VECTOR (HOTEL CREATION & EMBEDDING)

```mermaid
sequenceDiagram
    autonumber
    actor Partner as Đối tác
    participant Ctrl as PartnerHotelController
    participant Svc as PartnerHotelService
    participant Event as ApplicationEventPublisher
    participant EmbedSvc as HotelEmbeddingService
    participant Gemini as Google Embedding API
    participant DB as MariaDB 11.7

    Partner->>Ctrl: POST /api/partner/hotels (Tạo khách sạn mới)
    Ctrl->>Svc: createHotel(req)
    Svc->>DB: INSERT INTO hotel_hotels (Status: PENDING)
    DB-->>Svc: Hotel Entity (ID = 101)
    Svc->>Event: publishEvent(HotelChangedEvent[101, CREATED])
    Svc-->>Ctrl: HotelDto
    Ctrl-->>Partner: 201 Created

    Note over EmbedSvc: Lắng nghe sự kiện sau khi Commit giao dịch
    Event->>EmbedSvc: handleHotelChanged(event)
    Note over EmbedSvc: Khách sạn ở trạng thái PENDING -> Chưa mở bán công khai -> Không tạo vector tìm kiếm
```

---

## SƠ ĐỒ 3: QUY TRÌNH PHÊ DUYỆT VÀ ĐỒNG BỘ VECTOR CHUNKS (HOTEL APPROVAL & VECTOR SYNC)

```mermaid
sequenceDiagram
    autonumber
    actor Admin as Quản trị viên (Super Admin)
    participant Ctrl as AdminHotelController
    participant Svc as AdminHotelService
    participant Event as ApplicationEventPublisher
    participant EmbedSvc as HotelEmbeddingService
    participant GemEmbed as GeminiEmbeddingService
    participant Dao as HotelEmbeddingDao
    participant DB as MariaDB (hotel_embeddings)

    Admin->>Ctrl: PUT /api/admin/hotels/101/status (status: live)
    Ctrl->>Svc: updateStatus(101, live)
    Svc->>DB: UPDATE hotel_hotels SET approval_status='APPROVED', active=1
    Svc->>Event: publishEvent(HotelChangedEvent[101, STATUS_CHANGED])
    Svc-->>Admin: 200 OK

    Event->>EmbedSvc: handleHotelChanged(event)
    EmbedSvc->>EmbedSvc: Tách 4 Chunks: Profile, Policies, Amenities, Rooms
    
    rect rgb(240, 248, 255)
        loop Với từng Chunk
            EmbedSvc->>GemEmbed: embedText(chunkContent)
            GemEmbed-->>EmbedSvc: Vector 768 chiều
            EmbedSvc->>Dao: upsertEmbedding(101, docType, vector, hash)
            Dao->>DB: INSERT INTO hotel_embeddings VALUES (..., VEC_FromText(?), ...)
        end
    end
    Note over DB: Bảng hotel_embeddings đã sẵn sàng phục vụ tìm kiếm!
```

---

## SƠ ĐỒ 4: VÒNG ĐỜI YÊU CẦU CỦA CHATBOX (CHATBOX REQUEST LIFECYCLE)

```mermaid
sequenceDiagram
    autonumber
    actor User as Khách hàng
    participant UI as ChatWidget (React)
    participant Ctrl as ChatController
    participant Svc as ChatService
    participant VecApi as HotelVectorSearchApi
    participant DB as MariaDB 11.7
    participant Gemini as Gemini 2.0 Flash

    User->>UI: Nhập câu hỏi tư vấn phòng
    UI->>Ctrl: POST /api/chat (ChatRequestDto)
    Ctrl->>Svc: processChat(request)
    
    Svc->>VecApi: findTopHotelIdsForQuery(userMessage, 8)
    VecApi->>DB: Truy vấn tương đồng VEC_DISTANCE_COSINE
    DB-->>VecApi: Trả về Top 8 Hotel IDs
    VecApi-->>Svc: List<Long> matchedHotelIds
    
    Svc->>DB: SELECT * FROM hotel_hotels WHERE id IN (matchedHotelIds)
    Svc->>DB: SELECT * FROM inventory_room_inventories WHERE date = CURDATE()
    DB-->>Svc: Dữ liệu khách sạn, chính sách, tồn kho & giá phòng hôm nay
    
    Svc->>Svc: Đóng gói Database Context Snapshot
    Svc->>Gemini: POST generateContent (System Prompt + Snapshot + User Query)
    Gemini-->>Svc: Văn bản phản hồi lịch thiệp Concierge
    
    Svc->>Svc: Lọc danh sách matchingCards tương tác
    Svc-->>Ctrl: ChatResponseDto (reply + cards + triggerBookingWizard)
    Ctrl-->>UI: 200 OK
    UI-->>User: Hiển thị câu trả lời và thẻ phòng
```

---

## SƠ ĐỒ 5: SINH QUERY EMBEDDING VÀ TRUY VẤN VECTOR (QUERY EMBEDDING & RETRIEVAL)

```mermaid
flowchart TD
    Q["Câu truy vấn tự nhiên của người dùng"] --> E["GeminiEmbeddingService.embedText(Q)"]
    E -->|"REST API text-embedding-004"| V["Query Vector 768 chiều: [q1, q2, ..., q768]"]
    V --> S["Format chuỗi WKT: '[q1, q2, ...]'"]
    
    subgraph MariaDB_Execution ["Thực Thi Dưới Engine MariaDB 11.7"]
        S --> SQL["SELECT e.hotel_id, e.document_type,
                 (1.0 - VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(?))) AS similarity
                 FROM hotel_embeddings e
                 JOIN hotel_hotels h ON e.hotel_id = h.id
                 WHERE h.active = 1 AND h.approval_status = 'APPROVED'
                 HAVING similarity >= 0.05
                 ORDER BY similarity DESC
                 LIMIT 40;"]
        SQL --> IDX["Quét Chỉ Mục VECTOR KEY (HNSW Graph Scan)"]
        IDX --> ROWS["Danh sách Chunks thỏa mãn + Điểm Cosine"]
    end
    
    ROWS --> G["Gom nhóm theo hotel_id và lấy MAX(similarity)"]
    G --> RES["Top khách sạn phù hợp nhất"]
```

---

## SƠ ĐỒ 6: XÂY DỰNG NGỮ CẢNH XÁC THỰC VÀ SINH PHẢN HỒI (RAG CONTEXT & LLM GENERATION)

```mermaid
flowchart LR
    subgraph DB_Sources ["Dữ Liệu Thật Trong MariaDB"]
        H["hotel_hotels: Tên, Địa chỉ, Số sao, Mô tả"]
        P["hotel_policies: Giờ Check-in/out, Hủy phòng, Trẻ em, Thú cưng"]
        R["inventory_room_inventories: Giá hôm nay, Tồn kho thực tế"]
        T["promotion_member_tiers: Hạng thẻ hội viên MeGo Club"]
    end

    subgraph Context_Builder ["Bộ Đóng Gói Ngữ Cảnh (ChatService)"]
        H & P & R & T --> SNAP["buildDatabaseContextSnapshot()"]
        SNAP --> VERIFIED["VERIFIED CONTEXT (Ảnh chụp CSDL thực tế)"]
    end

    subgraph Prompt_Assembly ["Cấu Trúc Lệnh Gửi Gemini"]
        SYS["System Instruction:
        - Đóng vai Luxury Concierge 5 sao
        - Tuyệt đối cấm Markdown (*, #, `)
        - Chỉ dùng dữ kiện từ Verified Context
        - Không được tự tiện bịa giá hay tồn kho"]
        VERIFIED --> SYS
        USER["Tin nhắn người dùng (User Message)"]
        HIST["Lịch sử hội thoại 6 lượt gần nhất"]
    end

    subgraph LLM ["Mô Hình Ngôn Ngữ"]
        SYS & USER & HIST --> GEMINI["Google Gemini 2.0 Flash
        - temperature: 0.2
        - maxOutputTokens: 450"]
        GEMINI --> OUT["Câu trả lời sang trọng, chính xác 100%"]
    end
```

---

## SƠ ĐỒ 7: KIẾN TRÚC VERIFIED CONTEXT VÀ CHỐNG ẢO GIÁC (ANTI-HALLUCINATION PIPELINE)

```mermaid
flowchart TD
    UM["User Query"] --> D1{"Kiểm tra Intent"}
    
    D1 -->|"Cần tìm kiếm"| VEC["MariaDB Vector Search"]
    VEC --> H_ID["Danh sách Hotel IDs"]
    
    H_ID --> LIVE_SQL["Truy vấn CSDL Quan Hệ Thời Gian Thực"]
    LIVE_SQL --> REAL_DATA["Giá phòng thực & Phòng trống ngày hôm nay"]
    
    REAL_DATA --> VC["VERIFIED CONTEXT BLOCK"]
    
    subgraph Guardrails ["Hàng Rào Bảo Vệ An Toàn AI"]
        VC --> P1["Ràng buộc miền đóng (Closed Domain)"]
        P1 --> P2["Thiết lập nhiệt độ thấp: temperature = 0.2"]
        P2 --> P3["Tách biệt văn bản AI và Thẻ phòng tương tác"]
    end
    
    Guardrails --> GEMINI["Gemini Generation"]
    GEMINI --> TEXT_RESP["Văn bản trả lời tư vấn"]
    
    subgraph Backend_Enforcement ["Thực Thi Nghiệp Vụ Tại Backend"]
        TEXT_RESP -.-> NO_TRUST["KHÔNG TIN VÀO PHÁN ĐOÁN GIÁ CỦA AI"]
        CLICK["Khách nhấn nút Đặt phòng trên Thẻ phòng"] --> BE_VAL["Backend tự tính giá từ CSDL"]
        BE_VAL --> TX["MariaDB ACID Transaction Trừ Tồn Kho"]
    end
```

---

## SƠ ĐỒ 8: ĐỒNG BỘ DỮ LIỆU GIỮA MARIADB VÀ VECTOR STORAGE (DATA SYNCHRONIZATION)

```mermaid
flowchart TD
    subgraph Trigger_Events ["Các Hành Động Thay Đổi Dữ Liệu"]
        E1["Partner tạo / sửa khách sạn"]
        E2["Partner sửa chính sách / tiện nghi"]
        E3["Admin duyệt / khóa khách sạn"]
    end

    Trigger_Events --> TX["MariaDB Relational Transaction"]
    TX --> COMMIT{"Transaction Commit thành công?"}
    
    COMMIT -- "Rollback (Lỗi)" --> CANCEL["Hủy bỏ, không sinh vector"]
    COMMIT -- "Success" --> PUB["Phát sự kiện HotelChangedEvent (AFTER_COMMIT)"]
    
    PUB --> ASYNC["Luồng xử lý bất đồng bộ @Async"]
    ASYNC --> HASH_CHECK{"Kiểm tra Content Hash SHA-256"}
    
    HASH_CHECK -- "Hash Trùng" --> SKIP["Nội dung không đổi -> Bỏ qua API"]
    HASH_CHECK -- "Hash Khác" --> CALL_API["Gọi Gemini Embedding API"]
    
    CALL_API --> SAVE_VEC["MariaDB: INSERT ... ON DUPLICATE KEY UPDATE"]
    SAVE_VEC --> DONE["Vector Storage Đồng Bộ Hoàn Hảo!"]
```

---

## SƠ ĐỒ 9: XỬ LÝ SỰ CỐ VÀ CƠ CHẾ DỰ PHÒNG (FAILURE HANDLING & FALLBACK FLOW)

```mermaid
flowchart TD
    START["Người dùng gửi tin nhắn đến Chatbox"] --> TRY_VEC{"Gọi MariaDB Vector Search"}
    
    TRY_VEC -- "Thành công" --> VEC_OK["Lấy danh sách Top Hotel IDs theo vector"]
    TRY_VEC -- "Lỗi / Bảng rỗng" --> VEC_FAIL["Log cảnh báo & Tự động nạp Top 20 khách sạn 5 sao đánh giá cao"]
    
    VEC_OK & VEC_FAIL --> LOAD_DB["Nạp giá phòng & tồn kho thời gian thực từ MariaDB"]
    LOAD_DB --> TRY_GEMINI{"Gọi Google Gemini API"}
    
    TRY_GEMINI -- "Có Key & Mạng OK" --> GEM_OK["Gemini sinh câu trả lời Concierge cao cấp"]
    TRY_GEMINI -- "Mất mạng / Hết quota / Không có Key" --> GEM_FAIL["Kích hoạt Deterministic Concierge Template Fallback"]
    
    GEM_FAIL --> FALLBACK_TEXT["Sinh câu trả lời khuôn mẫu lịch thiệp ghép từ CSDL MariaDB"]
    
    GEM_OK & FALLBACK_TEXT --> CARDS["Đính kèm thẻ phòng matchingCards thực tế"]
    CARDS --> RESP["Trả về HTTP 200 OK cho Người dùng"]
    
    Note["Hệ thống KHÔNG BAO GIỜ bị văng màn hình trắng hay lỗi 500!"]
```

