# Hợp đồng API cổng Partner (frontend ↔ Spring backend)

Frontend Partner đã gọi sẵn các endpoint dưới đây. Hiện chạy bằng dữ liệu mock vì backend chưa có controller.
Khi backend xong, đặt `VITE_PARTNER_USE_MOCK=false` trong `frontend/.env` là frontend chuyển sang gọi API thật.

## Quy ước chung

- **Base URL:** `VITE_API_BASE_URL`, mặc định `http://localhost:8080/api`.
- **Xác thực:** JWT qua header `Authorization: Bearer <jwt>`, do `apiClient` tự gắn.
- **Phân quyền:** mọi endpoint `/api/partner/**` cần role `PARTNER` hoặc `PARTNER_STAFF`. Backend chỉ trả dữ liệu thuộc `partner_profile` của user trong JWT; khách sạn không thuộc đối tác thì trả **404**.
- **Response:** trả DTO trực tiếp, không bọc `{ success, data }`.
- **Lỗi:** frontend đã xử lý cả 3 dạng mà backend đang dùng:
  - `{ message }`
  - `{ status, error, fields }` (lỗi validation)
  - `{ status, error, message }` (lỗi từ JwtTokenValidator)
- **Kiểu dữ liệu:** tên trường giữ nguyên như entity Java (xem `src/modules/partner/types/backend.types.ts`).
  - `BigDecimal` → number
  - `LocalTime` → `"HH:mm"` hoặc `"HH:mm:ss"`
  - Enum giữ nguyên tên, ví dụ `APPROVED`, `AVAILABLE`.

## Đăng nhập (đã có)

`POST /api/auth/login` trả `AuthResponse`. Với role PARTNER cần có `approvalStatus`, và backend hiện đã trả trường này.
- Đối tác `PENDING` / `REJECTED` / `SUSPENDED` vẫn được đăng nhập.
- Frontend tự đưa nhóm này về trang Theo dõi hồ sơ và chặn trang quản trị.

## Hồ sơ đối tác (P20 / P21)

| Method | Path | Auth | Request | Response |
|---|---|---|---|---|
| POST | `/api/partner/applications` | public | `multipart/form-data`: part `application` (JSON `OnboardingForm`, có `password`) + file `documents[ID_FRONT]`, `documents[ID_BACK]`, `documents[BUSINESS_LICENSE]`, `documents[FIRE_SAFETY]` (PDF/JPG/PNG ≤ 15MB) | `PartnerApplication` |
| GET | `/api/partner/applications/me` | PARTNER (kể cả chưa duyệt) | – | `PartnerApplication`, hoặc 404 nếu chưa có |

**Xử lý phía backend khi nhận hồ sơ:**
- Tạo `User` (role `PARTNER`) và `PartnerProfile` (`approvalStatus = PENDING`).
- Lưu file, ghi URL vào `partner_documents`.
- Email đã tồn tại thì trả **400**, `message` có chữ "email". Frontend sẽ đưa người dùng về đúng ô email.

`PartnerApplication` gồm:
- thông tin hồ sơ: `code`, `representativeName`, `email`, `propertyName`, `hotelCategory`, `totalRooms`;
- `documents[]` (`category`, `fileName`, `size`, `mimeType`);
- mốc thời gian: `submittedAt`, `slaDueAt`;
- trạng thái: `status` (PartnerApprovalStatus), `rejectReason`;
- `formSnapshot`: dữ liệu form, không gồm mật khẩu.

