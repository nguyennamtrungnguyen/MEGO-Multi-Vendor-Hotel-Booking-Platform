/**
 * Kiểu dữ liệu khớp entity / enum của Spring backend (module partner, hotel, inventory).
 * Tên trường giữ nguyên như entity Java để khi backend có controller chỉ cần trả DTO cùng tên.
 * BigDecimal → number, LocalTime → "HH:mm" hoặc "HH:mm:ss".
 */

import type { PartnerApprovalStatus } from "../../../services/auth.service";

/** PartnerApprovalStatus (partner) và ApprovalStatus (hotel) ở backend có cùng giá trị. */
export type ApprovalStatus = PartnerApprovalStatus;

export type AmenityScope = "HOTEL" | "ROOM";
export type RoomStatus = "AVAILABLE" | "OCCUPIED" | "MAINTENANCE" | "CLEANING";

/** partner_profiles */
export interface PartnerProfileDto {
  id: number;
  userId: number;
  businessName: string;
  taxCode: string | null;
  address: string | null;
  contactPhone: string | null;
  bankName: string | null;
  bankAccountNumber: string | null;
  bankAccountHolder: string | null;
  commissionRate: number;
  approvalStatus: ApprovalStatus;
  rejectReason: string | null;
  legalDocumentUrls: string[];
}

/** hotel_destinations */
export interface DestinationDto {
  id: number;
  name: string;
  slug: string;
  province: string | null;
  country: string | null;
}

/** hotel_catalog_amenities */
export interface AmenityDto {
  id: number;
  name: string;
  icon: string | null;
  scope: AmenityScope;
  category: string | null;
}

/** hotel_images */
export interface HotelImageDto {
  id: number;
  url: string;
  caption: string | null;
  primary: boolean;
  sortOrder: number;
}

/** Bản tóm tắt cho danh sách khách sạn của đối tác (ô chọn khách sạn). */
export interface HotelSummaryDto {
  id: number;
  name: string;
  slug: string;
  starRating: number;
  destinationName: string | null;
  approvalStatus: ApprovalStatus;
  active: boolean;
}

/** hotel_hotels */
export interface HotelDto {
  id: number;
  partnerProfileId: number;
  destinationId: number;
  name: string;
  slug: string;
  address: string | null;
  latitude: number | null;
  longitude: number | null;
  starRating: number;
  description: string | null;
  checkInTime: string | null;
  checkOutTime: string | null;
  distanceToCenterKm: number | null;
  approvalStatus: ApprovalStatus;
  rejectReason: string | null;
  active: boolean;
  avgRating: number | null;
  reviewCount: number;
  amenityIds: number[];
  images: HotelImageDto[];
}

/** PUT /api/partner/hotels/{id}: tab Thông tin chung */
export type HotelUpdateRequest = Pick<
  HotelDto,
  "name" | "destinationId" | "address" | "latitude" | "longitude" | "starRating" | "description" | "checkInTime" | "checkOutTime" | "distanceToCenterKm"
>;

/** PUT /api/partner/hotels/{id}/images */
export type HotelImageRequest = Omit<HotelImageDto, "id">;

/** hotel_policies */
export interface HotelPolicyDto {
  checkInFrom: string | null;
  checkInUntil: string | null;
  checkOutUntil: string | null;
  freeCancelBeforeHours: number | null;
  cancellationFeePercent: number | null;
  refundable: boolean;
  allowPayAtHotel: boolean;
  requireManualCancelApproval: boolean;
  childPolicy: string | null;
  petPolicy: string | null;
  otherRules: string | null;
}

/** inventory_room_type_images */
export interface RoomTypeImageDto {
  id: number;
  url: string;
  sortOrder: number;
}

/** inventory_room_types */
export interface RoomTypeDto {
  id: number;
  hotelId: number;
  name: string;
  description: string | null;
  areaM2: number | null;
  maxAdults: number;
  maxChildren: number;
  bedType: string | null;
  basePrice: number;
  totalRooms: number;
  active: boolean;
  amenityIds: number[];
  images: RoomTypeImageDto[];
}

/** POST /api/partner/hotels/{hotelId}/room-types, PUT /api/partner/room-types/{id} */
export type RoomTypeRequest = Omit<RoomTypeDto, "id" | "hotelId" | "images"> & { imageUrls: string[] };

