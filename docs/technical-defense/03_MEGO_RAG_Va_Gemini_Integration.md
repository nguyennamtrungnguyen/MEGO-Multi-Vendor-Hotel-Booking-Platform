# MEGO – PHÂN TÍCH RAG PIPELINE & TÍCH HỢP GOOGLE GEMINI API
## (RAG Architecture, System Prompt Engineering, Context Grounding & LLM Integration)

---

## 1. Bản chất Kiến trúc RAG trong MEGO

Kiến trúc **RAG (Retrieval-Augmented Generation)** của MEGO được thiết kế nhằm giải quyết bài toán lớn nhất của các mô hình ngôn ngữ lớn (LLM): **Hiện tượng ảo giác (AI Hallucination)** và **dữ liệu bị lỗi thời (Stale Data)**.

Mô hình LLM (như Gemini hay GPT) hoàn toàn không biết:
* Khách sạn *"Grand Sunrise Boutique Hotel"* hôm nay còn trống bao nhiêu phòng?
* Phòng Deluxe đêm nay giá chính xác là bao nhiêu VNĐ?
* Khách sạn đó có đang bị Admin tạm dừng kinh doanh hay không?

Nếu để LLM tự trả lời, mô hình sẽ tự động bịa ra số phòng, bịa ra giá tiền và bịa ra chính sách.

**Giải pháp RAG của MEGO**:
1. **Retrieval (Truy xuất)**: Dùng MariaDB Vector Search trích xuất đúng các khách sạn khớp với nhu cầu của người dùng, sau đó đọc dữ liệu thực tế (tồn kho hôm nay, giá phòng thực) từ CSDL MariaDB.
2. **Augmentation (Bổ sung ngữ cảnh)**: Đóng gói dữ liệu thực tế này thành một bản ảnh chụp **"Database Context Snapshot"** và gắn vào làm căn cứ tối cao cho System Prompt.
3. **Generation (Sinh phản hồi)**: Yêu cầu Gemini đóng vai Concierge 5 sao, chỉ được diễn đạt dựa trên dữ liệu đã được xác thực (Verified Context) mà backend gửi sang.

---

## 2. Toàn cảnh RAG Pipeline & Tích hợp Gemini

```mermaid
flowchart LR
    subgraph Client_Layer ["Tầng Giao diện"]
        U["Người dùng"] -->|"Gửi câu hỏi"| CW["React ChatWidget"]
    end

    subgraph RAG_Retrieval_Layer ["Tầng Truy xuất Ngữ nghĩa & CSDL"]
        CW -->|"POST /api/chat"| CS["ChatService"]
        CS -->|"1. embedText(query)"| ES["GeminiEmbeddingService"]
        ES -->|"Vector 768 chiều"| VDB[("MariaDB 11.7 hotel_embeddings")]
        VDB -->|"2. Top hotel IDs"| CS
        CS -->|"3. SELECT * FROM MariaDB"| DB[("MariaDB Authoritative Data")]
        DB -->|"Khách sạn, chính sách, tồn kho, giá hôm nay"| CS
    end

    subgraph RAG_Augmentation_Layer ["Tầng Đóng gói Ngữ cảnh (Verified Context)"]
        CS -->|"buildDatabaseContextSnapshot()"| CTX["Khối Ngữ cảnh Dữ liệu Thực tế"]
        CTX -->|"Gắn vào System Instruction"| PROMPT["Gemini Prompt Payload"]
    end

    subgraph LLM_Generation_Layer ["Tầng Sinh Phản hồi AI"]
        PROMPT -->|"POST generateContent"| GEMINI["Google Gemini 2.0 Flash"]
        GEMINI -->|"Văn bản phản hồi Concierge"| CS
        CS -->|"Kèm interactive Room Cards"| CW
    end
```

---

## 3. Cấu hình & Tích hợp Google Gemini REST API

Thay vì sử dụng các thư viện SDK cồng kềnh dễ xung đột phiên bản, MEGO kết nối trực tiếp với **Google Gemini REST API** thông qua `RestTemplate` trong [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L639-L695):

### 3.1. Thông số Kỹ thuật (Technical Parameters)
* **Model**: **`gemini-2.0-flash`** (mô hình tối ưu hóa cho tốc độ phản hồi cực nhanh dưới 1 giây và chi phí token thấp).
* **Endpoint**:
  ```text
  POST https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key={GEMINI_API_KEY}
  ```
* **Temperature**: **`0.2`** (nhiệt độ thấp, ép mô hình trả lời chính xác, bám sát sự thật, loại bỏ tính ngẫu nhiên hay sáng tạo phóng đại).
* **Max Output Tokens**: **`450`** (giới hạn độ dài từ 2 đến 4 câu súc tích, tránh lan man, tiết kiệm token).

### 3.2. Cấu trúc Payload JSON gửi sang Gemini