## Khách sạn (màn Thông tin Khách sạn)

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/hotels` | – | `HotelSummaryDto[]` (`id`, `name`, `slug`, `starRating`, `destinationName`, `approvalStatus`, `active`) |
| GET | `/api/partner/hotels/{id}` | – | `HotelDto` (kèm `amenityIds[]`, `images[]`) |
| PUT | `/api/partner/hotels/{id}` | `HotelUpdateRequest` (`name`, `destinationId`, `address`, `latitude`, `longitude`, `starRating`, `description`, `checkInTime`, `checkOutTime`, `distanceToCenterKm`) | `HotelDto` |
| PUT | `/api/partner/hotels/{id}/amenities` | `{ amenityIds: number[] }` | `HotelDto` |
| PUT | `/api/partner/hotels/{id}/images` | `HotelImageRequest[]` (`url`, `caption`, `primary`, `sortOrder`), thay toàn bộ danh sách | `HotelDto` |
| GET | `/api/partner/hotels/{id}/policy` | – | `HotelPolicyDto` |
| PUT | `/api/partner/hotels/{id}/policy` | `HotelPolicyDto` | `HotelPolicyDto` |
| GET | `/api/destinations` | public | `DestinationDto[]` |
| GET | `/api/amenities?scope=HOTEL\|ROOM` | – | `AmenityDto[]` |

Gợi ý: đối tác sửa thông tin hiển thị thì có thể chuyển `approvalStatus` về `PENDING` để admin duyệt lại. Frontend đã có banner cho trạng thái này.

## Hạng phòng & phòng (màn Loại phòng & Phòng)

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/hotels/{hotelId}/room-types` | – | `RoomTypeDto[]` |
| POST | `/api/partner/hotels/{hotelId}/room-types` | `RoomTypeRequest` (các trường của `RoomTypeDto` trừ `id`, `hotelId`, `images`; thêm `imageUrls: string[]`) | `RoomTypeDto` |
| PUT | `/api/partner/room-types/{id}` | `RoomTypeRequest` | `RoomTypeDto` |
| PATCH | `/api/partner/room-types/{id}/active` | `{ active: boolean }` | `RoomTypeDto` |
| DELETE | `/api/partner/room-types/{id}` | – | 204; xóa kèm các phòng thuộc hạng |
| GET | `/api/partner/hotels/{hotelId}/rooms` | – | `RoomDto[]`, toàn bộ phòng của khách sạn (dùng cho thống kê) |
| GET | `/api/partner/room-types/{id}/rooms` | – | `RoomDto[]` |
| POST | `/api/partner/room-types/{id}/rooms` | `RoomRequest` (`roomNumber`, `floor`, `status`) | `RoomDto`; **400** nếu trùng số phòng (ràng buộc `uq_room_type_number`) |
| PUT | `/api/partner/rooms/{id}` | `RoomRequest` | `RoomDto` |
| DELETE | `/api/partner/rooms/{id}` | – | 204 |

## Giá & tồn kho theo ngày (màn Cấu hình giá phòng, Tồn kho & Đóng/Mở bán)

Dùng bảng `inventory_room_inventories` (entity `RoomInventory`), mỗi dòng là 1 hạng phòng × 1 đêm.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/hotels/{hotelId}/inventory?from=yyyy-MM-dd&to=yyyy-MM-dd` | – | `RoomInventoryDto[]`, đủ mọi hạng phòng × mọi ngày trong khoảng (tối đa 366 ngày) |
| PATCH | `/api/partner/inventory/{id}` | `InventoryUpdateRequest` (`price?`, `availableRooms?`, `closed?`, `version`) | `RoomInventoryDto` |
| POST | `/api/partner/hotels/{hotelId}/inventory/bulk` | `InventoryBulkRequest` | `{ updatedCount }` |

**`RoomInventoryDto`:**
- các trường của entity: `id`, `roomTypeId`, `date`, `totalRooms`, `availableRooms`, `heldRooms`, `price` (null = dùng `basePrice` của hạng phòng), `closed`, `version`;
- thêm `effectivePrice = price ?? roomType.basePrice` để frontend hiển thị.
- **Ngày chưa có dòng trong DB:** backend trả dòng mặc định (`totalRooms = availableRooms = roomType.totalRooms`, `price = null`, `closed = false`), hoặc tạo sẵn khi tạo hạng phòng. Frontend cần đủ ô để vẽ lịch.

**Khóa lạc quan:** PATCH gửi kèm `version` đang hiển thị. Lệch với DB (`@Version`) thì trả **409**; frontend báo "Dữ liệu vừa được cập nhật bởi người khác" và tải lại.

**`InventoryBulkRequest`:**
- phạm vi: `roomTypeIds[]`, `from`, `to`, `weekdays[]` (1 = Thứ Hai … 7 = Chủ nhật, ISO-8601);
- `price?: { mode, value }`:
  - `SET`: đặt giá = value;
  - `PERCENT`: giá hiện tại × (1 + value/100), làm tròn 1.000 ₫, value từ −90 đến 300;
  - `AMOUNT`: giá hiện tại + value;
  - `RESET`: `price = null`.
- `allotment?: { mode, value }`: `SET` đặt `availableRooms = min(value, totalRooms)`; `REDUCE` bớt value phòng (không âm).
- `closed?: boolean`: khóa / mở bán.
- Bỏ qua ngày đã qua và các thứ không chọn. Làm trong 1 transaction: một ô vi phạm thì trả 400, không ô nào bị đổi.

**Ràng buộc (frontend đã kiểm tra, backend nên kiểm tra lại):**
- giá ≥ 50.000 ₫;
- `0 ≤ availableRooms ≤ totalRooms`;
- không sửa ngày đã qua;
- khoảng ngày ≤ 366.

## Nhân viên & phân quyền (màn Nhân viên & Phân quyền)

Chỉ role `PARTNER` (chủ cơ sở) được gọi; `PARTNER_STAFF` nhận **403**. Mọi thao tác lọc theo `partner_profile` của JWT.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/staff` | – | `PartnerStaffDto[]` |
| GET | `/api/partner/staff/{id}` | – | `PartnerStaffDto` |
| POST | `/api/partner/staff` | `StaffRequest` (`fullName`, `email`, `phone`, `position`, `hotelId`, `permissions?`) | `PartnerStaffDto`; **400** nếu email đã tồn tại (message có chữ "email") |
| PUT | `/api/partner/staff/{id}` | `StaffRequest` (bỏ qua `email`) | `PartnerStaffDto` |
| PATCH | `/api/partner/staff/{id}/status` | `{ status: "ACTIVE" \| "LOCKED" }` | `PartnerStaffDto` |
| POST | `/api/partner/staff/{id}/invite` | – | 204; gửi lại email mời (chỉ khi `PENDING_VERIFICATION`) |
| DELETE | `/api/partner/staff/{id}` | – | 204 |
| PUT | `/api/partner/staff/{id}/permissions` | `{ permissions: PartnerPermission[] }` | `PartnerStaffDto` |