/** inventory_rooms */
export interface RoomDto {
  id: number;
  roomTypeId: number;
  roomNumber: string;
  floor: number | null;
  status: RoomStatus;
}

/** GET /api/partner/hotels/{hotelId}/room-board : phòng vật lý kèm khách đang ở */
export interface RoomBoardItemDto {
  id: number;
  roomTypeId: number;
  roomTypeName: string | null;
  roomNumber: string;
  floor: number | null;
  status: RoomStatus;
  /** Đơn đang ở trong phòng; null nếu phòng không có khách */
  bookingId: number | null;
  bookingCode: string | null;
  guestName: string | null;
  checkIn: string | null;
  checkOut: string | null;
}

/** PUT /api/partner/payout-account */
export interface PayoutAccountRequest {
  bankName: string;
  bankAccountNumber: string;
  bankAccountHolder: string;
}

/** POST /api/partner/room-types/{id}/rooms, PUT /api/partner/rooms/{id} */
export type RoomRequest = Pick<RoomDto, "roomNumber" | "floor" | "status">;

// ─── Tồn kho & giá theo ngày (inventory_room_inventories) ───────────────────

export interface RoomInventoryDto {
  id: number;
  roomTypeId: number;
  /** yyyy-MM-dd */
  date: string;
  totalRooms: number;
  availableRooms: number;
  heldRooms: number;
  /** Giá riêng của ngày; null = dùng basePrice của hạng phòng */
  price: number | null;
  closed: boolean;
  /** @Version của entity: gửi kèm khi cập nhật để tránh ghi đè (409 nếu lệch) */
  version: number;
  /** Giá áp dụng thực tế = price ?? basePrice (backend tính sẵn cho tiện hiển thị) */
  effectivePrice: number;
}

/** PATCH /api/partner/inventory/{id} */
export interface InventoryUpdateRequest {
  price?: number | null;
  availableRooms?: number;
  closed?: boolean;
  version: number;
}

export type PriceAdjustMode = "SET" | "PERCENT" | "AMOUNT" | "RESET";
export type AllotmentMode = "SET" | "REDUCE";

/** POST /api/partner/hotels/{hotelId}/inventory/bulk */
export interface InventoryBulkRequest {
  roomTypeIds: number[];
  /** yyyy-MM-dd */
  from: string;
  to: string;
  /** 1 = Thứ Hai … 7 = Chủ nhật (ISO-8601) */
  weekdays: number[];
  price?: { mode: PriceAdjustMode; value: number };
  allotment?: { mode: AllotmentMode; value: number };
  closed?: boolean;
}

export interface InventoryBulkResult {
  updatedCount: number;
}

// ─── Nhân viên & phân quyền (partner_staffs) ─────────────────────────────────

/** Khớp enum UserStatus của backend */
export type UserStatus = "ACTIVE" | "LOCKED" | "PENDING_VERIFICATION";

/** Giá trị lưu vào cột partner_staffs.position */
export type StaffPosition = "FRONT_DESK" | "DUTY_MANAGER" | "ACCOUNTANT" | "HOUSEKEEPING";

/** Đề xuất enum PartnerPermission cho backend (bảng partner_staff_permissions) */
export type PartnerPermission =
  | "BOOKING_VIEW"
  | "BOOKING_CHECKIN_CHECKOUT"
  | "BOOKING_GUEST_NOTES"
  | "BOOKING_SURCHARGE"
  | "BOOKING_CANCEL_NOSHOW"
  | "RATE_VIEW"
  | "RATE_EDIT"
  | "INVENTORY_STOP_SELL"
  | "PROMOTION_MANAGE"
  | "FINANCE_REPORT_VIEW"
  | "FINANCE_PAYOUT"
  | "FINANCE_INVOICE"
  | "REVIEW_VIEW"
  | "REVIEW_REPLY"
  | "REVIEW_REPORT"
  | "HOTEL_INFO_EDIT";

export interface PartnerStaffDto {
  id: number;
  userId: number;
  fullName: string;
  email: string;
  phone: string | null;
  position: StaffPosition;
  /** null = được làm việc ở tất cả khách sạn của đối tác */
  hotelId: number | null;
  status: UserStatus;
  /** ISO datetime */
  lastLoginAt: string | null;
  permissions: PartnerPermission[];
}