```json
{
  "system_instruction": {
    "parts": [
      {
        "text": "Bạn là Chuyên viên Tư vấn Lưu trú Cao cấp (Luxury Concierge) của nền tảng đặt phòng khách sạn MEGO. QUY TẮC BẮT BUỘC: 1. Tuyệt đối KHÔNG dùng các ký tự đánh dấu Markdown như dấu sao (** hoặc *), dấu thăng (#), dấu backtick (`) hay các ký tự lạ. 2. KHÔNG lạm dụng icon/emoji lòe loẹt. Viết bằng văn bản thuần túy, lịch thiệp, sang trọng, súc tích (khoảng 2 đến 4 câu ngắn gọn). 3. Chỉ sử dụng số liệu thực tế từ CSDL bên dưới...\n\nDỮ LIỆU THỰC TẾ TRONG HỆ THỐNG MEGO:\n- Grand Sunrise Boutique Hotel Da Nang (5 sao) tại 28 Võ Nguyên Giáp. Nhận phòng 14:00, trả phòng 12:00. Hủy miễn phí trước 24 giờ.\n  + Hạng phòng Deluxe Ocean: 35m², King Bed, giá 1.450.000 VNĐ/đêm, còn trống 5 phòng."
      }
    ]
  },
  "contents": [
    {
      "role": "user",
      "parts": [{ "text": "Có khách sạn nào view biển ở Đà Nẵng giá dưới 2 triệu không?" }]
    }
  ],
  "generationConfig": {
    "temperature": 0.2,
    "maxOutputTokens": 450
  }
}
```

---

## 4. Xây dựng Database Context Snapshot (Context Construction)

Trong [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L588-L636), phương thức `buildDatabaseContextSnapshot(...)` chuyển đổi các thực thể quan hệ từ MariaDB thành văn bản định dạng chuẩn cho AI:

```java
private String buildDatabaseContextSnapshot(
        List<HotelRow> hotels,
        Map<Long, List<RoomRow>> roomsByHotel,
        List<MemberTierRow> tiers,
        List<String> amenities,
        SystemStats stats,
        String role
) {
    StringBuilder sb = new StringBuilder();
    sb.append("DỮ LIỆU THỰC TẾ TRONG HỆ THỐNG MEGO:\n");
    sb.append(String.format(
            "Thống kê: %d khách sạn (%d đang hoạt động), %d hạng phòng, hôm nay còn trống %d phòng.\n\n",
            stats.totalHotels(), stats.approvedHotels(), stats.totalRoomTypes(), stats.totalAvailableToday()
    ));

    for (HotelRow h : hotels) {
        sb.append(String.format(
                "- %s (%d sao, %s) tại %s. Nhận phòng %s, trả phòng %s. Hủy miễn phí trước %d giờ.\n",
                h.name(), h.starRating(), h.destinationName(), h.address(),
                h.checkInTime(), h.checkOutTime(),
                h.freeCancelHours() != null ? h.freeCancelHours() : 24
        ));
        if (h.childPolicy() != null) sb.append("  Chính sách trẻ em: ").append(h.childPolicy()).append("\n");
        if (h.petPolicy() != null) sb.append("  Chính sách thú cưng: ").append(h.petPolicy()).append("\n");

        List<RoomRow> rooms = roomsByHotel.getOrDefault(h.id(), List.of());
        for (RoomRow r : rooms) {
            sb.append(String.format(
                    "  + Hạng phòng %s: %sm², %s, tối đa %d người lớn, giá %s VNĐ/đêm, còn trống %d phòng.\n",
                    r.name(), r.areaM2(), r.bedType(), r.maxAdults(),
                    formatVnd(r.basePrice()), r.availableRooms()
            ));
        }
        sb.append("\n");
    }
    return sb.toString();
}
```

---

## 5. Ràng buộc Prompt Ngăn chặn Ảo giác (Anti-Hallucination Prompt Constraints)

Một lời nhắc thông thường (như *"Hãy trả lời câu hỏi của khách hàng"*) chắc chắn sẽ khiến LLM tự bịa ra thông tin.

Trong MEGO, System Instruction thiết lập **3 quy tắc thép**:
1. **Ràng buộc phạm vi tri thức (Closed Domain Rule)**:
   * *"Rely strictly on the database facts below"*.
   * *"Chỉ sử dụng số liệu thực tế từ CSDL bên dưới. Nếu thông tin không có trong CSDL, hãy thông báo lịch sự rằng hiện chưa thể xác nhận hoặc chưa có dữ liệu."*
2. **Loại bỏ Markdown gây nhiễu (Clean Plain Text Rule)**:
   * *"STRICT RULE: Do NOT use Markdown symbols like \*\*, \*, #, \`, or excessive emojis. Use clean plain text only."*
   * Lý do kỹ thuật: Giao diện chatbox của MEGO hiển thị trên cả điện thoại di động và desktop; các ký tự markdown như `**` hay `#` khi render trên bong bóng chat nhỏ trông rất lộn xộn và thiếu tính sang trọng của một lễ tân khách sạn 5 sao.
3. **Phân nhiệm giữa Văn bản AI và Thẻ phòng Tương tác**:
   * AI không cần liệt kê toàn bộ danh sách phòng trong bài viết dài dòng, vì backend đã lọc và gửi kèm mảng `matchingCards` hiển thị ngay bên dưới tin nhắn.
   * AI chỉ đóng vai trò hướng dẫn khách hàng: *"Kính mời quý khách tham khảo các thẻ phòng chi tiết bên dưới để chọn phòng phù hợp nhất."*

---

## 6. Cơ chế Tự động Dự phòng khi Mất API Key hoặc Lỗi Mạng (Graceful Degradation)

Điều gì xảy ra nếu Google Gemini API bị nghẽn mạng, hết hạn ngạch hoặc hệ thống chưa cấu hình `GEMINI_API_KEY` trong file `.env`?

* Trong [`ChatService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/chat/internal/service/ChatService.java#L156-L161), nếu gọi Gemini thất bại hoặc không có key, hệ thống **không báo lỗi 500** mà tự động chuyển sang chế độ **Template-based Concierge Fallback**:
  * Phương thức `buildDeterministicFallbackReply(...)` phân tích từ khóa người dùng (chính sách, giá cả, tiện nghi) và trả về câu trả lời chuẩn xác ghép từ dữ liệu MariaDB.
  * Mảng `matchingCards` chứa thẻ phòng thực tế vẫn được gửi về bình thường.
  * Người dùng vẫn có thể xem phòng, kiểm tra giá và đặt phòng mà không hề nhận ra hệ thống bên dưới đang gặp sự cố với nhà cung cấp AI.