**`PartnerStaffDto`:** `id`, `userId`, `fullName`, `email`, `phone` (lấy từ `User`), `position`, `hotelId` (null = mọi cơ sở), `status` (`UserStatus` của User), `lastLoginAt`, `permissions[]`.

**Luồng mời nhân viên (POST):**
- Tạo `User` role `PARTNER_STAFF`, `status = PENDING_VERIFICATION`, chưa có mật khẩu.
- Tạo `PartnerStaff` gắn `partnerProfile` của chủ cơ sở.
- Gửi email có link đặt mật khẩu; nhân viên đặt xong thì chuyển `ACTIVE`.
- Frontend không gửi mật khẩu. Không tạo được trạng thái `ACTIVE` trực tiếp từ `PENDING_VERIFICATION`.

**Đề xuất bổ sung ở backend:**
- `position`: lưu giá trị enum `FRONT_DESK` / `DUTY_MANAGER` / `ACCOUNTANT` / `HOUSEKEEPING`.
- Enum `PartnerPermission` (16 giá trị, xem `backend.types.ts`) và bảng `partner_staff_permissions(staff_id, permission)` (`@ElementCollection`).
- Quyền chỉ dành cho một số vai trò, backend từ chối (400) nếu gửi sai:
  - `BOOKING_CANCEL_NOSHOW`: chỉ Quản lý ca;
  - `FINANCE_REPORT_VIEW`: Kế toán, Quản lý ca;
  - `FINANCE_INVOICE`: chỉ Kế toán;
  - `FINANCE_PAYOUT`: không cấp cho nhân viên (chỉ chủ cơ sở).
- Đổi vai trò (PUT) thì tự gỡ các quyền không còn hợp lệ.
- Cần thêm `GET /api/partner/me` trả role + `permissions` của người đang đăng nhập để ẩn menu theo quyền (frontend chưa làm phần này).
- `lastLoginAt`: cập nhật ở `/api/auth/login` (User chưa có cột này).

## Đặt phòng, Hủy & No-show (màn Quản lý Đặt phòng, Chi tiết đơn, Hủy & No-Show)

