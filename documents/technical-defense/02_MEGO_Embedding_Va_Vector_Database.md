# MEGO – PHÂN TÍCH CHUYÊN SÂU EMBEDDING & MARIADB VECTOR DATABASE
## (Vector Embedding Lifecycle, Document Chunking, Storage & Similarity Search Engine)

---

## 1. Giới thiệu Kiến trúc Vector Database trên MariaDB

Trong các hệ thống RAG truyền thống, các kỹ sư thường phải bổ sung thêm một dịch vụ Vector Database bên ngoài (như Pinecone, Qdrant, Milvus hoặc pgvector trên PostgreSQL). Điều này dẫn đến sự phân mảnh dữ liệu, gia tăng chi phí vận hành hạ tầng và phát sinh rủi ro bất đồng bộ giữa CSDL chính và Vector DB.

**MEGO giải quyết triệt để vấn đề này** bằng cách khai thác tính năng **Native Vector Storage của MariaDB 11.7+**:
* Lưu trữ vector trực tiếp cùng cơ sở dữ liệu quan hệ MariaDB trong bảng `hotel_embeddings`.
* Sử dụng kiểu dữ liệu bản địa **`VECTOR(768)`**.
* Đánh chỉ mục tốc độ cao bằng **`VECTOR KEY`**.
* Thực thi đo độ tương đồng trực tiếp bằng hàm SQL bản địa **`VEC_DISTANCE_COSINE`**.

---

## 2. Toàn bộ Vòng đời của Vector Embedding (Embedding Lifecycle)

```mermaid
flowchart TD
    A["Dữ liệu Khách sạn (hotel_hotels, policies, rooms, amenities)"] --> B["Document Chunking (Phân đoạn tài liệu)"]
    
    B --> C1["Chunk 1: HOTEL_PROFILE"]
    B --> C2["Chunk 2: HOTEL_POLICIES"]
    B --> C3["Chunk 3: HOTEL_AMENITIES"]
    B --> C4["Chunk 4: ROOM_CATALOG"]
    
    subgraph Cost_Optimization ["Cơ chế Tối ưu Chi phí AI & Cache"]
        C1 & C2 & C3 & C4 --> D["Tính Content Hash SHA-256"]
        D --> E{"Hash có khớp với DB không?"}
        E -- "Khớp (Không đổi)" --> F["Bỏ qua (Tiết kiệm gọi API)"]
        E -- "Khác hoặc Chưa có" --> G["Gọi Gemini Embedding API"]
    end
    
    G --> H["Google text-embedding-004 (768 chiều)"]
    H --> I["Xác thực kích thước vector (768)"]
    I --> J["Format chuỗi '[v1, v2, ...]'"]
    
    subgraph MariaDB_Native_Storage ["MariaDB 11.7+ Native Storage"]
        J --> K["INSERT ... ON DUPLICATE KEY UPDATE"]
        K --> L[("Bảng hotel_embeddings")]
        L --> M["VECTOR KEY idx_hotel_embeddings_vector"]
    end
    
    subgraph Query_Search ["Truy vấn Tương đồng Ngữ nghĩa"]
        N["Câu hỏi người dùng (Search Query)"] --> O["Sinh Query Vector (768 chiều)"]
        O --> P["SQL: 1.0 - VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(?))"]
        L -.-> P
        P --> Q["Top Chunks có điểm tương đồng cao nhất"]
        Q --> R["Gom nhóm theo hotel_id & Nạp thực thể JPA"]
    end
```

---

## 3. Chiến lược Phân đoạn Tài liệu (Document Chunking Strategy)

Một sai lầm phổ biến khi nhúng dữ liệu khách sạn là gộp toàn bộ thông tin (tên, mô tả, chính sách, hàng chục loại phòng) vào một chuỗi văn bản duy nhất. Điều này dẫn đến hiện tượng **"pha loãng ngữ nghĩa" (Semantic Dilution)**: câu hỏi về thú cưng có thể bị chìm lấp giữa hàng nghìn từ mô tả tiện nghi và phòng ốc.