/** POST /api/partner/staff, PUT /api/partner/staff/{id} (email không đổi khi sửa) */
export interface StaffRequest {
  fullName: string;
  email: string;
  phone: string | null;
  position: StaffPosition;
  hotelId: number | null;
  permissions?: PartnerPermission[];
}

// ─── Đặt phòng, hủy & No-show (module booking / payment) ─────────────────────
// Backend mới có enum; các DTO dưới đây là đề xuất (xem docs/partner-api-contract.md).

/** Khớp enum BookingStatus của backend */
export type BookingStatus = "PENDING_PAYMENT" | "CONFIRMED" | "CHECKED_IN" | "COMPLETED" | "CANCELLED" | "NO_SHOW";
/** Khớp enum PaymentMethod */
export type PaymentMethod = "VNPAY" | "BANK_TRANSFER" | "PAY_AT_HOTEL";
/** Khớp enum PaymentStatus */
export type PaymentStatus =
  | "PENDING"
  | "SUCCESS"
  | "PAID"
  | "FAILED"
  | "REFUNDED"
  | "PARTIALLY_REFUNDED"
  /** Khách sạn đã duyệt hủy, MeGo đang hoàn tiền cho khách */
  | "REFUNDING"
  /** Khách đã thanh toán, chờ khách sạn xác nhận đã nhận tiền */
  | "AWAITING_CONFIRMATION"
  /** Khách sạn từ chối xác nhận, khách cần gửi lại ảnh giao dịch */
  | "REJECTED";
/** Khớp enum RefundStatus */
export type RefundStatus = "PENDING" | "PROCESSED" | "REJECTED";

export type BookingChannel = "MEGO_APP" | "MEGO_WEB" | "WALK_IN";
export type MemberTierCode = "BRONZE" | "SILVER" | "GOLD" | "DIAMOND";
export type SurchargeType = "MINIBAR" | "LAUNDRY" | "LATE_CHECKOUT" | "EXTRA_BED" | "OTHER";
export type CancellationStatus = "PENDING" | "APPROVED" | "REJECTED";

/** Một dòng trong danh sách đơn */
export interface BookingSummaryDto {
  id: number;
  code: string;
  hotelId: number;
  roomTypeId: number;
  roomTypeName: string;
  roomCount: number;
  guestName: string;
  guestPhone: string;
  guestEmail: string;
  memberTier: MemberTierCode | null;
  adults: number;
  children: number;
  /** yyyy-MM-dd */
  checkIn: string;
  checkOut: string;
  nights: number;
  channel: BookingChannel;
  status: BookingStatus;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  totalAmount: number;
  paidAmount: number;
  hasPendingCancellation: boolean;
  /** Đơn CONFIRMED đã quá giờ nhận phòng mà khách chưa đến */
  overdueArrival: boolean;
  /** ISO datetime */
  createdAt: string;
}

export interface SurchargeDto {
  id: number;
  type: SurchargeType;
  description: string;
  amount: number;
  createdAt: string;
}

export interface CancellationDto {
  requestedAt: string;
  reason: string;
  status: CancellationStatus;
  penaltyAmount: number | null;
  refundAmount: number | null;
  refundStatus: RefundStatus | null;
  decidedAt: string | null;
  note: string | null;
}

export interface BookingEventDto {
  at: string;
  /** Ai thực hiện: "Hệ thống", "Khách hàng" hoặc email nhân viên */
  actor: string;
  message: string;
}

export interface BookingDto extends BookingSummaryDto {
  roomId: number | null;
  roomNumber: string | null;
  /** Tiền phòng trước giảm giá = tổng giá các đêm × số phòng */
  roomAmount: number;
  discountAmount: number;
  voucherCode: string | null;
  specialRequest: string | null;
  requestTags: string[];
  requestReply: string | null;
  surcharges: SurchargeDto[];
  cancellation: CancellationDto | null;
  checkedInAt: string | null;
  checkedOutAt: string | null;
  noShowAt: string | null;
  /** Giờ khách báo đến muộn (HH:mm) trong ngày nhận phòng */
  expectedArrival: string | null;
  history: BookingEventDto[];
  /** Ảnh giao dịch khách tải lên (null nếu chưa có), thời điểm tải và lý do khách sạn từ chối thanh toán */
  paymentProofUrl?: string | null;
  paymentProofAt?: string | null;
  paymentNote?: string | null;
}