Backend mới có enum `BookingStatus`, `PaymentMethod`, `PaymentStatus`, `RefundStatus`. Frontend đề xuất DTO trong `backend.types.ts`: `BookingSummaryDto`, `BookingDto`, `SurchargeDto`, `CancellationDto`, `BookingEventDto`, `BookingStatsDto`, `BookingActionQueueDto`, `PageDto`.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/hotels/{hotelId}/bookings?status=&quick=&q=&roomTypeId=&channel=&from=&to=&page=&size=` | – | `PageDto<BookingSummaryDto>` |
| GET | `/api/partner/hotels/{hotelId}/bookings/stats` | – | `BookingStatsDto` |
| GET | `/api/partner/hotels/{hotelId}/bookings/action-queue` | – | `BookingActionQueueDto` |
| GET | `/api/partner/bookings/{id}` | – | `BookingDto` |
| POST | `/api/partner/bookings/{id}/check-in` | `{ roomId }` | `BookingDto` |
| POST | `/api/partner/bookings/{id}/check-out` | `{ collectedAmount }` | `BookingDto` |
| POST | `/api/partner/bookings/{id}/surcharges` | `{ type, description, amount }` | `BookingDto` |
| DELETE | `/api/partner/bookings/{id}/surcharges/{surchargeId}` | – | `BookingDto` |
| PUT | `/api/partner/bookings/{id}/special-request` | `{ reply }` | `BookingDto` |
| POST | `/api/partner/bookings/{id}/cancellation/approve` | `{ penaltyAmount, note }` | `BookingDto` |
| POST | `/api/partner/bookings/{id}/cancellation/reject` | `{ note }` | `BookingDto` |
| POST | `/api/partner/bookings/{id}/no-show` | `{ note }` | `BookingDto` |
| POST | `/api/partner/bookings/{id}/late-arrival` | `{ expectedArrival: "HH:mm" }` | `BookingDto` |

**Tham số lọc danh sách:**
- `quick`:
  - `ARRIVING_TODAY`: CONFIRMED và nhận phòng hôm nay;
  - `IN_HOUSE`: CHECKED_IN;
  - `DEPARTING_TODAY`: CHECKED_IN và trả phòng hôm nay;
  - `NEEDS_ACTION`: chờ duyệt hủy hoặc quá giờ nhận phòng.
- `from` / `to`: lọc đơn có thời gian lưu trú giao với khoảng này.
- `q`: tìm theo mã đơn, tên khách, SĐT.

**Chuyển trạng thái hợp lệ (vi phạm thì trả 400 kèm `message` tiếng Việt):**
- **Check-in:**
  - chỉ từ `CONFIRMED`, ngày nhận phòng ≤ hôm nay < ngày trả phòng, không có yêu cầu hủy đang chờ;
  - buồng phải cùng hạng phòng và đang `AVAILABLE`, sau đó chuyển sang `OCCUPIED`.
- **Check-out:**
  - chỉ từ `CHECKED_IN`;
  - `collectedAmount` = tổng đơn + phụ phí − đã thanh toán;
  - buồng chuyển sang `CLEANING`, đơn sang `COMPLETED`.
- **Phụ phí:** chỉ khi `CHECKED_IN`, số tiền từ 1.000 đến 50.000.000 ₫.
- **Duyệt hủy:**
  - chỉ khi có `cancellation.status = PENDING` và đơn chưa nhận phòng;
  - `0 ≤ penaltyAmount ≤ paidAmount`; hoàn tiền = đã thanh toán − phí phạt;
  - trả các đêm còn lại (từ hôm nay) về `inventory_room_inventories.availableRooms`.
- **Từ chối hủy:** `note` bắt buộc, tối thiểu 5 ký tự.
- **No-show:**
  - chỉ khi đơn `CONFIRMED` đã quá giờ nhận phòng: ngày đến đã qua, hoặc hôm nay và đã quá `expectedArrival` / `checkInUntil`;
  - trả các đêm còn lại về tồn kho.
- **Gia hạn giờ đến:** chỉ cho đơn nhận phòng hôm nay, giờ phải sau thời điểm hiện tại.

**Quy tắc phí hủy** (`utils/cancellationRules.ts`, backend nên áp cùng quy tắc):
- `refundable = false`: giữ toàn bộ số đã thanh toán.
- Hủy trước giờ nhận phòng ≥ `freeCancelBeforeHours` giờ: miễn phí.
- Hủy muộn hơn: phạt `cancellationFeePercent`% tiền đêm đầu. Phí thực thu không vượt quá số đã thanh toán.
- Đối tác được chỉnh phí trong khoảng 0…đã thanh toán, kèm ghi chú.

**Đề xuất bảng** (đặt tiền tố module theo `backend/docs/MODULES.md`):
- `booking_bookings`
- `booking_surcharges`
- `booking_cancellations`
- `booking_events` (nhật ký đơn)
- `payment_refunds` (dùng `RefundStatus`)

**Đề xuất sự kiện:** `BookingCheckedInEvent`, `BookingCheckedOutEvent`, `BookingCancelledEvent`, `BookingNoShowEvent`. Module inventory nghe các sự kiện này để cập nhật trạng thái buồng và tồn kho; module notification nghe để gửi email cho khách.

**Chưa làm ở frontend** (để đợt sau): tạo đơn tại quầy, xuất Excel, in phiếu, gửi tin nhắn cho khách, hóa đơn điện tử, đơn nhiều phòng (gán nhiều buồng khi check-in).

## Doanh thu, đối soát & rút tiền (màn Báo cáo Doanh thu, Dòng tiền & Rút tiền)

Backend mới có enum `PayoutStatus`. DTO đề xuất (`backend.types.ts`): `RevenueReportDto`, `RevenueTransactionDto`, `RevenueSeriesPoint`, `WalletSummaryDto`, `PayoutAccountDto`, `PayoutDto`, `PayoutRequest`.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/hotels/{hotelId}/revenue?from=&to=&roomTypeId=&paymentMethod=` | – | `RevenueReportDto` (KPI, chuỗi theo ngày/tuần/hạng phòng, danh sách giao dịch) |
| GET | `/api/partner/wallet` | – | `WalletSummaryDto` (tổng mọi khách sạn của đối tác) |
| GET | `/api/partner/payouts` | – | `PayoutDto[]` |
| POST | `/api/partner/payouts` | `{ amount, note }` | `PayoutDto` (`status = PENDING`) |
| POST | `/api/partner/payouts/{id}/cancel` | – | `PayoutDto`; chỉ khi `PENDING` (lưu `REJECTED`, `rejectReason = "Đối tác đã hủy lệnh."`) |

