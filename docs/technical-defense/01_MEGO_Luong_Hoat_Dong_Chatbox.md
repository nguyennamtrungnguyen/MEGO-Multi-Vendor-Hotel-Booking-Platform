# MEGO – VÒNG ĐỜI VÀ LUỒNG HOẠT ĐỘNG TOÀN DIỆN CỦA CHATBOX CONCIERGE
## (Deep Dive: Chatbox Request Lifecycle, Intent Handling, RAG & Booking Wizard)

---

## 1. Tổng quan Kiến trúc Chatbox

Hệ thống Chatbox của **MEGO** không phải là một chatbot hỏi đáp kiến thức chung (General QA Bot), mà được định vị là một **Trợ lý Tư vấn Lưu trú & Nghiệp vụ Khách sạn Cao cấp (Luxury Concierge)**.

Trợ lý này kết hợp:
1. **Tìm kiếm ngữ nghĩa (Semantic Search)** qua MariaDB Native Vector Database.
2. **Kiến trúc RAG (Retrieval-Augmented Generation)**: Chỉ truyền các thông tin xác thực đã lấy từ CSDL MariaDB vào ngữ cảnh prompt.
3. **Thẻ phòng tương tác (Interactive Room Cards)**: Trả về danh sách thẻ phòng có thể thao tác ngay bên dưới tin nhắn trả lời.
4. **Quy trình đặt phòng Wizard trực tiếp (Chat Booking Wizard)**: Cho phép khách hàng chọn ngày, số lượng phòng và hoàn tất đặt phòng ngay trong khung chat mà không cần rời trang.

---

## 2. Truy vết Chi tiết Luồng Thực thi (Step-by-Step Execution Trace)

```mermaid
sequenceDiagram
    autonumber
    actor User as Người dùng (Khách hàng)
    participant UI as React ChatWidget
    participant Service as chatService.ts
    participant Controller as ChatController
    participant ChatSvc as ChatService
    participant VectorSvc as HotelVectorSearchService
    participant MariaDB as MariaDB 11.7 (Vector & SQL)
    participant Gemini as Google Gemini 2.0 Flash

    User->>UI: Nhập tin nhắn (VD: "Khách sạn view biển Đà Nẵng có hồ bơi")
    UI->>Service: sendMessage(request, signal)
    Service->>Controller: POST /api/chat (JSON payload)
    Note over Controller: Xác thực JWT & phân quyền Role
    Controller->>ChatSvc: processChat(ChatRequestDto)
    
    rect rgb(240, 248, 255)
        Note over ChatSvc,VectorSvc: 1. RAG Vector Retrieval
        ChatSvc->>VectorSvc: findTopHotelIdsForQuery(userMessage, 8)
        VectorSvc->>MariaDB: VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(?))
        MariaDB-->>VectorSvc: Trả về danh sách top hotel_id phù hợp
        VectorSvc-->>ChatSvc: List<Long> matchedHotelIds
    end

    rect rgb(255, 250, 240)
        Note over ChatSvc,MariaDB: 2. Truy xuất Dữ liệu Xác thực Thời gian thực
        ChatSvc->>MariaDB: SELECT * FROM hotel_hotels WHERE id IN (matchedHotelIds)
        ChatSvc->>MariaDB: SELECT * FROM inventory_room_inventories WHERE date = CURDATE()
        MariaDB-->>ChatSvc: Danh sách khách sạn, chính sách, giá phòng & tồn kho hôm nay
    end

    rect rgb(245, 255, 250)
        Note over ChatSvc,Gemini: 3. Sinh phản hồi AI với Verified Context
        ChatSvc->>ChatSvc: buildDatabaseContextSnapshot()
        ChatSvc->>Gemini: POST generateContent (System Instruction + Verified Facts)
        Gemini-->>ChatSvc: Văn bản trả lời lịch thiệp (Concierge Style)
    end

    ChatSvc->>ChatSvc: Lọc interactive Room Cards (matchingCards)
    ChatSvc-->>Controller: ChatResponseDto (reply + cards + triggerBookingWizard)
    Controller-->>Service: HTTP 200 OK (JSON)
    Service-->>UI: Cập nhật Redux store / React state
    UI-->>User: Hiển thị câu trả lời & Card đặt phòng
```