export type BookingQuickFilter = "ARRIVING_TODAY" | "IN_HOUSE" | "DEPARTING_TODAY" | "NEEDS_ACTION";

export interface BookingListFilters {
  status?: BookingStatus;
  quick?: BookingQuickFilter;
  q?: string;
  roomTypeId?: number;
  channel?: BookingChannel;
  /** Lọc đơn có thời gian lưu trú giao với [from, to] */
  from?: string;
  to?: string;
}

export interface PageDto<T> {
  content: T[];
  totalElements: number;
  page: number;
  size: number;
}

export interface BookingStatsDto {
  byStatus: Record<BookingStatus, number>;
  total: number;
  arrivingToday: number;
  inHouse: number;
  /** Tổng phòng mở bán (để hiện "đang lưu trú x/y") */
  totalRooms: number;
  departingToday: number;
  pendingCancellations: number;
  /** Đơn khách đã thanh toán, chờ khách sạn xác nhận */
  awaitingPayments?: number;
  overdueArrivals: number;
  /** Số đơn đã xử lý hủy / No-show trong 7 ngày qua */
  resolvedLast7Days: number;
}

/** Hàng đợi cho màn Hủy & No-Show */
export interface BookingActionQueueDto {
  pendingCancellations: BookingDto[];
  awaitingPayments?: BookingDto[];
  overdueArrivals: BookingDto[];
  /** Đã duyệt / từ chối hủy hoặc ghi No-show trong 30 ngày */
  resolved: BookingDto[];
}

// ─── Doanh thu, đối soát & rút tiền (module payment) ─────────────────────────

/** Khớp enum PayoutStatus của backend */
export type PayoutStatus = "PENDING" | "APPROVED" | "PAID" | "REJECTED";

/** Loại doanh thu ghi nhận: lưu trú hoàn tất (ghi nhận khi trả phòng), No-show, phí hủy */
export type RevenueKind = "STAY" | "NO_SHOW" | "CANCELLATION_FEE";
/** Đối soát ngay khi khách trả phòng (T+0); REFUNDED = đơn đã hoàn trả hoàn toàn */
export type SettlementStatus = "PENDING" | "SETTLED";

export interface RevenueTransactionDto {
  bookingId: number;
  bookingCode: string;
  guestName: string;
  roomTypeId: number;
  roomTypeName: string;
  kind: RevenueKind;
  /** yyyy-MM-dd: ngày ghi nhận doanh thu */
  recognizedOn: string;
  nights: number;
  paymentMethod: PaymentMethod;
  /** Doanh thu tính hoa hồng (tiền phòng sau giảm giá / tiền No-show / phí hủy) */
  grossAmount: number;
  discountAmount: number;
  /** Phụ phí khách sạn thu trực tiếp, không tính hoa hồng */
  surchargeAmount: number;
  commissionAmount: number;
  /** Đối tác thực nhận = gross + phụ phí − hoa hồng */
  netAmount: number;
  /** Phần MeGo đã thu hộ (thanh toán online), sẽ chuyển cho đối tác sau khi trừ hoa hồng */
  collectedByMego: number;
  settlementStatus: SettlementStatus;
  /** Ngày đối soát xong (yyyy-MM-dd) */
  settlesOn: string;
}

export interface RevenueSeriesPoint {
  /** Nhãn trục: yyyy-MM-dd (ngày), yyyy-MM-dd đầu tuần, hoặc tên hạng phòng */
  key: string;
  label: string;
  grossAmount: number;
  commissionAmount: number;
  netAmount: number;
  bookings: number;
}

export interface RevenueReportDto {
  from: string;
  to: string;
  commissionRate: number;
  grossAmount: number;
  commissionAmount: number;
  netAmount: number;
  surchargeAmount: number;
  completedStays: number;
  /** Giá phòng bình quân / đêm đã bán */
  adr: number;
  /** Doanh thu phòng / đêm phòng sẵn có */
  revpar: number;
  /** Công suất % trên số đêm đã qua trong kỳ */
  occupancyPct: number;
  /** So sánh doanh thu gộp với kỳ liền trước cùng độ dài (%), null nếu kỳ trước = 0 */
  grossChangePct: number | null;
  byDay: RevenueSeriesPoint[];
  byWeek: RevenueSeriesPoint[];
  byRoomType: RevenueSeriesPoint[];
  transactions: RevenueTransactionDto[];
}