**Quy tắc ghi nhận doanh thu** (mock tính từ đơn đặt phòng, backend nên giữ cùng quy tắc để số khớp giữa các màn):
- Thời điểm ghi nhận:
  - `STAY`: khi trả phòng (`COMPLETED`), doanh thu = `totalAmount` (sau giảm giá);
  - `NO_SHOW`: khi ghi No-show, doanh thu = số đã thanh toán trước;
  - `CANCELLATION_FEE`: khi duyệt hủy có phí, doanh thu = `penaltyAmount`.
- Hoa hồng = `partner_profiles.commission_rate`% × doanh thu. Phụ phí khách sạn thu trực tiếp không tính hoa hồng.
- Đối tác thực nhận = doanh thu + phụ phí − hoa hồng.
- **ADR, RevPAR, công suất** tính trên lượt lưu trú hoàn tất trong kỳ:
  - ADR = doanh thu phòng / số đêm đã bán;
  - RevPAR = doanh thu phòng / (tổng phòng × số ngày đã qua trong kỳ);
  - công suất = số đêm đã bán / (tổng phòng × số ngày đã qua trong kỳ).
- `grossChangePct`: so sánh với kỳ liền trước có cùng số ngày.

**Đối soát & số dư:**
- Giao dịch đối soát xong sau **T+3** kể từ ngày ghi nhận.
- Mỗi giao dịch ảnh hưởng ví một khoản = phần MeGo thu hộ (thanh toán online) − hoa hồng. Đơn trả tại khách sạn cho ra số âm: khách sạn nợ hoa hồng, trừ vào số dư.
- Số dư khả dụng = tổng các khoản đã đối soát − các lệnh rút chưa bị từ chối.

**Ràng buộc lệnh rút:**
- Chỉ role `PARTNER`; `PARTNER_STAFF` nhận **403**. Quyền `FINANCE_PAYOUT` không cấp cho nhân viên.
- Tối thiểu 200.000 ₫, không vượt số dư khả dụng, tổng các lệnh trong ngày ≤ 500.000.000 ₫.
- Phải có tài khoản ngân hàng trong `partner_profiles`. Đổi tài khoản cần admin xác minh, nên không cho sửa ở màn này.
- Admin duyệt: `PENDING` → `APPROVED` (đang chuyển) → `PAID` (kèm `referenceCode` của ngân hàng), hoặc → `REJECTED` (kèm `rejectReason`).

