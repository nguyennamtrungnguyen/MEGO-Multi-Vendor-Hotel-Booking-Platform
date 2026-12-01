# BẢO MẬT HỆ THỐNG: STATELESS JWT & SPRING CLOUD API GATEWAY

> **Tài liệu thuộc:** Thư mục `docs/01-system-architecture`  
> **Áp dụng tại:** `api-gateway`, `core-business-service`, `frontend`

---

## 1. Kiến trúc Bảo mật Tổng thể

Hệ thống áp dụng mô hình bảo mật **Stateless Token-based Authentication** kết hợp với **API Gateway Filter**:

```mermaid
sequenceDiagram
    autonumber
    actor Client as Trình duyệt (React 19)
    participant Gateway as API Gateway (Port 8080)
    participant Core as core-business-service (Port 8081)
    participant MariaDB as MariaDB

    Note over Client,Gateway: 1. Đăng nhập hệ thống
    Client->>Gateway: POST /api/auth/login { email, password }
    Gateway->>Core: Chuyển tiếp request đăng nhập
    Core->>MariaDB: Kiểm tra tài khoản & mật khẩu (BCrypt)
    Core-->>Gateway: Trả về Access Token (JWT ký bằng HMAC-SHA256)
    Gateway-->>Client: Trả về JWT Token

    Note over Client,Gateway: 2. Gọi API yêu cầu xác thực (VD: Đặt phòng)
    Client->>Gateway: POST /api/bookings (Header: Authorization: Bearer <JWT>)
    Gateway->>Gateway: JwtAuthenticationGlobalFilter xác thực chữ ký JWT
    Gateway->>Gateway: Trích xuất claims: userId, role, email
    Gateway->>Core: POST /api/bookings<br/>+ Header: X-User-Id: 42<br/>+ Header: X-User-Role: CUSTOMER<br/>+ Header: X-Request-Id: abc-123
    Core->>Core: SecurityContext đọc từ header nội bộ (Không cần query lại DB để check JWT)
    Core-->>Gateway: 200 OK (Kết quả)
    Gateway-->>Client: 200 OK
```

---

## 2. API Gateway Routing Rules (`GatewayRoutesConfig.java`)

API Gateway là lớp khiên chắn duy nhất đứng trước hệ thống. Các quy tắc định tuyến được khai báo như sau:

| Route ID | Path Pattern | Đích chuyển tiếp | Mục đích |
| :--- | :--- | :--- | :--- |
| `ai-service-chat` | `/api/chat/**` | `http://ai-service:8082` | Điều hướng cuộc trò chuyện của khách hàng tới AI Bot. |
| `ai-service-vector-search` | `/api/hotels/vector-search/**` | `http://ai-service:8082` | Điều hướng tìm kiếm ngữ nghĩa khách sạn tới pgvector. |
| `tracking-service-api` | `/api/tracking/**` | `http://tracking-service:8083` | Điều hướng gửi sự kiện hành vi và lấy báo cáo analytics. |
| `core-business-api` | `/api/**` | `http://core-business-service:8081` | Toàn bộ các API nghiệp vụ còn lại (Auth, Hotel, Booking, Admin...). |
| `core-business-uploads`| `/uploads/**` | `http://core-business-service:8081` | Truy cập file ảnh tĩnh đã upload lên server. |

---

## 3. Cơ chế Bảo vệ Endpoint Nội bộ (`/internal/**`)

Các dịch vụ trong hệ thống cung cấp các endpoint nội bộ chỉ để phục vụ liên lạc service-to-service:
* `GET /internal/api/hotels`: AI gọi Core lấy danh sách khách sạn để vector hóa.
* `POST /internal/api/hotels/realtime-context`: AI gọi Core lấy giá phòng và số lượng phòng trống thời gian thực.

### Cơ chế 2 lớp bảo vệ chống tấn công từ bên ngoài:
1. **Lớp 1 (Tại API Gateway):**
   * Trong `JwtAuthenticationGlobalFilter.java`: Bất kỳ request nào từ client chứa chuỗi `/internal/` trong đường dẫn URL đều bị Gateway chặn ngay lập tức và trả về mã lỗi **`403 FORBIDDEN`**.
2. **Lớp 2 (Tại Core Business Service):**
   * Interceptor tại Core kiểm tra header bắt buộc **`X-Internal-Token`**.
   * Chỉ những request mang đúng giá trị bí mật của biến môi trường `INTERNAL_API_TOKEN` mới được phép thực thi.

---

## 4. Mô hình Phân quyền Người dùng (Role-Based Access Control - RBAC)

Hệ thống định nghĩa 3 vai trò chính trong bảng `auth_users`:

```mermaid
graph TD
    User["Người dùng Hệ thống"]
    User -->|Role: CUSTOMER| CustomerRole["Khách hàng: Tìm kiếm, Đặt phòng, Lưu Wishlist, Đánh giá"]
    User -->|Role: PARTNER| PartnerRole["Đối tác: Đăng ký khách sạn, Quản lý phòng, Xem doanh thu riêng"]
    User -->|Role: ADMIN| AdminRole["Quản trị viên: Duyệt đối tác, Cấu hình sàn, Xem thống kê toàn hệ thống"]
```

| Quyền hạn | Khách vãng lai | CUSTOMER | PARTNER | ADMIN |
| :--- | :---: | :---: | :---: | :---: |
| Xem danh sách khách sạn / Tìm kiếm | Có | Có | Có | Có |
| Chat với Trợ lý ảo AI | Có | Có | Có | Có |
| Gửi sự kiện tracking | Có *(AnonymousId)* | Có *(UserId)* | Có | Có |
| Đặt phòng, áp dụng Voucher | Không | **Có** | Không | Không |
| Đăng ký & nộp hồ sơ đối tác | Không | **Có** | Không | Không |
| Đăng khách sạn, cập nhật giá & phòng| Không | Không | **Có** | Không |
| Rút tiền / Xem doanh thu đối tác | Không | Không | **Có** | Không |
| Duyệt hồ sơ đối tác lưu trú | Không | Không | Không | **Có** |
| Quản trị hệ thống & Xem báo cáo tổng | Không | Không | Không | **Có** |

---

## 5. Truy vết Phân tán với `X-Request-Id` (Distributed Tracing)

Mọi HTTP request khi đi qua API Gateway đều được tự động:
1. Kiểm tra header `X-Request-Id`. Nếu client chưa có, Gateway sẽ tự sinh một chuỗi UUID mới.
2. Đính kèm `X-Request-Id` vào MDC (Mapped Diagnostic Context) của log.
3. Chuyển tiếp header này sang các service nội bộ (`core`, `ai`, `tracking`).

👉 **Lợi ích khi vận hành:** Khi có bất kỳ lỗi nào xảy ra trong chuỗi liên service, lập trình viên chỉ cần tìm kiếm mã `req:<UUID>` trong log là có thể thấy toàn bộ hành trình của request từ Gateway $\rightarrow$ Service A $\rightarrow$ Service B.