export interface RevenueReportFilters {
  from: string;
  to: string;
  roomTypeId?: number;
  paymentMethod?: PaymentMethod;
}

export interface PayoutDto {
  id: number;
  code: string;
  amount: number;
  status: PayoutStatus;
  requestedAt: string;
  processedAt: string | null;
  bankName: string;
  bankAccountMasked: string;
  accountHolder: string;
  note: string | null;
  referenceCode: string | null;
  rejectReason: string | null;
}

export interface PayoutAccountDto {
  bankName: string | null;
  bankAccountNumber: string | null;
  bankAccountHolder: string | null;
  commissionRate: number;
}

export interface WalletSummaryDto {
  /** Số dư MeGo sẽ chuyển (hoặc đã chuyển tự động) cho khách sạn = đối soát xong − các lệnh chi chưa bị từ chối */
  availableBalance: number;
  /** Chờ đối soát (hiện luôn 0: doanh thu ghi nhận khi khách trả phòng và đối soát ngay) */
  pendingBalance: number;
  /** Tiền MeGo đang giữ: đơn đã thanh toán, khách chưa trả phòng (đã trừ hoa hồng) */
  heldBalance: number;
  /** Lệnh đang chờ duyệt / đang chuyển */
  inProgressPayouts: number;
  paidThisMonth: number;
  minPayout: number;
  dailyLimit: number;
  /** Đã đặt lệnh hôm nay (không tính lệnh bị từ chối) */
  requestedToday: number;
  account: PayoutAccountDto;
}

export interface PayoutRequest {
  amount: number;
  note: string;
}

// ─── Khuyến mãi của đối tác (module promotion, VoucherScope.PARTNER) ─────────

/** Khớp enum VoucherType của backend */
export type VoucherType = "PERCENT" | "FIXED_AMOUNT";
/** Khớp enum VoucherScope của backend */
export type VoucherScope = "PLATFORM" | "PARTNER";
/** Trạng thái hiển thị, tính từ ngày hiệu lực + active + số lượt (không lưu DB) */
export type PromotionStatus = "SCHEDULED" | "RUNNING" | "PAUSED" | "EXPIRED" | "EXHAUSTED";

export interface PromotionDto {
  id: number;
  hotelId: number;
  scope: VoucherScope;
  name: string;
  code: string;
  type: VoucherType;
  /** % (1–90) hoặc số tiền VND */
  value: number;
  /** Chỉ với PERCENT: giảm tối đa (VND), null = không giới hạn */
  maxDiscount: number | null;
  minNights: number;
  /** Giá trị đơn tối thiểu (VND), null = không yêu cầu */
  minOrderAmount: number | null;
  /** Rỗng = mọi hạng phòng */
  roomTypeIds: number[];
  /** yyyy-MM-dd: khoảng ngày lưu trú được áp dụng */
  startDate: string;
  endDate: string;
  /** 1 = T2 … 7 = CN: các đêm được giảm */
  weekdays: number[];
  usageLimit: number | null;
  usedCount: number;
  active: boolean;
  createdAt: string;
  status: PromotionStatus;
}

export type PromotionRequest = Pick<
  PromotionDto,
  "name" | "code" | "type" | "value" | "maxDiscount" | "minNights" | "minOrderAmount" | "roomTypeIds" | "startDate" | "endDate" | "weekdays" | "usageLimit"
>;

export interface PromotionStatsDto {
  total: number;
  running: number;
  totalRedemptions: number;
  /** 30 ngày qua, tính từ đơn có mã thuộc khách sạn (không tính đơn hủy) */
  bookingsWithCode: number;
  revenueWithCode: number;
  discountGiven: number;
}

// ─── Đánh giá của khách (module review) ──────────────────────────────────────

/** Khớp enum ReviewStatus của backend */
export type ReviewStatus = "VISIBLE" | "HIDDEN" | "REPORTED";
export type TravelType = "COUPLE" | "FAMILY" | "BUSINESS" | "SOLO" | "FRIENDS";
export type ReviewReportReason = "SPAM" | "OFFENSIVE" | "NOT_A_GUEST" | "WRONG_HOTEL" | "OTHER";