**Đề xuất bảng:**
- `payment_payouts` (`partner_profile_id`, `amount`, `status`, `requested_at`, `processed_at`, `bank_*` chụp lại tại thời điểm tạo, `note`, `reference_code`, `reject_reason`);
- `payment_settlements` hoặc tính trực tiếp từ `booking_bookings`.

**Chưa làm:** xuất Excel/PDF kế toán, tải chứng từ UNC / hóa đơn, các kênh thanh toán Thẻ/MoMo (backend chỉ có VNPAY / chuyển khoản / trả tại khách sạn).

## Khuyến mãi & mã giảm giá (màn Khuyến mãi & Voucher)

Backend mới có enum `VoucherType` (`PERCENT` / `FIXED_AMOUNT`) và `VoucherScope` (`PLATFORM` / `PARTNER`). Mã của đối tác luôn là `PARTNER`. DTO đề xuất: `PromotionDto`, `PromotionRequest`, `PromotionStatsDto`.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/hotels/{hotelId}/promotions` | – | `PromotionDto[]` (kèm `status` tính sẵn) |
| GET | `/api/partner/hotels/{hotelId}/promotions/stats` | – | `PromotionStatsDto` |
| POST | `/api/partner/hotels/{hotelId}/promotions` | `PromotionRequest` | `PromotionDto` (`active = true`, `usedCount = 0`) |
| PUT | `/api/partner/promotions/{id}` | `PromotionRequest` | `PromotionDto` |
| PATCH | `/api/partner/promotions/{id}/active` | `{ active }` | `PromotionDto` |
| DELETE | `/api/partner/promotions/{id}` | – | 204; **400** nếu `usedCount > 0` (chỉ được tạm dừng) |

**`status`:** không lưu DB, backend tính khi trả DTO, theo thứ tự ưu tiên:
1. `EXPIRED`: `endDate` < hôm nay;
2. `EXHAUSTED`: `usedCount` ≥ `usageLimit`;
3. `PAUSED`: `active = false`;
4. `SCHEDULED`: `startDate` > hôm nay;
5. còn lại là `RUNNING`.

**Ràng buộc:** vi phạm thì trả 400. `message` nên nhắc tên trường để frontend đưa người dùng về đúng ô.
- `name`: 3–60 ký tự.
- `code`:
  - 4–20 ký tự, chỉ chữ in hoa và số;
  - không dùng tiền tố `MEGO` (dành cho mã của sàn);
  - không trùng mã khác trong cùng khách sạn;
  - không đổi được khi đã có lượt dùng.
- `value`: `PERCENT` từ 1 đến 90; `FIXED_AMOUNT` từ 10.000 đến 50.000.000 ₫.
- `maxDiscount`: chỉ dùng với `PERCENT`, tối thiểu 10.000 ₫.
- `minOrderAmount`: với `FIXED_AMOUNT` phải lớn hơn `value`.
- `minNights`: 1–30.
- Thời gian hiệu lực:
  - `startDate` ≤ `endDate`, `endDate` không ở quá khứ, tối đa 366 ngày;
  - `weekdays` có ít nhất 1 ngày (1 = T2 … 7 = CN).
- `roomTypeIds`: phải thuộc khách sạn; để rỗng nghĩa là áp dụng mọi hạng phòng.
- `usageLimit`: ≥ `usedCount`.

**Thống kê 30 ngày:** đếm các đơn có `booking.voucherCode` thuộc khách sạn và không bị hủy; `revenueWithCode` = tổng `totalAmount`, `discountGiven` = tổng `discountAmount` của các đơn đó.

**Đề xuất bảng:**
- `promotion_vouchers` (`hotel_id`, `scope`, `name`, `code`, `type`, `value`, `max_discount`, `min_nights`, `min_order_amount`, `start_date`, `end_date`, `usage_limit`, `used_count`, `active`), unique (`hotel_id`, `code`);
- `promotion_voucher_room_types`;
- `promotion_voucher_weekdays`.

## Đánh giá từ khách (màn Đánh giá từ khách)

Backend mới có enum `ReviewStatus` (`VISIBLE` / `HIDDEN` / `REPORTED`); `hotel_hotels` đã có `avg_rating`, `review_count`. DTO đề xuất: `ReviewDto`, `ReviewSummaryDto`, `ReviewPageDto`, `ReviewListQuery`.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/hotels/{hotelId}/reviews?filter=ALL\|UNREPLIED\|REPLIED\|WITH_PHOTOS\|NEGATIVE&rating=&roomTypeId=&q=&sort=NEWEST\|OLDEST\|LOWEST\|HIGHEST` | – | `ReviewPageDto` (`summary` + `content`) |
| PUT | `/api/partner/reviews/{id}/reply` | `{ content }` (10–1.000 ký tự) | `ReviewDto`; tạo mới hoặc sửa phản hồi công khai |
| POST | `/api/partner/reviews/{id}/report` | `{ reason: SPAM\|OFFENSIVE\|NOT_A_GUEST\|WRONG_HOTEL\|OTHER, note }` (`note` ≥ 10 ký tự) | `ReviewDto` (`status = REPORTED`); **400** nếu đã báo cáo |

