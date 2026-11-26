export type DashboardPeriod = "TODAY" | "LAST_7_DAYS" | "THIS_MONTH";

export interface PartnerKpis {
  revenue: number;
  /** null khi kỳ trước chưa có doanh thu để so sánh */
  revenueChangePct: number | null;
  occupancyPct: number;
  occupancyChangePct: number;
  occupancyTargetPct: number;
  bookings: number;
  newBookings24h: number;
  checkInsToday: number;
  checkOutsToday: number;
}

export interface DailyTrendPoint {
  /** ISO date yyyy-MM-dd */
  date: string;
  /** Doanh thu theo ngày (VND) */
  revenue: number;
  occupancyPct: number;
}

/** Nguồn duy nhất cho mọi con số về tình trạng phòng trên dashboard. */
export interface RoomStatusSummary {
  occupied: number;
  vacantReady: number;
  cleaning: number;
  maintenance: number;
}

export type PaymentStatus = "PAID" | "CARD_GUARANTEE" | "PAY_AT_HOTEL";
export type StayStatus = "ARRIVING" | "IN_HOUSE" | "CONFIRMED" | "DEPARTING";

export interface RecentBooking {
  /** id đơn để mở trang chi tiết */
  id: number;
  code: string;
  guestName: string;
  guestNote: string;
  roomType: string;
  roomNumber: string;
  bedInfo: string;
  checkIn: string;
  checkOut: string;
  guests: number;
  totalAmount: number;
  paymentMethod: string;
  paymentStatus: PaymentStatus;
  stayStatus: StayStatus;
  /** Giờ dự kiến (HH:mm) cho khách sắp đến / sắp trả phòng */
  expectedTime?: string;
}

export interface UrgentTask {
  id: string;
  label: string;
  count: number;
  /** Trang xử lý việc này */
  to: string;
}

export interface PartnerNotification {
  id: string;
  title: string;
  description: string;
  time: string;
  unread: boolean;
  /** Trang mở khi bấm vào thông báo */
  to?: string;
}

export interface PartnerDashboardData {
  /** ISO datetime của lần đồng bộ OTA gần nhất */
  syncedAt: string;
  /** ISO date của "hôm nay" trong dữ liệu */
  today: string;
  kpis: PartnerKpis;
  trend: DailyTrendPoint[];
  roomStatus: RoomStatusSummary;
  urgentTasks: UrgentTask[];
  recentBookings: RecentBooking[];
  totalBookings: number;
  /** false khi nhân viên không có quyền xem báo cáo doanh thu: doanh thu bị che (bằng 0). Thiếu trường = có quyền. */
  canViewRevenue?: boolean;
}

// ─── Số liệu điều hành bổ sung trên Tổng quan ───────────────────────────────

export interface InsightBucket {
  key: string;
  label: string;
  count: number;
}

export interface TodayBoardData {
  arrivalsToday: number;
  arrivalsPending: number;
  departuresToday: number;
  departuresPending: number;
  inHouse: number;
  arrivalsTomorrow: number;
  roomsToClean: number;
  roomsInMaintenance: number;
  sellableTonight: number;
  paymentDisputes: number;
  pendingCancellations: number;
  overdueArrivals: number;
  overdueReviews: number;
}

export interface ForecastPoint {
  date: string;
  roomsBooked: number;
  totalRooms: number;
  occupancyPct: number;
}

export interface PerformanceInsights {
  from: string;
  to: string;
  revenue: number;
  revenueChangePct: number | null;
  /** Giá phòng bình quân mỗi đêm đã bán */
  adr: number;
  adrChangePct: number | null;
  /** Doanh thu trên mỗi phòng sẵn có */
  revpar: number;
  revparChangePct: number | null;
  stays: number;
  /** Tổng tiền các đơn đã xác nhận, khách chưa đến */
  onTheBooks: number;
  futureBookings: number;
  newBookings: number;
  newBookingsChangePct: number | null;
  forecast: ForecastPoint[];
}

