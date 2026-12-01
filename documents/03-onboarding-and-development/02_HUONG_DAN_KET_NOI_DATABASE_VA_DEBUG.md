# HƯỚNG DẪN KẾT NỐI DATABASE & DEBUG CÔNG CỤ QUẢN TRỊ

> **Tài liệu thuộc:** Thư mục `docs/03-onboarding-and-development`  
> **Áp dụng cho:** HeidiSQL, DBeaver, MongoDB Compass, RabbitMQ Dashboard, Mailpit

---

## 1. Kết nối MariaDB 11.7 bằng HeidiSQL (`core-business-service`)

> [!NOTE]
> Cổng `3306` trên nhiều máy tính cá nhân thường bị chiếm dụng bởi MySQL hoặc XAMPP cài sẵn. Vì vậy, cổng MariaDB của Docker đã được chuyển tiếp sang cổng **`3307`** trên máy host.

### Các bước thiết lập trong HeidiSQL:
1. Mở **HeidiSQL**.
2. Nhấn nút **New (Mới)** ở góc dưới bên trái để tạo một Session kết nối mới.
3. Điền các thông số chính xác như sau:
   * **Network type:** `MariaDB or MySQL (TCP/IP)`
   * **Hostname / IP:** `127.0.0.1` (hoặc `localhost`)
   * **User:** `root`
   * **Password:** `sapassword` *(hoặc giá trị `DB_PASSWORD` trong file `.env`)*
   * **Port:** **`3307`** *(Không dùng 3306)*
   * **Databases:** Chọn hoặc gõ `mego_hotel_system`
4. Nhấn **Save (Lưu)** $\rightarrow$ Nhấn **Open (Mở)**.

👉 **Các bảng quan trọng cần xem:**
* `auth_users`: Xem danh sách tài khoản, mật khẩu băm, role.
* `hotel_hotels`: Danh sách khách sạn.
* `inventory_room_types`: Các hạng phòng và giá niêm yết.
* `booking_bookings`: Lịch sử đơn đặt phòng.
* `outbox_events`: Các sự kiện đang chờ bắn lên RabbitMQ.

---

## 2. Kết nối PostgreSQL 16 + pgvector bằng HeidiSQL / DBeaver (`ai-service`)

HeidiSQL cũng hỗ trợ kết nối trực tiếp vào cơ sở dữ liệu PostgreSQL:

### Các bước thiết lập trong HeidiSQL:
1. Nhấn **New (Mới)** để tạo một Session mới.
2. Cấu hình thông số:
   * **Network type:** Chọn **`PostgreSQL (TCP/IP)`**
   * **Hostname / IP:** `127.0.0.1`
   * **User:** `mego_ai`
   * **Password:** `mego_ai_pass_2026`
   * **Port:** **`5432`**
   * **Databases:** `mego_ai_db`
3. Nhấn **Open**.

👉 **Các bảng quan trọng cần xem:**
* `hotel_vector_chunks`: Chứa 32 vector embedding 768 chiều của các khách sạn đã được đồng bộ.
* `conversations` & `chat_messages`: Lưu lịch sử tin nhắn của người dùng với trợ lý ảo.
* `processed_events`: Các sự kiện từ RabbitMQ đã được xử lý để chống trùng lặp.

---

## 3. Kết nối MongoDB 7.0 bằng MongoDB Compass (`tracking-service`)

MongoDB Compass là công cụ giao diện trực quan chính thức của MongoDB:

1. Tải và cài đặt **[MongoDB Compass](https://www.mongodb.com/products/tools/compass)**.
2. Mở ứng dụng, tại màn hình **New Connection**, điền chuỗi kết nối:
   ```text
   mongodb://127.0.0.1:27017
   ```
3. Nhấn nút **Connect**.
4. Chọn cơ sở dữ liệu **`mego_tracking`** $\rightarrow$ chọn collection **`tracking_events`**.

👉 **Mẹo lọc dữ liệu trong Compass:**
* Lọc sự kiện đặt phòng: `{ eventType: "BOOKING_CONFIRMED" }`
* Lọc sự kiện xem một khách sạn cụ thể: `{ hotelId: 10 }`
* Sắp xếp theo thời gian mới nhất: điền `{ timestamp: -1 }` vào mục **Sort**.

---

## 4. Quản trị Hàng đợi RabbitMQ qua Web Management Console

* **Địa chỉ URL:** `http://localhost:15672`
* **Tài khoản:** `guest`
* **Mật khẩu:** `guest`

### Các mục cần kiểm tra khi Debug sự kiện:
1. **Tab `Exchanges`:** Tìm kiếm exchange `mego.events.exchange`. Nhấp vào để xem các liên kết (Bindings) tới các Queue con.
2. **Tab `Queues`:**
   * `mego.ai.hotel-changed.queue`: Theo dõi số lượng message đồng bộ khách sạn đang chờ xử lý.
   * `mego.tracking.booking.queue`: Theo dõi message đơn đặt phòng gửi sang tracking.
   * `mego.ai.dlq` & `mego.tracking.booking.dlq`: **Dead Letter Queue** — Nếu có message ở đây, nghĩa là có lỗi phân giải JSON hoặc ngoại lệ khi xử lý, lập trình viên có thể bấm **Get messages** để đọc nội dung lỗi.

---

## 5. Bắt Email OTP & Thông báo bằng Mailpit

* **Địa chỉ Web UI:** `http://localhost:8025`
* **Cổng SMTP giả lập:** `1025`

### Cách sử dụng khi kiểm thử chức năng Email:
1. Khi bạn thực hiện **Đăng ký tài khoản mới** hoặc bấm **Quên mật khẩu** trên website, `core-business-service` sẽ gửi email OTP qua cổng SMTP `1025` của Mailpit.
2. Bạn mở ngay trình duyệt tại `http://localhost:8025`.
3. Email sẽ xuất hiện ngay lập tức trong hộp thư đến (Inbox) của Mailpit với giao diện HTML đầy đủ, giúp bạn lấy mã OTP 6 số để xác thực mà không cần cài đặt tài khoản Gmail thật hay lo lắng bị giới hạn hạn ngạch gửi mail.