export interface ReviewCriteria {
  cleanliness: number;
  service: number;
  amenities: number;
  location: number;
  value: number;
}

export interface ReviewDto {
  id: number;
  hotelId: number;
  /** null nếu đơn cũ đã lưu trữ */
  bookingId: number | null;
  bookingCode: string;
  roomTypeId: number;
  roomTypeName: string;
  guestName: string;
  memberTier: MemberTierCode | null;
  travelType: TravelType;
  stayFrom: string;
  stayTo: string;
  rating: number;
  criteria: ReviewCriteria;
  title: string;
  content: string;
  language: "vi" | "en";
  photoUrls: string[];
  createdAt: string;
  status: ReviewStatus;
  reply: { content: string; repliedAt: string; repliedBy: string } | null;
  report: { reason: ReviewReportReason; note: string | null; reportedAt: string } | null;
}

export type ReviewFilter = "ALL" | "UNREPLIED" | "REPLIED" | "WITH_PHOTOS" | "NEGATIVE";

export interface ReviewListQuery {
  filter: ReviewFilter;
  rating?: number;
  roomTypeId?: number;
  q?: string;
  sort: "NEWEST" | "OLDEST" | "LOWEST" | "HIGHEST";
}

export interface ReviewSummaryDto {
  /** Từ hotel_hotels (toàn thời gian) */
  hotelAvgRating: number | null;
  hotelReviewCount: number;
  /** Các chỉ số dưới đây tính trên đánh giá trong `windowDays` ngày gần đây */
  windowDays: number;
  count: number;
  average: number;
  distribution: Record<1 | 2 | 3 | 4 | 5, number>;
  criteria: ReviewCriteria;
  replied: number;
  unreplied: number;
  /** Chưa trả lời và đã quá hạn 48 giờ */
  overdue: number;
  negative: number;
  withPhotos: number;
  avgResponseHours: number | null;
  counts: Record<ReviewFilter, number>;
}

export interface ReviewPageDto {
  summary: ReviewSummaryDto;
  content: ReviewDto[];
}

// ─── Hỗ trợ đối tác (đề xuất module support) ─────────────────────────────────

export type TicketCategory = "TECHNICAL" | "BOOKING" | "PAYMENT" | "ACCOUNT" | "CONTENT" | "OTHER";
/** LOW 24h · MEDIUM 4h · HIGH 1h · URGENT 15 phút (thời hạn tiếp nhận) */
export type TicketPriority = "LOW" | "MEDIUM" | "HIGH" | "URGENT";
/** OPEN chờ tiếp nhận · IN_PROGRESS MeGo đang xử lý · ANSWERED MeGo đã trả lời, chờ đối tác xác nhận · CLOSED */
export type TicketStatus = "OPEN" | "IN_PROGRESS" | "ANSWERED" | "CLOSED";

export interface TicketAttachmentDto {
  name: string;
  size: number;
  mimeType: string;
}

export interface TicketMessageDto {
  id: number;
  author: "PARTNER" | "MEGO";
  authorName: string;
  content: string;
  createdAt: string;
  attachments: TicketAttachmentDto[];
}

export interface SupportTicketDto {
  id: number;
  code: string;
  /** null = vấn đề chung của tài khoản đối tác */
  hotelId: number | null;
  category: TicketCategory;
  priority: TicketPriority;
  subject: string;
  relatedBookingCodes: string[];
  status: TicketStatus;
  createdAt: string;
  updatedAt: string;
  /** Hạn tiếp nhận theo mức ưu tiên */
  slaDueAt: string;
  firstResponseAt: string | null;
  closedAt: string | null;
  assignee: { name: string; team: string } | null;
  messages: TicketMessageDto[];
}

export interface TicketRequest {
  hotelId: number | null;
  category: TicketCategory;
  priority: TicketPriority;
  subject: string;
  description: string;
  relatedBookingCodes: string[];
  attachments: TicketAttachmentDto[];
}

export interface SupportContactDto {
  hotline: string;
  email: string;
  accountManager: { name: string; phone: string; workingHours: string; online: boolean };
}