**`summary`:**
- `hotelAvgRating` / `hotelReviewCount` lấy từ `hotel_hotels` (toàn thời gian).
- Các chỉ số còn lại tính trên đánh giá **90 ngày gần đây**, cùng nguồn với danh sách: phân bố sao, điểm theo tiêu chí, số đã/chưa phản hồi, số quá hạn 48 giờ, thời gian phản hồi trung bình, số đếm cho từng tab.

**Quy tắc khác:**
- Đối tác **không** tự ẩn được đánh giá. Báo cáo chuyển trạng thái sang `REPORTED` để admin kiểm duyệt (màn Admin P44), sau đó admin chuyển `HIDDEN` hoặc trả về `VISIBLE`.
- Chỉ khách có đơn `COMPLETED` mới được viết đánh giá. `bookingId` là null khi đơn cũ đã lưu trữ.
- Khi có đánh giá mới hoặc khi admin ẩn đánh giá, backend cập nhật lại `avg_rating` và `review_count` của khách sạn.

**Đề xuất bảng:**
- `review_reviews` (`hotel_id`, `booking_id`, `room_type_id`, `user_id`, `rating`, 5 cột tiêu chí, `title`, `content`, `language`, `status`, `created_at`);
- `review_photos`;
- `review_replies` (1–1 với review);
- `review_reports`.

**Chưa làm:** dịch tự động đánh giá tiếng Anh, gợi ý trả lời bằng AI (frontend có sẵn 3 mẫu câu), xuất báo cáo CSAT.

## Trung tâm hỗ trợ (màn Trung tâm Hỗ trợ)

Backend chưa có module support. Đề xuất module `support` với các bảng:
- `support_tickets`
- `support_ticket_messages`
- `support_ticket_attachments`