Trong [`HotelEmbeddingService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelEmbeddingService.java#L28-L32), MEGO áp dụng kiến trúc **Phân đoạn Chuyên biệt (Domain-Specific Chunking)**:

### Chunk 1: `HOTEL_PROFILE` (Hồ sơ tổng quan)
* **Thành phần**: Tên khách sạn, số sao, điểm đến, tỉnh/thành, địa chỉ cụ thể, khoảng cách tới trung tâm, bài viết giới thiệu.
* **Mục đích**: Phục vụ các câu hỏi tìm kiếm địa lý, tiêu chuẩn sao và loại hình nghỉ dưỡng.
* **Trích xuất mã nguồn**:
  ```java
  private String buildProfileChunk(Hotel hotel) {
      StringBuilder sb = new StringBuilder();
      sb.append("Khách sạn: ").append(hotel.getName()).append(". ");
      sb.append("Tiêu chuẩn: ").append(hotel.getStarRating()).append(" sao. ");
      if (hotel.getDestination() != null) {
          sb.append("Điểm đến: ").append(hotel.getDestination().getName());
          if (hotel.getDestination().getProvince() != null) {
              sb.append(", tỉnh/thành ").append(hotel.getDestination().getProvince());
          }
          sb.append(". ");
      }
      if (hotel.getAddress() != null) sb.append("Địa chỉ: ").append(hotel.getAddress()).append(". ");
      if (hotel.getDescription() != null) sb.append("Giới thiệu: ").append(hotel.getDescription());
      return sb.toString().trim();
  }
  ```

### Chunk 2: `HOTEL_POLICIES` (Chính sách & Quy định)
* **Thành phần**: Giờ nhận phòng, giờ trả phòng, số giờ hủy miễn phí, chính sách trẻ em, chính sách thú cưng, các quy định khác.
* **Mục đích**: Phục vụ các truy vấn chuyên sâu về điều kiện lưu trú (VD: *"khách sạn cho mang chó mèo"*, *"chính sách trẻ em dưới 6 tuổi"*).

### Chunk 3: `HOTEL_AMENITIES` (Tiện nghi & Dịch vụ)
* **Thành phần**: Tổng hợp toàn bộ các tiện ích từ bảng quan hệ `hotel_catalog_amenities` (hồ bơi, bãi biển riêng, buffet sáng, phòng gym, spa...).
* **Mục đích**: Đáp ứng chính xác các yêu cầu về cơ sở vật chất.

### Chunk 4: `ROOM_CATALOG` (Danh mục Hạng phòng)
* **Thành phần**: Tên các loại phòng, loại giường, diện tích m², sức chứa tối đa người lớn và trẻ em.
* **Nguyên tắc an toàn (Security & Anti-Hallucination Rule)**:
  * **Tuyệt đối không nhúng giá tiền phòng hay số lượng phòng trống vào vector**.
  * Giá phòng và tồn kho là dữ liệu biến động liên tục theo ngày; nhúng vào vector sẽ gây lỗi thời (Stale Data) và khiến AI bị ảo giác về giá cũ. Giá và tồn kho luôn được truy vấn thời gian thực từ CSDL MariaDB.

---

## 4. Tối ưu Chi phí AI bằng Content Hash SHA-256 (AI Cost Optimization)

Mỗi lần gọi API tạo embedding đều tốn chi phí và tiêu tốn hạn ngạch (Rate Limit). Nếu hệ thống đồng bộ lại toàn bộ dữ liệu hoặc khách sạn chỉ sửa số điện thoại nhưng lại đi sinh lại toàn bộ vector thì rất lãng phí.

MEGO áp dụng thuật toán kiểm tra mã băm SHA-256 trước khi gọi API trong [`HotelEmbeddingService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/HotelEmbeddingService.java#L162-L170):

```java
String contentHash = GeminiEmbeddingService.computeSha256(content);
Optional<String> existingHash = hotelEmbeddingDao.findContentHash(hotelId, docType);

if (existingHash.isPresent() && existingHash.get().equals(contentHash)) {
    log.debug("[HotelEmbeddingService] Chunk {} của hotel {} không thay đổi, bỏ qua sinh vector.", docType, hotelId);
    return; // BỎ QUA HOÀN TOÀN, KHÔNG GỌI GEMINI API
}
```

* **Kết quả**: Khi đối tác chỉ cập nhật giá hoặc những trường không liên quan đến ngữ nghĩa văn bản của chunk, số lượt gọi Gemini API là **0**.

---

## 5. Cấu trúc Bảng MariaDB `hotel_embeddings` và Chỉ mục Vector

Tệp kịch bản DDL chuẩn: [`backend/src/main/resources/schema-mariadb-vector.sql`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/resources/schema-mariadb-vector.sql):

```sql
CREATE TABLE IF NOT EXISTS hotel_embeddings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    hotel_id BIGINT NOT NULL,
    content LONGTEXT NOT NULL,
    embedding VECTOR(768) NOT NULL,
    embedding_model VARCHAR(100) NOT NULL DEFAULT 'text-embedding-004',
    embedding_dimension INT NOT NULL DEFAULT 768,
    document_type VARCHAR(50) NOT NULL DEFAULT 'HOTEL_PROFILE',
    content_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX idx_hotel_embeddings_hotel_id (hotel_id),
    INDEX idx_hotel_embeddings_doc_type (document_type),
    INDEX idx_hotel_embeddings_content_hash (content_hash),
    UNIQUE KEY uk_hotel_doc_type (hotel_id, document_type),
    VECTOR KEY idx_hotel_embeddings_vector (embedding)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

### Các đặc điểm kỹ thuật nổi bật:
1. **`embedding VECTOR(768) NOT NULL`**: Sử dụng kiểu dữ liệu bản địa Native Vector của MariaDB thay vì lưu chuỗi JSON hay nhị phân mờ mịt.
2. **`VECTOR KEY idx_hotel_embeddings_vector (embedding)`**: Khởi tạo chỉ mục tìm kiếm vector láng giềng gần nhất (HNSW - Hierarchical Navigable Small World), cho phép tìm kiếm trong không gian 768 chiều với độ phức tạp $O(\log N)$ thay vì quét toàn bộ bảng $O(N)$.
3. **`UNIQUE KEY uk_hotel_doc_type (hotel_id, document_type)`**: Đảm bảo mỗi khách sạn chỉ có duy nhất 1 bản ghi cho mỗi loại chunk, cho phép sử dụng cú pháp `INSERT ... ON DUPLICATE KEY UPDATE` khi có thay đổi.

---

## 6. Truy vấn Độ tương đồng Ngữ nghĩa Native SQL (Vector Similarity Query)

Trong [`HotelEmbeddingDao.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/repository/HotelEmbeddingDao.java#L125-L135), câu lệnh tìm kiếm tương đồng được viết bằng Native SQL:

```sql
SELECT e.hotel_id, e.document_type, e.content,
       (1.0 - VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(?))) AS similarity
FROM hotel_embeddings e
JOIN hotel_hotels h ON e.hotel_id = h.id
WHERE h.active = 1 AND h.approval_status = 'APPROVED'
HAVING similarity >= ?
ORDER BY similarity DESC
LIMIT ?
```

### Công thức Toán học:
* Hàm `VEC_DISTANCE_COSINE(A, B)` của MariaDB trả về khoảng cách Cosine:
  $$\text{Cosine Distance} = 1 - \frac{A \cdot B}{\|A\| \|B\|}$$
* Khi hai vector giống hệt nhau (trùng phương), khoảng cách bằng `0.0`. Khi hai vector vuông góc (không liên quan), khoảng cách bằng `1.0`.
* Do đó, độ tương đồng Cosine (Cosine Similarity) được tính chuẩn xác bằng:
  $$\text{Cosine Similarity} = 1.0 - \text{VEC\_DISTANCE\_COSINE}(A, B)$$
* Điểm số nằm trong đoạn $[0.0, 1.0]$: càng gần $1.0$ nghĩa là mức độ liên quan ngữ nghĩa càng cao.

---

## 7. Cơ chế Dự phòng Cục bộ (Local Semantic Fallback)

Nếu môi trường phát triển chưa có API Key của Google Gemini hoặc khi mất kết nối mạng quốc tế:
* Trong [`GeminiEmbeddingService.java`](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/backend/src/main/java/com/mego/backend/hotel/internal/service/GeminiEmbeddingService.java#L134-L198), hệ thống tự động kích hoạt thuật toán **Deterministic Semantic Pseudo-Vector**:
  * Tách từ khóa tiếng Việt (loại bỏ dấu và chuẩn hóa).
  * Chiếu các đặc trưng ngữ nghĩa (biển, hồ bơi, trăng mật, thú cưng, trung tâm...) vào các vị trí cố định trong không gian 768 chiều.
  * Chuẩn hóa vector độ dài đơn vị L2-Norm ($\|V\| = 1$).
* **Lợi ích**: Giúp toàn bộ quy trình kiểm thử tự động, build CI/CD và môi trường dev local luôn chạy trơn tru mà không bị phụ thuộc cứng vào mạng Internet hay quota của Google API.

