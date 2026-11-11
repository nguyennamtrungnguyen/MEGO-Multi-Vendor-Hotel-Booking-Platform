# TRACKING SERVICE: THU THẬP HÀNH VI NGƯỜI DÙNG & MONGODB

> **Tài liệu thuộc:** Thư mục `docs/02-services-and-database`  
> **Source code:** `tracking-service/`  
> **Kiến trúc:** Layered Architecture (Kiến trúc phân tầng)  
> **Cơ sở dữ liệu:** MongoDB 7.0 (`mego_tracking`)

---

## 1. Mục đích của `tracking-service`

Trong một sàn thương mại điện tử du lịch, dữ liệu về hành vi người dùng (User Clickstream & Event Tracking) có khối lượng rất lớn và biến đổi liên tục:
* Khách xem trang chủ (`PAGE_VIEW`).
* Khách bấm vào xem chi tiết một khách sạn (`VIEW_HOTEL`).
* Khách bấm vào xem chi tiết một hạng phòng (`VIEW_ROOM`).
* Khách thực hiện tìm kiếm từ khóa (`SEARCH`).
* Khách thêm khách sạn vào mục yêu thích (`ADD_WISHLIST`).
* Khách hoàn tất đặt phòng (`BOOKING_CONFIRMED`).

`tracking-service` được thiết kế để:
1. **Tiếp nhận luồng sự kiện tốc độ cao** từ Frontend dưới dạng Batch (lô) để giảm thiểu số lượng HTTP request.
2. **Lưu trữ linh hoạt không cần cấu trúc cứng** trên cơ sở dữ liệu tài liệu **MongoDB**.
3. **Phân tích và tính toán độ hot của khách sạn (Popularity Score)** để đưa lên bảng xếp hạng trang chủ và cung cấp báo cáo cho Quản trị viên.

---

## 2. Kiến trúc Phân tầng (Layered Architecture)

Mã nguồn của `tracking-service` được tổ chức rõ ràng theo chuẩn:

```text
com.mego.tracking/
├── controller/          # Tầng Presentation
│   ├── TrackingEventController.java       # POST /api/tracking/events (Tiếp nhận sự kiện)
│   └── TrackingAnalyticsController.java   # GET /api/tracking/analytics/** (Báo cáo thống kê)
│
├── service/             # Tầng Business Logic
│   ├── UserActivityService.java           # Validate payload, kiểm tra idempotent, ghi nhận batch
│   ├── TrackingAnalyticsService.java      # Tổng hợp dữ liệu, thuật toán tính điểm độ hot khách sạn
│   ├── BookingTrackingService.java        # Xử lý sự kiện liên quan đến đơn hàng
│   ├── HotelTrackingService.java          # Xử lý sự kiện xem khách sạn
│   ├── PageTrackingService.java           # Xử lý sự kiện xem trang
│   └── SearchTrackingService.java         # Xử lý sự kiện tìm kiếm
│
├── repository/          # Tầng Data Access
│   └── TrackingEventRepository.java       # Spring Data MongoDB Repository
│
├── document/            # Tầng Model Document
│   ├── TrackingEventDocument.java         # Ánh xạ collection MongoDB: tracking_events
│   └── EventType.java                     # Enum danh mục sự kiện chuẩn hóa
│
├── dto/                 # Tầng Data Transfer Objects
│   ├── TrackingEventIngestRequest.java    # DTO nhận sự kiện từ Frontend
│   ├── TrackingEventItemRequest.java      # Chi tiết từng sự kiện trong batch
│   ├── TrackingEventResponse.java         # DTO phản hồi kết quả tiếp nhận
│   ├── PopularHotelStatDto.java           # DTO trả về khách sạn thịnh hành
│   ├── TrackingOverviewDto.java           # DTO tổng quan số liệu phân tích
│   └── RecentHotelViewDto.java            # DTO danh sách khách sạn đã xem gần đây
│
├── consumer/            # Tầng Message Consumer
│   └── BookingEventConsumer.java          # Lắng nghe sự kiện BOOKING_CONFIRMED từ RabbitMQ
│
└── config/              # Tầng Cấu hình
    ├── BookingRabbitMqConfig.java         # Cấu hình hàng đợi RabbitMQ & DLQ
    ├── TrackingExceptionHandler.java      # Xử lý lỗi tập trung (@RestControllerAdvice)
    └── RequestCorrelationFilter.java      # Chuyển tiếp X-Request-Id
```

---

## 3. Cấu trúc Tài liệu MongoDB (`TrackingEventDocument`)

Collection chính: **`tracking_events`**

```json
{
  "_id": "6aed9e4b81b8ecfaba6f81c1",
  "eventId": "68730b49-43f5-41fd-a190-fabe6896470b",
  "eventType": "VIEW_HOTEL",
  "userId": 42,
  "anonymousId": "anon-3a23c830-f625-44e7-b516-10ee1fa14c61",
  "sessionId": "sess-c3804400-9dcf-4665-8945-40f45a7268e4",
  "hotelId": 10,
  "source": "WEB",
  "timestamp": "2026-11-11T07:15:30.120Z",
  "payload": {
    "hotelName": "Furama Resort Danang",
    "city": "Đà Nẵng",
    "referrer": "/search?destination=Danang",
    "durationSeconds": 45
  }
}
```

### Các chỉ mục (Indexes) quan trọng:
* `idx_eventId`: Độc nhất (Unique) $\rightarrow$ Đảm bảo tính Idempotent khi nhận trùng sự kiện.
* `idx_userId_timestamp`: Tìm kiếm lịch sử xem của người dùng đã đăng nhập.
* `idx_anonymousId_timestamp`: Tìm kiếm lịch sử xem của khách vãng lai.
* `idx_hotelId_eventType`: Phục vụ tổng hợp số liệu phân tích khách sạn.
* `idx_timestamp`: Phục vụ truy vấn thống kê theo khoảng thời gian (7 ngày, 30 ngày).

---

## 4. Thuật toán Tính Điểm Độ Hot Khách sạn (Popularity Score)

Trong `TrackingAnalyticsService.java`, độ hot của khách sạn được tổng hợp tự động theo công thức có trọng số:

$$\text{Popularity Score} = (\text{Lượt xem KS} \times 1) + (\text{Lượt xem Hạng phòng} \times 2) + (\text{Lượt Đặt phòng Thành công} \times 5)$$

* **Trọng số 1 cho `VIEW_HOTEL`:** Đo lường mức độ quan tâm ban đầu.
* **Trọng số 2 cho `VIEW_ROOM`:** Thể hiện ý định mua hàng rõ ràng hơn (xem chi tiết giá và giường).
* **Trọng số 5 cho `BOOKING_CONFIRMED`:** Hành vi chuyển đổi mang lại giá trị cao nhất.

Kết quả được sắp xếp giảm dần và trả về cho API `GET /api/tracking/analytics/popular-hotels` để hiển thị mục *"Khách sạn được quan tâm nhiều nhất"* trên trang chủ MEGO.

