# Hướng dẫn Chi tiết Sử dụng Phân hệ Quản trị (Admin Portal) – MeGo Platform

Tài liệu này hướng dẫn chi tiết cách vận hành, thao tác trên giao diện (UI Workflow), ý nghĩa các chỉ số và luồng dữ liệu của toàn bộ **11 mục chức năng** trên thanh điều hướng **MeGo Admin Portal** (`http://localhost:5173/admin`).

---

## I. Thông tin Truy cập & Chuẩn bị Dữ liệu Test

### 1. Đường dẫn truy cập
- **Trang Đăng nhập Admin:** `http://localhost:5173/admin/login`
- **Trang Tổng quan Admin (Dashboard):** `http://localhost:5173/admin` (hoặc `http://localhost:5173/admin/dashboard`)

### 2. Tài khoản Quản trị viên mặc định
| Vai trò | Email đăng nhập | Mật khẩu | Quyền hạn |
| :--- | :--- | :--- | :--- |
| **Super Admin** | `admin@mego.vn` | `Admin@123` | Toàn quyền hệ thống (Root L4) |
| **Content Moderator** | `mod.content@mego.vn` | `Admin@123` | Kiểm duyệt đánh giá, khách sạn & nội dung |
| **Finance Admin** | `finance.admin@mego.vn` | `Admin@123` | Quản lý doanh thu, đối soát & phê duyệt Payout |

### 3. Nạp dữ liệu mẫu để kiểm thử đầy đủ chức năng
Để có sẵn dữ liệu phong phú cho cả 10 phân hệ quản trị, bạn chạy file [`admin_test_data.sql`](admin_test_data.sql) trên **HeidiSQL / DBeaver** (kết nối `localhost:3307`, user `root`, mật khẩu `mego_root_pass_2026`, database `mego_hotel_system`) hoặc chạy bằng lệnh Docker:

```powershell
docker cp admin_test_data.sql mego_mariadb:/tmp/admin_test_data.sql
docker exec mego_mariadb mariadb -u root -pmego_root_pass_2026 --default-character-set=utf8mb4 mego_hotel_system -e "SOURCE /tmp/admin_test_data.sql"
```

---

## II. Cấu trúc Menu Điều hướng (Sidebar Admin Portal)

Thanh Sidebar bên trái của Admin được chia thành **3 nhóm nghiệp vụ chính** với **10 mục**:

1. **ĐIỀU HÀNH & ĐỐI TÁC**
   - `Tổng quan Admin` (`/admin`)
   - `Duyệt hồ sơ Đối tác` (`/admin/partners`)
   - `Quản lý Khách sạn & Listing` (`/admin/hotels`)
   - `Tài khoản Người dùng` (`/admin/users`)
2. **KINH DOANH & TÀI CHÍNH**
   - `Quản lý Đơn đặt phòng` (`/admin/bookings`)
   - `Khuyến mãi Toàn sàn` (`/admin/promotions`)
   - `Hoa hồng & Báo cáo` (`/admin/finance`)
   - `Kiểm duyệt Đánh giá` (`/admin/reviews`)
3. **HẠ TẦNG & BẢO MẬT**
   - `Nhật ký Hệ thống (Audit)` (`/admin/audit-logs`)
   - `Cổng bảo mật (2FA Login)` (`/admin/login`)

---

## III. Hướng dẫn Chi tiết Từng Chức năng

---

### NHÓM 1: ĐIỀU HÀNH & ĐỐI TÁC

