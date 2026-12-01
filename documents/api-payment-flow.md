# MeGo Payment, Partner Confirmation, Dispute Report & Notification API

Tài liệu API cho luồng đặt phòng chuyển khoản có đối tác xác nhận, khiếu nại lên Admin và thông báo đa vai trò (`CUSTOMER`, `PARTNER`, `ADMIN`).

## Quy ước chung
- **Xác thực**: JWT Bearer token (`Authorization: Bearer <token>`).
- **Thời gian**: ISO 8601 (`YYYY-MM-DDTHH:mm:ss`).
- **Tiền tệ**: Số nguyên VND.
- **Lỗi xung đột trạng thái / đồng thời**: HTTP `409 Conflict` với body:
  ```json
  {
    "message": "Trạng thái đơn đã thay đổi...",
    "latestStatus": "CONFIRMED"
  }
  ```

---

## 1. Customer APIs (`ROLE_CUSTOMER`)

### 1.1 Kiểm tra mã khuyến mãi
- `POST /api/customer/promo/validate`
- **Request**:
  ```json
  {
    "code": "SUMMER20",
    "hotelId": 1,
    "roomTypeId": 10,
    "checkIn": "2026-12-01",
    "checkOut": "2026-12-03",
    "rooms": 1
  }
  ```
- **Response**:
  ```json
  {
    "valid": true,
    "code": "SUMMER20",
    "name": "Giảm 20% mùa hè",
    "originalAmount": 2000000,
    "discountAmount": 400000,
    "finalAmount": 1600000,
    "message": "Áp dụng mã khuyến mãi thành công."
  }
  ```

### 1.2 Tạo đơn đặt phòng chuyển khoản
- `POST /api/customer/bookings/bank-transfer`
- **Request**:
  ```json
  {
    "hotelId": 1,
    "roomTypeId": 10,
    "checkIn": "2026-12-01",
    "checkOut": "2026-12-03",
    "rooms": 1,
    "adults": 2,
    "children": 0,
    "guestName": "Nguyễn Văn A",
    "guestPhone": "0901234567",
    "guestEmail": "a@example.com",
    "specialRequest": "Phòng tầng cao",
    "expectedArrival": "14:00",
    "promoCode": "SUMMER20"
  }
  ```
- **Response** (`200 OK`): Trả về `BookingFlowDto` với `status = "PENDING_PAYMENT"`, `paymentStatus = "UNPAID"`, `holdExpiresAt = now + 10 phút`.
- **Lỗi**: `400 Bad Request` nếu khách sạn chưa cấu hình `HotelPaymentAccount` (`"Khách sạn chưa hỗ trợ chuyển khoản"`), ngày không hợp lệ, hết phòng hoặc mã khuyến mãi không hợp lệ.

### 1.3 Lấy thông tin thanh toán & mã QR
- `GET /api/customer/bookings/{id}/payment-info`
- **Response** (`200 OK`):
  ```json
  {
    "bookingId": 100,
    "bookingCode": "MG12AB34CD",
    "status": "PENDING_PAYMENT",
    "paymentStatus": "UNPAID",
    "amount": 1600000,
    "transferContent": "MG12AB34CD",
    "holdExpiresAt": "2026-12-01T10:10:00",
    "bankCode": "VCB",
    "bankName": "Vietcombank",
    "accountNo": "0123456789",
    "accountName": "KHACH SAN ABC",
    "qrImageUrl": null,
    "qrUrl": "https://img.vietqr.io/image/VCB-0123456789-compact2.png?amount=1600000&addInfo=MG12AB34CD&accountName=KHACH%20SAN%20ABC"
  }
  ```

### 1.4 Xem trạng thái thanh toán & quyền khiếu nại
- `GET /api/customer/bookings/{id}/payment-state`
- **Response**: Trả về `status`, `paymentStatus`, `holdExpiresAt`, `claimedAt`, `partnerRespondBy`, `confirmedAt`, `rejectedReason`, `cancelReason`, `canReport` (`true` khi `AWAITING_PARTNER_CONFIRM` đã quá `partnerRespondBy` và chưa có report mở), `hasOpenReport`, `latestReportId`.

### 1.5 Báo đã chuyển tiền (Idempotent)
- `POST /api/customer/bookings/{id}/claim-transfer`
- Chuyển `Booking` sang `AWAITING_PARTNER_CONFIRM`, `paymentStatus = CLAIMED`, `partnerRespondBy = now + 10 phút`, tạo `PaymentRequest (PENDING)` và thông báo cho Partner.
- Gọi lại lần 2 khi đang `AWAITING_PARTNER_CONFIRM` sẽ trả về trạng thái hiện tại, không tạo thêm `PaymentRequest`.