DTO: `SupportTicketDto`, `TicketRequest`, `TicketMessageDto`, `TicketAttachmentDto`, `SupportContactDto`.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/support/contact` | – | `SupportContactDto` (hotline, email, chuyên viên phụ trách) |
| GET | `/api/partner/support/tickets` | – | `SupportTicketDto[]` của tài khoản đối tác (mới cập nhật trước) |
| POST | `/api/partner/support/tickets` | `multipart/form-data`: part `data` (JSON `TicketRequest`) + `files` | `SupportTicketDto` (`status = OPEN`) |
| POST | `/api/partner/support/tickets/{id}/messages` | `multipart/form-data`: `data` (`{ content, attachments }`) + `files` | `SupportTicketDto` |
| POST | `/api/partner/support/tickets/{id}/close` | – | `SupportTicketDto` (`CLOSED`) |
| POST | `/api/partner/support/tickets/{id}/reopen` | – | `SupportTicketDto` (`IN_PROGRESS`); chỉ trong 7 ngày sau khi đóng |

**Quy tắc:**
- `priority` quyết định hạn tiếp nhận (`slaDueAt`): `LOW` 24 giờ, `MEDIUM` 4 giờ, `HIGH` 1 giờ, `URGENT` 15 phút (trực 24/7).
- **Trạng thái:**
  - `OPEN`: chờ tiếp nhận;
  - `IN_PROGRESS`: MeGo đang xử lý;
  - `ANSWERED`: MeGo đã trả lời, chờ đối tác xác nhận;
  - `CLOSED`: đã đóng.
  - Đối tác nhắn thêm khi đang ở `ANSWERED` thì ticket quay về `IN_PROGRESS`.
- **Ràng buộc nội dung:**
  - `subject`: 10–150 ký tự;
  - `description`: 20–3.000 ký tự;
  - `relatedBookingCodes`: dạng `MG-xxxxxx` và phải thuộc khách sạn của đối tác;
  - tệp đính kèm: tối đa 5 tệp, mỗi tệp ≤ 25 MB, định dạng png/jpg/pdf/json/log/txt.
- Nhân viên (`PARTNER_STAFF`) cũng được gửi ticket; ticket thuộc `partner_profile`.
- **Các trang khác mở sẵn form qua query:**
  - `?category=&subject=&booking=`;
  - đang dùng ở: đổi tài khoản nhận tiền (Dòng tiền), báo sự cố đơn (Chi tiết đơn), thêm cơ sở mới (ô chọn khách sạn).

## Thông báo (chuông trên topbar)

| Method | Path | Response |
|---|---|---|
| GET | `/api/partner/notifications?hotelId=` | `PartnerNotification[]` (`id`, `title`, `description`, `time`, `unread`, `to`) |

Mock tạo thông báo từ: đơn mới trong 3 ngày, yêu cầu hủy chờ duyệt, đơn quá giờ nhận phòng, đánh giá chưa phản hồi, ticket MeGo đã trả lời. Trạng thái đã đọc đang lưu ở localStorage theo `id`. Backend nên thêm bảng `notification_partner_notifications` (có `read_at`) cùng endpoint `POST /api/partner/notifications/read`.

## Tổng quan (Dashboard)

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/partner/dashboard?hotelId=&period=TODAY\|LAST_7_DAYS\|THIS_MONTH` | – | `PartnerDashboardData` (`src/modules/partner/types/partner.types.ts`) |
| POST | `/api/partner/sync` | – | `{ syncedAt }` |

**Mock tính từ cùng nguồn với các màn chi tiết**, để số trên Tổng quan khớp với từng màn:
- Doanh thu: từ báo cáo doanh thu.
- Công suất: đêm phòng có khách / tổng phòng mở bán.
- Lượt đặt, check-in/out hôm nay, "đơn gần nhất": từ đơn đặt phòng.
- Việc cần xử lý: số yêu cầu hủy, đơn quá giờ, khách đến hôm nay, đánh giá quá hạn; mỗi mục có `to` để mở đúng trang.
- `roomStatus`: từ `inventory_rooms.status`.

`RecentBooking` có thêm `id` để mở chi tiết đơn, `UrgentTask` có thêm `to`.

## Lưu ý về dữ liệu seed hiện tại (`ChatDataSeeder`)

- **`partner_profile_id` của 8 khách sạn đang gán cứng 1/2/3.** Hệ quả: tài khoản PENDING sở hữu 3 khách sạn APPROVED, còn Grand Sunrise không thuộc `partner@sunrise-danang.vn`.
  - Mock frontend phân lại theo đúng ý đồ: `partner@sunrise-danang.vn` sở hữu khách sạn 1–3, `partner@mego.vn` sở hữu khách sạn 4–8.
- **Mỗi lần khởi động, seeder ghi đè `approval_status`**, nên trạng thái admin duyệt sẽ mất khi restart.
- **Cột `description` của hạng phòng đang chứa `frontendRoomId|imageUrl`**, nên chuyển ảnh sang bảng `inventory_room_type_images`.
- **Tên "Khu nghỉ dưỡng Лаvender Đà Lạt" có chữ Kirin** (Л, а).
- **Seeder chưa tạo phòng vật lý** (`inventory_rooms`) nên mock frontend tự sinh.
- **Seeder chưa sinh `inventory_room_inventories` và `partner_staffs`.** Mock frontend tự sinh tồn kho theo ngày (chỉ lưu ô bị sửa) và 8 nhân viên mẫu (6 của `partner@sunrise-danang.vn`, 2 của `partner@mego.vn`).
- **Seeder chưa có đơn đặt phòng.** Mock frontend tự sinh khoảng 46 đơn mỗi khách sạn, tính tương đối với hôm nay, ở lần đầu mở màn Đặt phòng.