#### 1. Tổng quan Admin (`/admin`)
- **Mục đích:** Theo dõi sức khỏe toàn sàn theo thời gian thực (GMV, Doanh thu hoa hồng, Số lượng Booking, Số lượng Đối tác, Hồ sơ chờ duyệt khẩn).
- **Các thao tác trên giao diện:**
  1. **Bộ lọc thời gian (Góc phải trên):**
     - **Hôm nay:** Lọc các đơn đặt phòng phát sinh trong ngày hiện tại và hiển thị biểu đồ biến động theo khung giờ (`00:00` → `Hiện tại`).
     - **7 ngày qua:** Lọc dữ liệu trong 7 ngày gần nhất, trục biểu đồ hiển thị theo từng ngày (`dd/MM`).
     - **Tháng này (`MM/YYYY`):** Tự động lấy theo tháng/năm thực tế của hệ thống (ví dụ: `Tháng này (11/2026)`), hiển thị xu hướng 12 tháng gần nhất.
     - **Tùy chỉnh:** Khi bấm vào sẽ mở thanh chọn **Từ ngày** – **Đến ngày** → Bấm **Áp dụng bộ lọc** để tính toán lại KPI và biểu đồ theo đúng khoảng ngày đã chọn.
  2. **Xuất báo cáo (`.csv`):**
     - Bấm nút **`Xuất báo cáo (.csv)`** → Trình duyệt mở hộp thoại **Save As (Lưu dưới dạng)** của Windows (mặc định trỏ sẵn vào thư mục **`Downloads`**).
     - Bạn có thể đổi tên file hoặc chọn bất kỳ thư mục nào trên máy tính để lưu. File CSV có sẵn mã hóa **UTF-8 BOM** để mở trực tiếp bằng **Microsoft Excel** không bị lỗi font tiếng Việt.
  3. **Làm mới dữ liệu:**
     - Bấm nút **`Làm mới dữ liệu`** để gọi lại API `/api/admin/dashboard` và đồng bộ số liệu mới nhất từ MariaDB.
  4. **Tương tác trên Biểu đồ & Bảng phía dưới:**
     - Rê chuột (hover) qua các điểm trên **Biểu đồ Xu hướng GMV & Hoa hồng** hoặc các lát cắt trên **Biểu đồ Donut Phân bổ Doanh thu** để xem chi tiết doanh thu từng mốc/khu vực.
     - Tại bảng **Hồ sơ Đối tác & Khách sạn chờ thẩm định** (góc dưới bên trái): Có thể bấm **Duyệt nhanh**, **Bổ sung**, hoặc bấm **Xem toàn bộ** để chuyển sang trang Duyệt Đối tác.

---

#### 2. Duyệt hồ sơ Đối tác (`/admin/partners`)
- **Mục đích:** Thẩm định pháp lý (GPKD, PCCC, CCCD, Mã số thuế, Tài khoản ngân hàng) cho các chủ khách sạn đăng ký làm đối tác trên sàn MeGo.
- **Bố cục giao diện:** Chia 2 cột (**Danh sách hồ sơ bên trái** – **Chi tiết thẩm định bên phải**).
- **Các bước thao tác:**
  1. **Tìm kiếm & Lọc hồ sơ (Cột trái):**
     - Nhập từ khóa vào ô tìm kiếm (tên khách sạn, mã hồ sơ `#PRQ-...`, mã số thuế, tên người đại diện).
     - Lọc theo Tab: **Tất cả hồ sơ** hoặc **Ưu tiên duyệt (Điểm pháp lý ≥ 90%)**, hoặc lọc theo khu vực (`Đà Nẵng`, `Phú Quốc`, `Nha Trang`...).
     - Click vào 1 thẻ hồ sơ bất kỳ ở cột trái để xem chi tiết ở cột phải.
  2. **Kiểm tra thông tin & Chứng từ (Cột phải):**
     - Xem thông tin pháp nhân, mã số thuế, CCCD, số tài khoản ngân hàng nhận thanh toán đối soát, hình ảnh cơ sở lưu trú và danh sách tài liệu đính kèm (có thể bấm xem/tải file).
  3. **Ra quyết định thẩm định:**
     - **Phê duyệt & Kích hoạt Partner (`approve`):** Cấp quyền `APPROVED` cho hồ sơ và `PartnerProfile`, tự động kích hoạt tài khoản user của đối tác (`ACTIVE`) và khởi tạo khách sạn nháp để đối tác bắt đầu cấu hình phòng.
     - **Yêu cầu bổ sung (`request_docs`):** Nhập ghi chú các giấy tờ còn thiếu (ví dụ: *Bổ sung biên bản nghiệm thu PCCC 2026*) để đối tác nộp lại.
     - **Từ chối hồ sơ (`reject`):** Nhập lý do từ chối và xác nhận. Mọi quyết định đều tự động ghi vào **Audit Log**.