### 1.6 Gửi khiếu nại thanh toán lên Admin
- `POST /api/customer/bookings/{id}/payment-report` (`multipart/form-data`)
  - `description`: text (bắt buộc)
  - `receipt`: file ảnh biên lai (`png`/`jpg`/`jpeg`/`webp`, tối đa 2MB, tùy chọn)
- Chỉ hợp lệ khi đơn đang `AWAITING_PARTNER_CONFIRM` và `now > partnerRespondBy`.
- Chuyển đơn sang `PAYMENT_DISPUTED`, tạo `PaymentReport (OPEN)`, thông báo tất cả `ADMIN` và Partner.

### 1.7 Hủy đơn đặt phòng
- `POST /api/customer/bookings/{id}/cancel-flow`
  ```json
  { "reason": "Thay đổi lịch trình" }
  ```
- `PENDING_PAYMENT` → `CANCELLED`, hoàn tồn kho.
- `CONFIRMED` → `CANCELLED`, áp dụng chính sách hoàn tiền (`>3 ngày`: 100%, `1–3 ngày`: 50%, `<24h`: 0%), `paymentStatus = REFUNDING` (nếu có hoàn tiền), hoàn tồn kho, thông báo Partner.

### 1.8 Thông báo Customer (v2)
- `GET /api/customer/v2/notifications?unreadOnly=false`
- `GET /api/customer/v2/notifications/unread-count`
- `POST /api/customer/v2/notifications/{id}/read`
- `POST /api/customer/v2/notifications/read-all`

---

## 2. Partner APIs (`ROLE_PARTNER`, `ROLE_PARTNER_STAFF`)

### 2.1 Cấu hình tài khoản ngân hàng của khách sạn
- `GET /api/partner/hotels/{hotelId}/payment-account`
- `PUT /api/partner/hotels/{hotelId}/payment-account`
  ```json
  {
    "bankCode": "VCB",
    "bankName": "Vietcombank",
    "accountNo": "0123456789",
    "accountName": "CONG TY KHACH SAN MEGO",
    "qrImageUrl": null
  }
  ```

### 2.2 Danh sách & xử lý yêu cầu xác nhận thanh toán
- `GET /api/partner/payment-requests?status=PENDING`
- `POST /api/partner/payment-requests/{id}/confirm`
  - Chuyển đơn → `CONFIRMED`, `paymentStatus = PAID`, trừ tồn kho (`SOLD`), tự động đóng `PaymentReport` đang mở với kết luận `"Đối tác đã phản hồi"`, thông báo Customer.
- `POST /api/partner/payment-requests/{id}/reject`
  ```json
  { "reason": "Chưa nhận được tiền chuyển khoản" }
  ```
  - Chuyển đơn → `REJECTED`, `paymentStatus = UNPAID`, hoàn tồn kho, thông báo Customer.

### 2.3 Thông báo Partner (v2)
- `GET /api/partner/v2/notifications?unreadOnly=false`
- `GET /api/partner/v2/notifications/unread-count`
- `POST /api/partner/v2/notifications/{id}/read`
- `POST /api/partner/v2/notifications/read-all`

---

## 3. Admin APIs (`ROLE_ADMIN`)

### 3.1 Quản lý & xử lý khiếu nại thanh toán
- `GET /api/admin/payment-reports?status=OPEN&hotelId=1`
- `GET /api/admin/payment-reports/{id}` (kèm thông tin đơn, khách hàng và ghi chú xử lý)
- `POST /api/admin/payment-reports/{id}/notes` (`{ "note": "..." }`)
- `POST /api/admin/payment-reports/{id}/in-progress`
- `POST /api/admin/payment-reports/{id}/resolve`
  ```json
  {
    "resolution": "CONFIRM_BOOKING",
    "conclusion": "Đã đối soát sao kê ngân hàng, xác nhận khách đã chuyển khoản thành công."
  }
  ```
  - `resolution`: `CONFIRM_BOOKING` hoặc `CANCEL_AND_REFUND`.
  - Thông báo kết quả cho cả Customer và Partner.

### 3.2 Thông báo Admin
- `GET /api/admin/notifications?unreadOnly=false`
- `GET /api/admin/notifications/unread-count`
- `POST /api/admin/notifications/{id}/read`
- `POST /api/admin/notifications/read-all`