export interface RoomTypeStat {
  roomTypeId: number | null;
  name: string;
  bookings: number;
  roomNights: number;
  /** null khi người xem không có quyền xem tiền */
  revenue: number | null;
}

export interface DemandInsights {
  from: string;
  to: string;
  /** true khi kỳ "Hôm nay" được mở rộng ra 30 ngày để đủ mẫu */
  widened: boolean;
  bookings: number;
  statusMix: InsightBucket[];
  cancellationRatePct: number | null;
  noShowRatePct: number | null;
  cancelReasons: InsightBucket[];
  avgNights: number | null;
  avgLeadDays: number | null;
  leadTime: InsightBucket[];
  stayLength: InsightBucket[];
  avgGuests: number | null;
  childrenSharePct: number | null;
  topRoomTypes: RoomTypeStat[];
  voucherSharePct: number | null;
  discountTotal: number | null;
  memberMix: InsightBucket[];
}

export interface QualityInsights {
  from: string;
  to: string;
  widened: boolean;
  summary: {
    hotelAvgRating: number | null;
    hotelReviewCount: number;
    count: number;
    average: number;
    distribution: Record<string, number>;
    criteria: { cleanliness: number; service: number; amenities: number; location: number; value: number };
    replied: number;
    unreplied: number;
    avgResponseHours: number | null;
  };
  previousAverage: number | null;
  previousCount: number;
  reviewRatePct: number | null;
  negativeUnreplied: number;
}

/** Từng khối là null khi người xem không có quyền tương ứng. */
export interface PartnerDashboardInsights {
  period: DashboardPeriod;
  today: string;
  todayBoard: TodayBoardData;
  performance: PerformanceInsights | null;
  demand: DemandInsights | null;
  quality: QualityInsights | null;
}

// ─── Onboarding đối tác (P20 / P21) ─────────────────────────────────────────

export type HotelCategory = "RESORT" | "HOTEL_4_5_STAR" | "VILLA" | "BOUTIQUE";
export type PayoutCycle = "WEEKLY" | "MONTHLY";
export type DocumentCategory = "ID_FRONT" | "ID_BACK" | "BUSINESS_LICENSE" | "FIRE_SAFETY";

export interface OnboardingForm {
  representativeName: string;
  phone: string;
  email: string;
  password: string;
  propertyName: string;
  starRating: string;
  hotelCategory: HotelCategory | "";
  address: string;
  totalRooms: string;
  bankCode: string;
  accountNumber: string;
  accountHolder: string;
  bankBranch: string;
  payoutCycle: PayoutCycle;
  acceptedTerms: boolean;
}

/** Bản nháp không lưu mật khẩu. */
export type OnboardingDraft = Omit<OnboardingForm, "password">;

export interface ApplicationDocument {
  category: DocumentCategory;
  fileName: string;
  size: number;
  mimeType: string;
}

/** Khớp enum PartnerApprovalStatus của backend. REJECTED kèm rejectReason = hồ sơ cần bổ sung / bị từ chối. */
export type ApplicationStatus = "PENDING" | "APPROVED" | "REJECTED" | "SUSPENDED";

export interface PartnerApplication {
  code: string;
  representativeName: string;
  email: string;
  propertyName: string;
  hotelCategory: HotelCategory;
  totalRooms: number;
  documents: ApplicationDocument[];
  /** ISO datetime */
  submittedAt: string;
  /** ISO datetime: hạn SLA 24h */
  slaDueAt: string;
  status: ApplicationStatus;
  /** partner_profiles.reject_reason; mỗi dòng là một yêu cầu bổ sung */
  rejectReason: string | null;
  /** Dữ liệu form đã gửi (không gồm mật khẩu) để bổ sung khi bị yêu cầu */
  formSnapshot: OnboardingDraft;
}