---

#### 3. Quản lý Khách sạn & Listing (`/admin/hotels`)
- **Mục đích:** Kiểm duyệt chất lượng hình ảnh, mô tả, hạng sao và kiểm soát trạng thái hiển thị (`Live` / `Chờ duyệt` / `Tạm ngưng`) của các khách sạn trên sàn.
- **Các bước thao tác:**
  1. **Tìm kiếm cơ sở lưu trú:**
     - Nhập tên khách sạn, mã `#HTL-...` hoặc địa chỉ vào thanh tìm kiếm.
  2. **Xem chi tiết & Xét duyệt:**
     - Trên mỗi dòng khách sạn trong danh sách (hoặc nút **Xem nhanh Hồ sơ P42**), bấm nút **Xét duyệt / Kiểm tra** để mở **Modal Xét duyệt Khách sạn**.
  3. **Thực hiện thao tác quản trị trong Modal:**
     - **Phê duyệt hiển thị Live (`APPROVED`):** Cho phép khách sạn xuất hiện công khai trên trang tìm kiếm của khách hàng và phát sự kiện đồng bộ sang `ai-service` (Vector Search).
     - **Yêu cầu chỉnh sửa:** Gửi thông báo yêu cầu đối tác cập nhật lại hình ảnh hoặc thông tin mô tả.
     - **Tạm ngưng niêm yết (`SUSPENDED`):** Ẩn khách sạn khỏi kết quả tìm kiếm trên sàn khi phát hiện vi phạm hoặc khách sạn đang bảo trì.

---

#### 4. Tài khoản Người dùng (`/admin/users`)
- **Mục đích:** Quản lý toàn bộ tài khoản trên hệ thống (`Customer`, `Partner`, `Admin`), tra cứu lịch sử chi tiêu/điểm thưởng và xử lý khóa/mở khóa tài khoản vi phạm.
- **Các bước thao tác:**
  1. **Tra cứu & Bộ lọc:**
     - Tìm kiếm theo Họ tên, Email, Số điện thoại hoặc mã định danh (`USR-...`).
     - Lọc theo **Vai trò** (`Tất cả vai trò`, `Khách hàng - Customer`, `Đối tác - Partner`, `Quản trị - Admin`).
     - Lọc theo **Trạng thái** (`Tất cả trạng thái`, `Đang hoạt động`, `Đình chỉ`, `Chờ xác minh`).
  2. **Đình chỉ (Khóa) tài khoản vi phạm:**
     - Với tài khoản đang hoạt động (`Active`), bấm nút **Đình chỉ** (màu đỏ ở cột Thao tác).
     - Trong **Modal Đình chỉ Tài khoản** hiện ra:
       1. Chọn **Thời hạn khóa:** `7 ngày`, `30 ngày`, hoặc `Vĩnh viễn`.
       2. Chọn **Lý do đình chỉ** (Gian lận khuyến mãi, Spam giữ phòng ảo, Ngôn từ xúc phạm...).
       3. Nhập **Ghi chú bằng chứng** chi tiết.
       4. Tích chọn gửi thông báo Email/SMS và ghi Audit Log → Bấm **Xác nhận Đình chỉ**.
     - *Kết quả:* Tài khoản chuyển sang trạng thái `LOCKED` (`Đình chỉ`) trong DB và không thể đăng nhập.
  3. **Mở khóa tài khoản (`Unsuspend`):**
     - Với tài khoản đang ở trạng thái `Đang bị khóa`, bấm nút **Mở khóa** (màu xanh lá) ngay trên dòng đó để khôi phục trạng thái `ACTIVE`.
  4. **Thêm tài khoản Quản trị viên nội bộ (`+ Thêm tài khoản Admin`):**
     - Bấm nút **`+ Thêm tài khoản Admin`** ở góc phải trên → Điền Họ tên, Số điện thoại, Email đăng nhập, Mật khẩu khởi tạo và Địa chỉ → Bấm **Tạo tài khoản Admin**.

