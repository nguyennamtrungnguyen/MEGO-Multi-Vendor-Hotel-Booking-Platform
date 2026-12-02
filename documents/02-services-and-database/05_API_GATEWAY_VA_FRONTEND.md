# API GATEWAY & FRONTEND WEB APPLICATION

> **Tài liệu thuộc:** Thư mục `docs/02-services-and-database`  
> **Source code:** `api-gateway/` và `frontend/`

---

## 1. Spring Cloud API Gateway (Port 8080)

`api-gateway` là cửa ngõ giao tiếp duy nhất giữa Frontend và hệ thống Microservices backend.

### 1.1. Các chức năng trọng yếu của Gateway:
1. **Quản lý Định tuyến Tập trung (Centralized Routing):**
   * Mọi request từ trình duyệt chỉ cần gửi tới địa chỉ `http://localhost:8080`.
   * Gateway tự động kiểm tra tiền tố URL và chuyển tiếp tới service đích tương ứng trong mạng nội bộ.
2. **Kiểm soát CORS Tập trung (Cross-Origin Resource Sharing):**
   * Thay vì cấu hình CORS riêng lẻ ở từng microservice dễ gây xung đột hoặc trùng lặp header (`Access-Control-Allow-Origin`), Gateway xử lý CORS duy nhất tại tầng biên.
   * Danh sách origin được phép: `http://localhost:5173`, `http://localhost:3000`, `http://localhost:80`.
   * Hỗ trợ đầy đủ các phương thức HTTP: `GET, POST, PUT, PATCH, DELETE, OPTIONS`.
3. **Bộ lọc Xác thực Toàn cục (JwtAuthenticationGlobalFilter):**
   * Tự động giải mã Bearer Token trong header `Authorization`.
   * Nếu Token hợp lệ, Gateway tự động đính kèm thêm các header nhận dạng:
     * `X-User-Id`: ID người dùng trong DB.
     * `X-User-Role`: Quyền của người dùng (`CUSTOMER`, `PARTNER`, `ADMIN`).
     * `X-User-Email`: Email của người dùng.
   * Các microservice nội bộ chỉ cần đọc thông tin từ các header này mà không cần tốn tài nguyên verify chữ ký JWT hay query lại DB.
4. **Phòng chống Rò rỉ Bảo mật (Internal Leakage Prevention):**
   * Mọi request xuất phát từ client bên ngoài có đường dẫn chứa `/internal/` sẽ bị Gateway chặn ngay lập tức và trả về mã lỗi `403 FORBIDDEN`.

---

## 2. Frontend Web Application (React 19 + TypeScript + Vite)

> Cổng chạy trên máy host: **`5173`** (Trong Docker chạy qua Nginx port 80)

Frontend của MEGO là một ứng dụng Single Page Application (SPA) hiện đại, sử dụng **React 19**, **TypeScript**, **Vite** và chia thành 4 phân hệ chính:

```mermaid
graph TD
    App["Frontend Single Page Application (Vite + React 19)"]

    subgraph Modules["4 Phân hệ Nghiệp vụ trong src/modules/"]
        Guest["1. Guest Module:<br/>- Trang chủ, banner điểm đến<br/>- Tìm kiếm khách sạn cơ bản & Vector AI<br/>- Chi tiết khách sạn, xem phòng<br/>- Đăng ký / Đăng nhập / Quên mật khẩu OTP"]
        Customer["2. Customer Module:<br/>- Khung chat trợ lý ảo AI RAG<br/>- Quy trình đặt phòng & áp dụng voucher<br/>- Quản lý đơn phòng của tôi, lịch sử lưu trú<br/>- Ví điểm thưởng & Danh sách yêu thích (Wishlist)<br/>- Đánh giá xếp hạng sao và viết nhận xét"]
        Partner["3. Partner Module (Portal Đối tác):<br/>- Nộp hồ sơ đối tác doanh nghiệp<br/>- Dashboard quản trị khách sạn<br/>- Quản lý hạng phòng, giá và tồn kho từng ngày<br/>- Tiếp nhận và xử lý đơn đặt phòng của khách<br/>- Thống kê doanh thu & Yêu cầu giải ngân"]
        Admin["4. Admin Module (Portal Quản trị sàn):<br/>- Duyệt hồ sơ pháp lý của đối tác mới<br/>- Quản lý danh mục điểm đến, tiện ích toàn sàn<br/>- Quản lý chiến dịch Voucher & Hạng thành viên<br/>- Xem báo cáo tổng doanh thu sàn và Audit Logs"]
    end

    App --> Guest
    App --> Customer
    App --> Partner
    App --> Admin
```

---

## 3. Cấu trúc Thư mục Mã nguồn Frontend

Cấu trúc trong thư mục `frontend/src`:

| Thư mục | Mục đích |
| :--- | :--- |
| `components/` | Các UI components tái sử dụng (Button, Modal, Input, Card, Header, Footer, StarRating...). |
| `contexts/` | React Contexts quản lý trạng thái toàn cục (AuthContext, NotificationContext, ThemeContext). |
| `hooks/` | Custom hooks hỗ trợ tương tác (useAuth, useDebounce, useTracking, useChat). |
| `locales/` | Bộ từ điển đa ngôn ngữ Việt – Anh (`react-i18next`). |
| `modules/` | Mã nguồn chia theo 4 nhóm người dùng: `guest/`, `customer/`, `partner/`, `admin/`. |
| `routers/` | Cấu hình **React Router v7** với các Protected Route theo từng Role (`AdminRoute`, `PartnerRoute`). |
| `services/` | Các hàm gọi API Axios chuẩn hóa (`apiClient.ts`), đính kèm Bearer JWT và xử lý lỗi tập trung. |
| `stores/` | Quản lý trạng thái toàn cục bằng **Redux Toolkit** (`auth`, `chat`...). |
| `types/` | Định nghĩa kiểu TypeScript cho tất cả DTOs của Backend để đảm bảo Type-Safety 100%. |

---

## 4. Cơ chế Tracking Tự động trên Frontend

Để phục vụ `tracking-service`, frontend tích hợp hook **`useTracking`**:
* Khi người dùng chuyển trang $\rightarrow$ Tự động gửi sự kiện `PAGE_VIEW` kèm đường dẫn `path`.
* Khi người dùng mở trang chi tiết một khách sạn $\rightarrow$ Tự động gửi sự kiện `VIEW_HOTEL` kèm `hotelId`.
* Sử dụng cơ chế gom sự kiện (Batching) trong khoảng 2-3 giây để gửi gộp, giúp website vận hành mượt mà và không làm nghẽn đường truyền mạng.