---

## 3. Phân tích Từng Bước Thực thi trong Mã nguồn

### Bước 1: Tiếp nhận tại Frontend React
* **Tệp tin**: [`frontend/src/components/chat/ChatWidget.tsx`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/frontend/src/components/chat/ChatWidget.tsx) & [`frontend/src/services/chatService.ts`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/frontend/src/services/chatService.ts#L56-L73)
* **Phương thức**: `chatService.sendMessage(request, options)`
* **Cơ chế**:
  * Khi người dùng nhấn gửi, `useChat` hook thu thập tin nhắn hiện tại, vai trò của người dùng (`role`: `GUEST`, `CUSTOMER`, `PARTNER`, `ADMIN`), ngôn ngữ (`vi` hoặc `en`), và tối đa 6 lượt tin nhắn gần nhất từ lịch sử (`history`).
  * Sử dụng `AbortController` gắn với `signal` để có thể hủy request nếu người dùng đóng chatbox hoặc gửi tin nhắn mới liên tục.

### Bước 2: Điểm đón Controller tại Backend
* **Tệp tin**: [`com.mego.backend.chat.internal.controller.ChatController`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/controller/ChatController.java#L31-L35)
* **Endpoint**: `POST /api/chat`
* **Xác thực dữ liệu**: `@Valid @RequestBody ChatRequestDto request`
  * Ràng buộc tin nhắn không được để trống (`@NotBlank`).
  * Spring Security kiểm tra thông tin JWT Header nếu người dùng đã đăng nhập để trích xuất quyền hạn (Role).

### Bước 3: Tìm kiếm Ngữ nghĩa RAG bằng MariaDB Vector
* **Tệp tin**: [`com.mego.backend.chat.internal.service.ChatService`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L128-L133)
* **Đoạn mã cốt lõi**:
  ```java
  List<Long> matchedHotelIds = (vectorSearchApi != null)
          ? vectorSearchApi.findTopHotelIdsForQuery(userMessage, 8)
          : List.of();
  List<HotelRow> hotels = queryHotelsFromDb(matchedHotelIds);
  ```
* **Giải thích**:
  * Thay vì lấy toàn bộ 20 khách sạn cố định như các hệ thống thông thường, `ChatService` gọi qua `HotelVectorSearchApi` để chuyển đổi câu hỏi thành vector 768 chiều.
  * MariaDB tính toán khoảng cách cosine `VEC_DISTANCE_COSINE` trên các chunks dữ liệu và trả về Top khách sạn phù hợp nhất với nhu cầu cụ thể của khách.

### Bước 4: Nạp Dữ liệu Nghiệp vụ Xác thực (Authoritative Business Facts)
* **Tệp tin**: [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L487-L515)
* **Phương thức**: `queryRoomsByHotelFromDb()`
* **Truy vấn SQL thực tế**:
  ```sql
  SELECT rt.id, rt.hotel_id, rt.name, rt.description, rt.area_m2,
         rt.max_adults, rt.max_children, rt.bed_type,
         COALESCE(ri.price, rt.base_price) AS effective_price,
         rt.total_rooms,
         COALESCE(ri.available_rooms, rt.total_rooms) AS available_rooms,
         COALESCE(ri.held_rooms, 0) AS held_rooms
  FROM inventory_room_types rt
  LEFT JOIN inventory_room_inventories ri
         ON ri.room_type_id = rt.id AND ri.date = CURDATE()
  WHERE rt.active = true
  ORDER BY effective_price ASC
  ```
* **Ý nghĩa kiến trúc**:
  * Giá phòng (`effective_price`) và số phòng trống (`available_rooms`) **không bao giờ lấy từ phán đoán của AI hay siêu dữ liệu vector cũ**.
  * Chúng được đọc trực tiếp từ bảng quan hệ `inventory_room_inventories` của ngày hiện tại (`CURDATE()`).

### Bước 5: Đóng gói Database Context Snapshot
* **Tệp tin**: [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L588-L636)
* **Phương thức**: `buildDatabaseContextSnapshot(...)`
* **Dữ liệu được nạp vào**:
  * Thống kê tổng số khách sạn đã duyệt, số phòng còn trống hôm nay.
  * Danh sách chi tiết các khách sạn được lọc theo vector kèm giờ nhận/trả phòng, chính sách hủy phòng, chính sách trẻ em, chính sách thú cưng.
  * Danh mục hạng phòng, sức chứa, giá chính xác đến từng VNĐ.
  * Quyền lợi hội viên MeGo Club theo từng hạng thẻ.

### Bước 6: Gọi Google Gemini API với Strict System Instruction
* **Tệp tin**: [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L639-L695)
* **Endpoint Google**: `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=...`
* **Quy chuẩn System Prompt**:
  * Bắt buộc đóng vai: **Luxury Concierge 5 sao** của MEGO.
  * **Cấm tuyệt đối Markdown**: Không dùng `**`, `*`, `#`, hay backtick để tránh rối mắt người dùng trên giao diện mobile.
  * **Cấm tuyệt đối bịa đặt**: Chỉ được dùng các dữ kiện có trong Database Snapshot bên dưới.
  * Giữ câu trả lời súc tích (2 đến 4 câu) vì toàn bộ thẻ phòng và nút đặt đã được hiển thị trực quan ngay bên dưới tin nhắn.

### Bước 7: Trả về Frontend và Kích hoạt Interactive Cards
* Phản hồi trả về DTO `ChatResponseDto` chứa:
  1. `reply`: Câu trả lời lịch sự từ AI Concierge.
  2. `matchingCards`: Danh sách `ChatRoomCardDto` gồm hình ảnh phòng, giá thực tế, sức chứa và nút *"Đặt ngay"*.
  3. `triggerBookingWizard`: `true` nếu phát hiện người dùng có ý định muốn đặt phòng (Intent detection qua `isBookingIntent`).

---

## 4. Luồng Nghiệp vụ Đặt phòng Trực tiếp từ Khung Chat (Chat Booking Wizard)

Khi người dùng nhấn chọn đặt phòng ngay trên thẻ phòng ở Chatbox:
1. Giao diện mở popup mini **`ChatBookingWizard.tsx`**.
2. Người dùng nhập: `roomTypeId`, `hotelId`, `checkInDate`, `checkOutDate`, `guestName`, `guestEmail`, `guestPhone`, `numberOfRooms`.
3. Frontend gửi request tới: `POST /api/chat/book`.
4. Trong [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L217-L268):
   * Phương thức `createBookingFromChat(...)` kiểm tra số lượng phòng còn trống trong bảng `inventory_room_inventories`.
   * Nếu còn đủ phòng, thực hiện câu lệnh UPDATE giảm `available_rooms` an toàn trong MariaDB Transaction.
   * Sinh mã đặt phòng định dạng `MG-{TIMESTAMP}` và xác nhận thành công ngay lập tức cho người dùng.

---

## 5. Đánh giá Điểm mạnh & Điểm hạn chế trong Luồng Chatbox

| Tiêu chí | Đánh giá hiện trạng MEGO | Khuyến nghị nâng cấp tương lai |
| :--- | :--- | :--- |
| **Tốc độ phản hồi** | ~0.8s - 1.5s nhờ Gemini 2.0 Flash và MariaDB Native Vector Search. | Có thể áp dụng SSE (Server-Sent Events) để stream câu trả lời theo thời gian thực. |
| **Độ chính xác dữ liệu** | Rất cao: Giá phòng và số lượng phòng trống được tách riêng khỏi AI và truy vấn trực tiếp từ CSDL. | Bổ sung hàm Function Calling (Tool Calling) chính thức của Gemini SDK thay cho REST thuần. |
| **Xử lý hội thoại dài** | Cắt lấy 6 tin nhắn gần nhất (`Math.max(0, history.size() - 6)`) để tránh tràn token và tiết kiệm chi phí. | Lưu trữ ngữ cảnh hội thoại vào bảng `chat_sessions` thay vì phụ thuộc hoàn toàn vào state của Frontend. |