---

### NHÓM 2: KINH DOANH & TÀI CHÍNH

#### 5. Quản lý Đơn đặt phòng (`/admin/bookings`)
- **Mục đích:** Giám sát toàn bộ đơn đặt phòng trên sàn, kiểm tra trạng thái thanh toán (`VNPay`, `Stripe`, `Thanh toán tại khách sạn`) và hỗ trợ hủy đơn khi có khiếu nại.
- **Các bước thao tác:**
  1. **Tìm kiếm & Lọc đơn:**
     - Tìm theo mã đơn (`MEGO-2026-...`), tên khách hàng, số điện thoại hoặc tên khách sạn.
     - Lọc theo trạng thái đặt phòng: `Tất cả trạng thái`, `Đã xác nhận (Confirmed)`, `Đã hoàn tất (Completed)`, `Đã hủy (Cancelled)`.
  2. **Can thiệp Hủy đơn đặt phòng:**
     - Đối với đơn đang ở trạng thái `Đã xác nhận`, bạn có thể bấm nút **Hủy đơn** ở cột Thao tác để chuyển trạng thái đơn sang `CANCELLED` và ghi nhận vào Audit Log.
  3. **Xuất danh sách đơn:**
     - Bấm nút **Xuất danh sách đơn (.xlsx)** ở góc phải trên để trích xuất dữ liệu.

---

#### 7. Khuyến mãi Toàn sàn (`/admin/promotions`)
- **Mục đích:** Tạo và điều phối các chiến dịch mã giảm giá cấp toàn sàn (`VoucherScope = PLATFORM`), theo dõi tỷ lệ giải ngân ngân sách khuyến mãi.
- **Bố cục giao diện:** Chia 2 khu vực (**Danh sách chiến dịch bên trái** – **Form Phát hành Voucher mới bên phải**).
- **Các bước thao tác:**
  1. **Quản lý các chiến dịch hiện có (Bên trái):**
     - Quan sát thanh tiến độ lượt sử dụng (`usageCount / usageLimit`) và cảnh báo sắp hết lượt.
     - Bấm nút **Tạm dừng / Kích hoạt** để bật hoặc dừng khẩn cấp một mã giảm giá.
     - Bấm nút **Xóa** (biểu tượng thùng rác) để gỡ bỏ chiến dịch.
  2. **Tạo Chiến dịch Khuyến mãi mới (Form bên phải):**
     - Điền **Tên chiến dịch** (VD: *Siêu Sale Hè Phú Quốc*), **Mã Voucher** (VD: `SUMMER2026`).
     - Chọn **Loại giảm giá** (`Theo %` hoặc `Số tiền cố định`), nhập **Mức hiển thị giảm**, **Đơn tối thiểu**, **Giới hạn lượt dùng**, **Tổng ngân sách**.
     - Bấm **Kích hoạt & Phát hành Voucher** → Chiến dịch mới xuất hiện ngay bên trái và được lưu vào bảng `promotion_vouchers` trong DB để khách hàng sử dụng khi đặt phòng.

---

