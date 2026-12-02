export type BookingStatus = "PENDING_PAYMENT" | "CONFIRMED" | "CHECKED_IN" | "COMPLETED" | "CANCELLED";
/** AWAITING_CONFIRMATION: khách đã thanh toán, chờ khách sạn xác nhận; REJECTED: khách sạn từ chối, cần gửi lại ảnh. */
export type PaymentStatus = "UNPAID" | "PENDING" | "AWAITING_CONFIRMATION" | "REJECTED" | "PAID" | "REFUNDING" | "PARTIALLY_REFUNDED" | "REFUNDED";
export type CancellationStatus = "PENDING" | "APPROVED" | "REJECTED";
export type MemberTier = "BRONZE" | "SILVER" | "GOLD" | "DIAMOND";

export interface CustomerProfile {
  id: string;
  fullName: string;
  email: string;
  phone: string;
  birthDate: string;
  avatarUrl: string;
  gender?: "Nam" | "Nữ" | "Khác" | "";
  nationality?: string;
  address?: string;
}
export interface CustomerBooking {
  id: string; bookingCode: string; status: BookingStatus; createdAt: string; checkIn: string; checkOut: string;
  numberOfNights: number; numberOfRooms: number; numberOfGuests: number; hotelId: string; hotelName: string;
  hotelAddress: string; hotelImageUrl: string; roomName: string; pricePerNight: number; subtotal?: number; discountedSubtotal?: number; serviceFee?: number; taxes: number;
  discount: number; promotionDiscount?: number; pointsDiscount?: number; total: number; serviceFeeRate?: number; taxRate?: number;
  giaPhong?: number; tienGiam?: number; giaSauGiam?: number; phiDichVu?: number; thueVAT?: number; tongThanhToan?: number;
  paymentMethod: string; paymentStatus: PaymentStatus; cancellationPolicy: string;
  holdUntil: string | null; reviewed: boolean; contactName: string; contactEmail: string; contactPhone: string;
  guestName: string; specialRequest: string; payAtHotel: boolean;
  /** Ảnh giao dịch khách đã tải lên và lý do khách sạn từ chối thanh toán */
  paymentProofUrl?: string | null; paymentProofAt?: string | null; paymentNote?: string | null;
  /** Yêu cầu hủy: khách sạn xác nhận và nhập số tiền hoàn */
  cancellationStatus?: CancellationStatus | null; cancellationReason?: string | null; cancellationRequestedAt?: string | null;
  cancellationRefund?: number | null; cancellationNote?: string | null;
  /** MeGo đã hoàn tiền cho khách: mã tham chiếu + thời điểm (null khi đang chờ hoàn) */
  refundReference?: string | null; refundCompletedAt?: string | null;
}
export interface BookingQuote {
  subtotal: number;
  discountedSubtotal?: number;
  serviceFee?: number;
  taxes: number;
  promotionDiscount: number;
  pointsDiscount: number;
  discount: number;
  total: number;
  serviceFeeRate?: number;
  taxRate?: number;
  giaPhong?: number;
  tienGiam?: number;
  giaSauGiam?: number;
  phiDichVu?: number;
  thueVAT?: number;
  tongThanhToan?: number;
}
export interface WishlistHotel { id: string; hotelId: string; name: string; location: string; stars: number; rating: number; priceFrom: number; imageUrl: string; addedAt: string; }
export interface PromoCode {
  code: string;
  description: string;
  discount: number;
  discountType?: "PERCENT" | "FIXED";
  minOrderAmount?: number;
  maxDiscountAmount?: number;
  scope?: string;
  expiresAt: string;
  usesLeft: number;
}
export interface SavedPaymentMethod { id: string; brand: string; last4: string; holderName: string; expiry: string; isDefault: boolean; pendingBookingId: string | null; }
export interface RewardVoucher { id: string; name: string; condition: string; points: number; expiresAt: string; discount: number; }
export interface MyVoucher { code: string; name: string; expiresAt: string; status: "ACTIVE" | "USED" | "EXPIRED"; }
export interface PointHistory { id: string; date: string; reason: string; points: number; bookingCode: string; }
export interface TierBenefit { tier: MemberTier; name: string; minPoints: number; benefits: string[]; }
export interface LoyaltyData { points: number; tier: MemberTier; nextTierPoints: number; tierBenefits: TierBenefit[]; pointHistory: PointHistory[]; }
export interface BankTransferInfo { bankName: string; accountName: string; accountNumber: string; branch: string; }
export interface CustomerData {
  customer: CustomerProfile; bookings: CustomerBooking[]; wishlist: WishlistHotel[]; promoCodes: PromoCode[];
  savedPaymentMethods: SavedPaymentMethod[]; vouchers: RewardVoucher[]; myVouchers: MyVoucher[];
  loyalty: LoyaltyData; bankTransferInfo: BankTransferInfo;
  bookingDraft?: BookingSelection | null;
  pricingConfig?: { taxRate: number; serviceFeeRate: number; holdMinutes: number };
}

export interface BookingSelection {
  hotelId: string; roomTypeId: string; checkIn: string; checkOut: string;
  rooms: number; adults: number; children: number;
  holdUntil?: string;
}

export interface RoomSelection {
  hotelId: string; hotelName: string; hotelAddress: string; hotelImageUrl: string;
  roomTypeId: string; roomName: string; pricePerNight: number; availableRooms: number;
  freeCancellation: boolean; payAtHotel: boolean; promotionCode?: string;
}
