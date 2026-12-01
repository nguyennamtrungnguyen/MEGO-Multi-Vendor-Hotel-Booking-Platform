# CORE BUSINESS SERVICE: KIẾN TRÚC SPRING MODULITH & NGHIỆP VỤ LÕI

> **Tài liệu thuộc:** Thư mục `docs/02-services-and-database`  
> **Source code:** `core-business-service/`  
> **Cơ sở dữ liệu:** MariaDB 11.7 (`mego_hotel_system`)

---

## 1. Giới thiệu & Triết lý Kiến trúc Spring Modulith

`core-business-service` được xây dựng bằng **Java 21**, **Spring Boot 4.1.1** và áp dụng kiến trúc **Spring Modulith**.

### Tại sao lại dùng Spring Modulith cho Core?
Thay vì chia nhỏ core thành hàng chục microservices con gây quá tải mạng và khó đảm bảo giao dịch ACID giữa các bảng quan hệ phức tạp, Spring Modulith cho phép:
* Phân chia hệ thống thành **12 Domain Modules độc lập** trong cùng một runtime.
* Ranh giới package rõ ràng: mỗi module chỉ giao tiếp với module khác thông qua Service API công khai, ngăn chặn việc phụ thuộc vòng (circular dependencies).
* Đảm bảo tính toàn vẹn dữ liệu giao dịch (ACID transactions) của việc giữ phòng, thanh toán, áp mã giảm giá trong cùng một cơ sở dữ liệu MariaDB.

---

## 2. Danh mục 12 Domain Modules trong Core

Mỗi package trong `com.mego.backend` đại diện cho một ranh giới nghiệp vụ (Bounded Context):

```mermaid
graph TD
    subgraph CoreBusinessModules["12 Modules Nghiệp Vụ Trong Core Business Service"]
        Auth["auth: Xác thực, Đăng nhập/Đăng ký, OTP email, Đổi mật khẩu"]
        Hotel["hotel: Danh mục khách sạn, Điểm đến, Tiện ích, Chính sách"]
        Inventory["inventory: Hạng phòng, Tồn kho theo ngày, Khóa phòng"]
        Booking["booking: Quy trình đặt phòng, Tính toán giá, Hủy phòng"]
        Partner["partner: Hồ sơ đối tác, Đăng ký duyệt, Nhân viên chi nhánh"]
        Payment["payment: Thanh toán, Lịch sử giao dịch, Yêu cầu rút tiền payout"]
        Promotion["promotion: Quản lý Voucher, Hạng thẻ thành viên, Chiết khấu"]
        Review["review: Đánh giá sau lưu trú, Phản hồi của đối tác"]
        Customer["customer: Hồ sơ khách, Điểm thưởng, Danh sách yêu thích"]
        Notification["notification: Thông báo in-app, Lịch sử thông báo"]
        Admin["admin: Phân quyền quản trị, Nhật ký kiểm toán audit logs"]
        Shared["shared: Lưu trữ file upload, CoreDataSeeder, Outbox Publisher"]
    end
```

### Chi tiết nhiệm vụ từng module:

| Tên Module | Trách nhiệm chính | Các Entity cốt lõi |
| :--- | :--- | :--- |
| **`auth`** | Đăng ký, đăng nhập JWT, gửi OTP xác thực email qua Mailpit/Gmail, quên mật khẩu. | `User`, `EmailOtpCode`, `PasswordResetToken` |
| **`hotel`** | Thông tin khách sạn, vị trí địa lý, danh mục tiện ích, chính sách nhận/trả phòng. | `Hotel`, `Destination`, `Amenity`, `HotelImage`, `HotelPolicy` |
| **`inventory`** | Hạng phòng (RoomType), tồn kho phòng theo từng ngày, trạng thái phòng thực tế. | `RoomType`, `Room`, `RoomInventory`, `RoomTypeImage` |
| **`booking`** | Vòng đời đơn đặt phòng: khởi tạo, giữ phòng tạm thời, xác nhận, phụ phí, hủy phòng. | `Booking`, `BookingEvent`, `BookingSurcharge` |
| **`partner`** | Tiếp nhận hồ sơ đối tác lưu trú, giấy phép kinh doanh, tài khoản ngân hàng, duyệt/từ chối. | `PartnerProfile`, `PartnerDocument`, `PartnerStaff` |
| **`payment`** | Bản ghi thanh toán, tiền cọc, giải ngân cho khách sạn sau khi khách hoàn thành lưu trú. | `PayoutRequest`, `Transaction` |
| **`promotion`** | Mã giảm giá theo ngày trong tuần, theo hạng phòng, hạng thành viên (Silver, Gold, Platinum). | `Voucher`, `MemberTier`, `VoucherRoomType` |
| **`review`** | Đánh giá xếp hạng sao, nhận xét trải nghiệm kèm hình ảnh của khách hàng. | `Review`, `ReviewPhoto` |
| **`customer`** | Quản lý thông tin khách, điểm tích lũy thành viên, khách sạn yêu thích (Wishlist). | `CustomerProfile`, `PointHistory`, `Wishlist` |
| **`notification`**| Gửi thông báo hệ thống, thông báo biến động số dư và trạng thái phòng. | `Notification`, `NotificationRecipient` |
| **`admin`** | Quản trị viên quản lý vai trò, danh mục toàn sàn, nhật ký kiểm toán hành động (Audit Log). | `AdminUser`, `AdminAuditLog`, `RolePermission` |
| **`shared`** | Chứa logic nền tảng: Xử lý upload ảnh vào thư mục volume, Outbox Scheduler, Seed data. | `OutboxEvent`, `FileStorageService` |

---

## 3. Quy trình Nghiệp vụ Cốt lõi: Đặt phòng & Giữ phòng (Hold-and-Book Flow)

Quy trình đặt phòng được thiết kế để **ngăn chặn tuyệt đối tình trạng Overbooking (Bán vượt quá số phòng thực tế)**:

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Khách hàng
    participant BookingSvc as BookingService
    participant InvSvc as InventoryService
    participant PromoSvc as PromotionService
    participant DB as MariaDB
    participant Outbox as outbox_events

    Customer->>BookingSvc: Yêu cầu đặt phòng (HotelId, RoomTypeId, CheckIn, CheckOut, VoucherCode)
    
    activate BookingSvc
    BookingSvc->>InvSvc: Kiểm tra tồn kho phòng cho từng ngày lưu trú
    InvSvc->>DB: SELECT available_rooms FROM inventory_room_inventories FOR UPDATE
    
    alt Không đủ phòng trống trong khoảng thời gian
        InvSvc-->>BookingSvc: Ném lỗi: Hết phòng trống
        BookingSvc-->>Customer: Báo lỗi "Hạng phòng đã hết trong khoảng ngày này"
    else Đủ phòng trống
        InvSvc->>DB: Giảm số phòng khả dụng, tạo bản ghi giữ phòng tạm thời (Hold 15 phút)
        
        BookingSvc->>PromoSvc: Xác thực điều kiện áp dụng Voucher (nếu có)
        PromoSvc-->>BookingSvc: Trả về số tiền giảm giá hợp lệ
        
        BookingSvc->>DB: INSERT INTO booking_bookings (Status: PENDING_PAYMENT)
        BookingSvc->>Outbox: INSERT outbox_events (BOOKING_CREATED)
        BookingSvc-->>Customer: Trả về thông tin đơn hàng & Hạn thanh toán
    end
    deactivate BookingSvc
```

---

## 4. Dữ liệu Mẫu Tự động (CoreDataSeeder)

Khi `core-business-service` khởi động, `CoreDataSeeder.java` tự động kiểm tra và khởi tạo dữ liệu mẫu nếu cơ sở dữ liệu đang trống:
* **Hạng thành viên:** Đồng (Bronze), Bạc (Silver), Vàng (Gold), Bạch Kim (Platinum).
* **Tiện ích khách sạn:** Wifi miễn phí, Hồ bơi vô cực, Bãi đậu xe, Ăn sáng buffet, Spa cao cấp, Đưa đón sân bay...
* **Điểm đến du lịch:** Đà Nẵng, Phú Quốc, Nha Trang, Đà Lạt, Vũng Tàu, Hà Nội, TP. Hồ Chí Minh...
* **Khách sạn & Phòng mẫu:** 8 khách sạn nghỉ dưỡng cao cấp với đầy đủ hạng phòng, giá niêm yết, chính sách nhận/trả phòng.
* **Tài khoản kiểm thử có sẵn:** Có đủ tài khoản Admin, Partner và Customer để kiểm tra ngay sau khi khởi động.