#### 8. Hoa hồng & Báo cáo (`/admin/finance`)
- **Mục đích:** Đối soát doanh thu GMV của từng đối tác, tính toán phí hoa hồng sàn thu (mặc định 12% – 15%) và phê duyệt lệnh rút tiền Payout (`payment_payouts`).
- **Các bước thao tác:**
  1. **Lọc kỳ đối soát & khu vực:**
     - Chọn kỳ báo cáo (`Tuần này`, `Tháng này`, `Quý này`) và lọc theo thành phố/tỉnh thành hoặc tìm theo tên đối tác.
  2. **Bảng Đối soát Doanh thu Đối tác:**
     - Hiển thị rõ cho từng đối tác: **Số lượng đơn hoàn tất**, **Tổng GMV**, **% Hoa hồng**, **Số tiền hoa hồng sàn thu**, và **Số tiền chờ chi trả (Net Payout)**.
     - Với đối tác có trạng thái `Chờ duyệt lệnh Payout`, bấm nút **Duyệt Payout** trên dòng đó để mở khu vực xác nhận chuyển khoản.
  3. **Xử lý Lệnh rút tiền chi tiết (Danh sách Payout):**
     - Xem các lệnh rút tiền của đối tác (`PO-2026-...`) với các trạng thái:
       - `PENDING` (*Chờ duyệt*): Bấm **Phê duyệt lệnh** hoặc **Từ chối** (nhập lý do từ chối để hoàn tiền lại vào số dư khả dụng của đối tác).
       - `APPROVED` (*Đã duyệt, chờ chuyển khoản*): Nhập **Mã tham chiếu giao dịch ngân hàng (Reference Code)** (VD: `FT26310998877`) rồi bấm **Xác nhận đã chuyển tiền (`PAID`)**.

---

#### 9. Kiểm duyệt Đánh giá (`/admin/reviews`)
- **Mục đích:** Xử lý các đánh giá của khách hàng bị đối tác khách sạn gắn cờ báo cáo vi phạm (`status = REPORTED`).
- **Bố cục giao diện:** Chia 2 cột (**Hàng đợi đánh giá bị báo cáo bên trái** – **Hồ sơ đối chất & Phán quyết bên phải**).
- **Các bước thao tác:**
  1. **Chọn vụ việc (Cột trái):**
     - Click chọn một đánh giá đang ở trạng thái `Chờ xử lý` (`Khẩn cấp` / `AI Flag`).
  2. **Xem hồ sơ đối chất (Cột phải):**
     - Xem điểm đánh giá chi tiết (Vị trí, Sạch sẽ, Dịch vụ, Giá cả), nội dung bình luận của khách hàng và các vi phạm được phát hiện (`OFFENSIVE`, `NOT_A_GUEST`, `SPAM`, `OTHER`).
     - Đọc phần **Giải trình từ Ban quản lý Khách sạn** và tài liệu bằng chứng đính kèm.
  3. **Ra phán quyết kiểm duyệt (Khung dưới cùng cột phải):**
     - Chọn 1 trong các hình thức xử lý:
       - **Ẩn đánh giá vi phạm (`hide`):** Chuyển trạng thái đánh giá trong DB sang `HIDDEN` (không hiển thị trên trang khách sạn để bảo vệ điểm uy tín cho đối tác).
       - **Bác bỏ khiếu nại – Giữ nguyên (`dismiss`):** Khi đánh giá của khách là trung thực, chuyển trạng thái về `VISIBLE` (hiển thị công khai).
       - **Cảnh cáo người dùng (`user_warned`):** Ẩn đánh giá đồng thời gắn cảnh cáo vi phạm tiêu chuẩn cộng đồng.
     - Nhập **Ghi chú kiểm toán (Audit Note)** → Bấm **Thực thi phán quyết**.

---

### NHÓM 3: HẠ TẦNG & BẢO MẬT

#### 10. Nhật ký Hệ thống Audit (`/admin/audit-logs`)
- **Mục đích:** Lưu vết bất biến (Audit Trail) toàn bộ mọi thao tác của các quản trị viên trên hệ thống để phục vụ kiểm toán và bảo mật.
- **Các bước thao tác:**
  1. **Tra cứu lịch sử:**
     - Nhập từ khóa vào ô tìm kiếm (tên Admin thực hiện, tên hành động như *Đình chỉ*, *Phê duyệt Payout*, hoặc mã đối tượng như `MEGO-2026-...`, `#PRQ-...`).
  2. **Kiểm tra tính toàn vẹn:**
     - Ngay sau khi bạn thực hiện bất kỳ thao tác nào ở các mục 2 → 9 (duyệt đối tác, khóa user, mở bán khách sạn, tạo khuyến mãi, duyệt payout, ẩn đánh giá...), hãy mở trang **Nhật ký Hệ thống** để thấy bản ghi mới nhất xuất hiện ở đầu bảng kèm thời gian thực và địa chỉ IP.
  3. **Xuất tệp Audit Trail:**
     - Bấm nút **Xuất tệp Audit Trail** ở góc phải trên để trích xuất nhật ký bảo mật.

---

#### 11. Cổng bảo mật (2FA Login) (`/admin/login`)
- **Mục đích:** Màn hình xác thực đăng nhập 2 bước dành riêng cho quản trị viên (tách biệt hoàn toàn với cổng đăng nhập của Khách hàng và Đối tác, không cho phép tự đăng ký hoặc đăng nhập qua mạng xã hội).
- Nếu bạn đã đăng nhập với quyền `ADMIN`, khi bấm vào mục này hệ thống sẽ tự động xác nhận phiên hợp lệ và điều hướng về lại trang Tổng quan (`/admin/dashboard`). Để thử lại luồng đăng nhập, bạn bấm vào **Avatar góc trên bên phải** → chọn **Đăng xuất**.

---

## IV. Checklist Kiểm thử Nhanh (Dành cho Demo / Bảo vệ Đồ án)

Bạn có thể đi theo kịch bản 5 phút sau để trình diễn trọn vẹn luồng Admin:
1. **Tại Tổng quan (`/admin`):** Chuyển đổi qua lại giữa `Hôm nay` → `7 ngày qua` → `Tháng này` → `Tùy chỉnh`, sau đó bấm **`Xuất báo cáo (.csv)`** và lưu file ra Desktop/Downloads rồi mở bằng Excel.
2. **Tại Duyệt Đối tác (`/admin/partners`):** Chọn hồ sơ `#PRQ-2026-0891` (*Grand Ocean Luxury Resort*) đang chờ duyệt → Bấm **Phê duyệt**.
3. **Tại Quản lý Khách sạn (`/admin/hotels`):** Chọn khách sạn đang ở trạng thái *Chờ duyệt mở bán* hoặc *Tạm ngưng* → Mở Modal xét duyệt → Bấm **Phê duyệt hiển thị Live**.
4. **Tại Tài khoản Người dùng (`/admin/users`):** Tìm user `customer.fraud@mego.vn` đang bị đình chỉ → Bấm **Mở khóa**, sau đó thử bấm **Đình chỉ** lại với thời hạn `7 ngày`.
5. **Tại Khuyến mãi (`/admin/promotions`):** Điền form bên phải tạo mã `DEMO2026` → Bấm **Phát hành**, sau đó bấm **Tạm dừng** mã vừa tạo ở cột trái.
6. **Tại Hoa hồng & Báo cáo (`/admin/finance`):** Chọn đối tác có lệnh rút tiền đang chờ → Bấm **Duyệt Payout**.
7. **Tại Kiểm duyệt Đánh giá (`/admin/reviews`):** Chọn đánh giá 1 sao bị báo cáo `OFFENSIVE` → Chọn **Ẩn đánh giá vi phạm** → Bấm **Thực thi phán quyết**.
8. **Tại Nhật ký Hệ thống (`/admin/audit-logs`):** Mở ra để chứng minh toàn bộ các thao tác ở bước 2 → 7 vừa thực hiện đều đã được ghi vết tự động vào Database.
