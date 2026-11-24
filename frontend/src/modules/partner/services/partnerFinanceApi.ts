/**
 * Doanh thu, đối soát và rút tiền của đối tác.
 * Mock tính hoàn toàn từ đơn đặt phòng (partnerBookingApi) để số liệu khớp giữa các màn:
 *  - ghi nhận doanh thu khi trả phòng (STAY), khi ghi No-show, hoặc khi duyệt hủy có phí;
 *  - hoa hồng = commissionRate% × doanh thu (không tính phụ phí khách sạn thu trực tiếp);
 *  - khách trả phòng xong là đối soát ngay (T+0) và MeGo tự chuyển tiền cho khách sạn; số dư khả dụng = phần MeGo thu hộ đã đối soát − hoa hồng − lệnh rút.
 */

import store from "../../../stores/store";
import type {
  BookingDto,
  PayoutAccountDto,
  PayoutAccountRequest,
  PayoutDto,
  PayoutRequest,
  RevenueReportDto,
  RevenueReportFilters,
  RevenueSeriesPoint,
  RevenueTransactionDto,
  WalletSummaryDto,
} from "../types/backend.types";
import { addDays, dateRange, formatDayMonth, isoWeekday, todayIso, toIsoDate } from "../utils/formatters";
import { ensureHotelBookings } from "./partnerBookingApi";
import { mockDelay, PARTNER_USE_MOCK, PartnerApiError, partnerRequest } from "./partnerHttp";
import { assertOwnsHotel, currentUserEmail, nextMockId, ownedHotelIds, updateMockDb, type PartnerMockDb } from "./partnerMockDb";

export const MIN_PAYOUT = 200_000;
export const DAILY_PAYOUT_LIMIT = 500_000_000;
export const SETTLEMENT_DAYS = 0;

/** Hồ sơ thanh toán chép theo ChatDataSeeder (partner_profiles), commission_rate mặc định 15.00 */
const PAYOUT_ACCOUNTS: Record<string, PayoutAccountDto> = {
  "partner@sunrise-danang.vn": { bankName: "Techcombank", bankAccountNumber: "19036688990011", bankAccountHolder: "GRAND SUNRISE BOUTIQUE HOTEL", commissionRate: 15 },
  "partner@mego.vn": { bankName: "Vietcombank", bankAccountNumber: "0041000888999", bankAccountHolder: "CONG TY CP NGHI DUONG BIEN DONG", commissionRate: 15 },
};

const accountOf = (email: string): PayoutAccountDto =>
  PAYOUT_ACCOUNTS[email] ?? { bankName: null, bankAccountNumber: null, bankAccountHolder: null, commissionRate: 15 };

export const maskAccount = (number: string | null) => (number ? `****${number.slice(-4)}` : "—");

const isoOf = (iso: string | null | undefined) => (iso ? toIsoDate(new Date(iso)) : null);

/** Một đơn → tối đa 1 giao dịch doanh thu */
const toTransaction = (booking: BookingDto, commissionRate: number, today: string): RevenueTransactionDto | null => {
  let kind: RevenueTransactionDto["kind"];
  let recognizedOn: string | null;
  let grossAmount: number;
  let collectedByMego: number;
  const prepaidOnline = booking.paymentMethod !== "PAY_AT_HOTEL";

  if (booking.status === "COMPLETED") {
    kind = "STAY";
    recognizedOn = isoOf(booking.checkedOutAt) ?? booking.checkOut;
    grossAmount = booking.totalAmount;
    collectedByMego = prepaidOnline ? booking.totalAmount : 0;
  } else if (booking.status === "NO_SHOW") {
    kind = "NO_SHOW";
    recognizedOn = isoOf(booking.noShowAt);
    grossAmount = booking.paidAmount;
    collectedByMego = prepaidOnline ? booking.paidAmount : 0;
  } else if (booking.status === "CANCELLED" && (booking.cancellation?.penaltyAmount ?? 0) > 0) {
    kind = "CANCELLATION_FEE";
    recognizedOn = isoOf(booking.cancellation?.decidedAt);
    grossAmount = booking.cancellation?.penaltyAmount ?? 0;
    collectedByMego = prepaidOnline ? grossAmount : 0;
  } else {
    return null;
  }
  if (!recognizedOn || grossAmount <= 0) return null;

  const surchargeAmount = kind === "STAY" ? booking.surcharges.reduce((sum, item) => sum + item.amount, 0) : 0;
  const commissionAmount = Math.round((grossAmount * commissionRate) / 100);
  const settlesOn = addDays(recognizedOn, SETTLEMENT_DAYS);
  return {
    bookingId: booking.id,
    bookingCode: booking.code,
    guestName: booking.guestName,
    roomTypeId: booking.roomTypeId,
    roomTypeName: booking.roomTypeName,
    kind,
    recognizedOn,
    nights: kind === "STAY" ? booking.nights : 0,
    paymentMethod: booking.paymentMethod,
    grossAmount,
    discountAmount: kind === "STAY" ? booking.discountAmount : 0,
    surchargeAmount,
    commissionAmount,
    netAmount: grossAmount + surchargeAmount - commissionAmount,
    collectedByMego,
    settlementStatus: settlesOn <= today ? "SETTLED" : "PENDING",
    settlesOn,
  };
};

const hotelTransactions = (db: PartnerMockDb, hotelId: number, commissionRate: number, today: string) => {
  ensureHotelBookings(db, hotelId);
  return db.bookings
    .filter((item) => item.hotelId === hotelId)
    .map((item) => toTransaction(item, commissionRate, today))
    .filter((item): item is RevenueTransactionDto => item !== null);
};

/** Phần ảnh hưởng tới ví: MeGo thu hộ − hoa hồng (âm nếu khách trả tại khách sạn: khách sạn nợ hoa hồng) */
const walletDelta = (tx: RevenueTransactionDto) => tx.collectedByMego - tx.commissionAmount;

const sumBy = <T,>(items: T[], pick: (item: T) => number) => items.reduce((sum, item) => sum + pick(item), 0);

const toPoint = (key: string, label: string, items: RevenueTransactionDto[]): RevenueSeriesPoint => ({
  key,
  label,
  grossAmount: sumBy(items, (tx) => tx.grossAmount),
  commissionAmount: sumBy(items, (tx) => tx.commissionAmount),
  netAmount: sumBy(items, (tx) => tx.grossAmount - tx.commissionAmount),
  bookings: items.length,
});

const weekStart = (iso: string) => addDays(iso, 1 - isoWeekday(iso));

/** Sinh lịch sử rút tiền mẫu một lần cho mỗi đối tác, dựa trên số dư đã đối soát để không bị âm. */
const ensurePayouts = (db: PartnerMockDb, email: string, settledBalance: number) => {
  if (db.payoutOwners.includes(email)) return;
  db.payoutOwners.push(email);
  const account = accountOf(email);
  if (!account.bankAccountNumber || settledBalance < 2_000_000) return;
  const round = (value: number) => Math.floor(value / 100_000) * 100_000;
  const base = {
    bankName: account.bankName ?? "",
    bankAccountMasked: maskAccount(account.bankAccountNumber),
    accountHolder: account.bankAccountHolder ?? "",
    ownerEmail: email,
  };
  const at = (daysAgo: number, time: string) => new Date(`${addDays(todayIso(), -daysAgo)}T${time}:00`).toISOString();
  const seeds: Array<Pick<PayoutDto, "amount" | "status" | "requestedAt" | "processedAt" | "note" | "referenceCode" | "rejectReason">> = [
    { amount: round(settledBalance * 0.35), status: "PAID", requestedAt: at(20, "09:30"), processedAt: at(20, "09:46"), note: "Rút doanh thu kỳ 1", referenceCode: "FT2531288401", rejectReason: null },
    { amount: 2_000_000, status: "REJECTED", requestedAt: at(14, "16:05"), processedAt: at(14, "17:20"), note: null, referenceCode: null, rejectReason: "Tên chủ tài khoản không khớp hồ sơ, đã cập nhật lại." },
    { amount: round(settledBalance * 0.25), status: "PAID", requestedAt: at(9, "10:12"), processedAt: at(9, "10:27"), note: "Rút doanh thu kỳ 2", referenceCode: "FT2532091577", rejectReason: null },
    { amount: round(settledBalance * 0.1), status: "APPROVED", requestedAt: at(1, "15:40"), processedAt: at(1, "16:02"), note: "Chi lương nhân viên", referenceCode: null, rejectReason: null },
  ];
  seeds.forEach((seed) => {
    const id = nextMockId(db);
    db.payouts.push({ ...base, ...seed, id, code: `PO-${String(id).slice(-4)}${seed.requestedAt.slice(5, 7)}` });
  });
};

const partnerWallet = (db: PartnerMockDb, email: string, today: string): WalletSummaryDto => {
  const account = accountOf(email);
  const transactions = ownedHotelIds().flatMap((hotelId) => hotelTransactions(db, hotelId, account.commissionRate, today));
  const settled = sumBy(transactions.filter((tx) => tx.settlementStatus === "SETTLED"), walletDelta);
  ensurePayouts(db, email, settled);
  const payouts = db.payouts.filter((item) => item.ownerEmail === email);
  const committed = sumBy(payouts.filter((item) => item.status !== "REJECTED"), (item) => item.amount);
  const month = today.slice(0, 7);
  return {
    availableBalance: settled - committed,
    pendingBalance: sumBy(transactions.filter((tx) => tx.settlementStatus === "PENDING"), walletDelta),
    heldBalance: 0,
    inProgressPayouts: sumBy(payouts.filter((item) => item.status === "PENDING" || item.status === "APPROVED"), (item) => item.amount),
    paidThisMonth: sumBy(payouts.filter((item) => item.status === "PAID" && (item.processedAt ?? "").startsWith(month)), (item) => item.amount),
    minPayout: MIN_PAYOUT,
    dailyLimit: DAILY_PAYOUT_LIMIT,
    requestedToday: sumBy(payouts.filter((item) => item.status !== "REJECTED" && isoOf(item.requestedAt) === today), (item) => item.amount),
    account,
  };
};

const assertOwner = () => {
  if (store.getState().auth.user?.role !== "PARTNER") throw new PartnerApiError("Chỉ chủ cơ sở được thực hiện thao tác rút tiền.", 403);
};

const stripOwner = ({ ownerEmail: _owner, ...payout }: PayoutDto & { ownerEmail: string }): PayoutDto => {
  void _owner;
  return { ...payout };
};

export const partnerFinanceApi = {
  /** GET /api/partner/hotels/{hotelId}/revenue?from=&to=&roomTypeId=&paymentMethod= */
  async getRevenueReport(hotelId: number, filters: RevenueReportFilters): Promise<RevenueReportDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", `/partner/hotels/${hotelId}/revenue`, "Không tải được báo cáo doanh thu.", undefined, { params: filters });
    await mockDelay(400);
    assertOwnsHotel(hotelId);
    if (!filters.from || !filters.to || filters.from > filters.to) throw new PartnerApiError("Khoảng thời gian không hợp lệ.", 400);
    if (dateRange(filters.from, filters.to).length > 366) throw new PartnerApiError("Chỉ xem tối đa 366 ngày mỗi lần.", 400);

    return updateMockDb((db) => {
      const today = todayIso();
      const { commissionRate } = accountOf(currentUserEmail());
      const matches = (tx: RevenueTransactionDto) =>
        (!filters.roomTypeId || tx.roomTypeId === filters.roomTypeId) && (!filters.paymentMethod || tx.paymentMethod === filters.paymentMethod);
      const all = hotelTransactions(db, hotelId, commissionRate, today).filter(matches);
      const inRange = (tx: RevenueTransactionDto, from: string, to: string) => tx.recognizedOn >= from && tx.recognizedOn <= to;
      const transactions = all.filter((tx) => inRange(tx, filters.from, filters.to)).sort((a, b) => b.recognizedOn.localeCompare(a.recognizedOn) || b.bookingId - a.bookingId);

      const days = dateRange(filters.from, filters.to);
      const previousTo = addDays(filters.from, -1);
      const previousGross = sumBy(all.filter((tx) => inRange(tx, addDays(filters.from, -days.length), previousTo)), (tx) => tx.grossAmount);
      const grossAmount = sumBy(transactions, (tx) => tx.grossAmount);

      const stays = transactions.filter((tx) => tx.kind === "STAY");
      const stayRevenue = sumBy(stays, (tx) => tx.grossAmount);
      const soldNights = sumBy(stays, (tx) => tx.nights);
      const roomTypes = db.roomTypes.filter((item) => item.hotelId === hotelId && (!filters.roomTypeId || item.id === filters.roomTypeId));
      const elapsedDays = days.filter((date) => date <= today).length;
      const availableNights = sumBy(roomTypes.filter((item) => item.active), (item) => item.totalRooms) * elapsedDays;

      const weeks = [...new Set(days.map(weekStart))];
      return {
        from: filters.from,
        to: filters.to,
        commissionRate,
        grossAmount,
        commissionAmount: sumBy(transactions, (tx) => tx.commissionAmount),
        netAmount: sumBy(transactions, (tx) => tx.netAmount),
        surchargeAmount: sumBy(transactions, (tx) => tx.surchargeAmount),
        completedStays: stays.length,
        adr: soldNights ? Math.round(stayRevenue / soldNights) : 0,
        revpar: availableNights ? Math.round(stayRevenue / availableNights) : 0,
        occupancyPct: availableNights ? Math.min(100, Math.round((soldNights / availableNights) * 1000) / 10) : 0,
        grossChangePct: previousGross ? Math.round(((grossAmount - previousGross) / previousGross) * 1000) / 10 : null,
        byDay: days.map((date) => toPoint(date, formatDayMonth(date), transactions.filter((tx) => tx.recognizedOn === date))),
        byWeek: weeks.map((start) => toPoint(start, `Tuần ${formatDayMonth(start < filters.from ? filters.from : start)}`, transactions.filter((tx) => weekStart(tx.recognizedOn) === start))),
        byRoomType: roomTypes.map((item) => toPoint(String(item.id), item.name, transactions.filter((tx) => tx.roomTypeId === item.id))),
        transactions,
      };
    });
  },

  /** GET /api/partner/wallet : số dư & tài khoản nhận tiền của đối tác (mọi khách sạn) */
  async getWallet(): Promise<WalletSummaryDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", "/partner/wallet", "Không tải được số dư.");
    await mockDelay(300);
    return updateMockDb((db) => partnerWallet(db, currentUserEmail(), todayIso()));
  },

  /** GET /api/partner/payout-account : tài khoản nhận tiền hiện tại (chỉ chủ cơ sở) */
  async getPayoutAccount(): Promise<PayoutAccountDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", "/partner/payout-account", "Không tải được tài khoản nhận tiền.");
    await mockDelay(250);
    assertOwner();
    return { ...accountOf(currentUserEmail()) };
  },

  /** PUT /api/partner/payout-account : chủ cơ sở đổi tài khoản nhận tiền */
  async updatePayoutAccount(request: PayoutAccountRequest): Promise<PayoutAccountDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("put", "/partner/payout-account", "Không lưu được tài khoản nhận tiền.", request);
    await mockDelay(500);
    assertOwner();
    const number = request.bankAccountNumber.replace(/[\s.-]/g, "");
    if (!/^\d{6,20}$/.test(number)) throw new PartnerApiError("Số tài khoản chỉ gồm chữ số, dài 6–20 ký tự.", 400);
    if (!request.bankName.trim()) throw new PartnerApiError("Vui lòng chọn ngân hàng.", 400);
    if (request.bankAccountHolder.trim().length < 2) throw new PartnerApiError("Vui lòng nhập tên chủ tài khoản.", 400);
    const email = currentUserEmail();
    const next: PayoutAccountDto = {
      ...accountOf(email),
      bankName: request.bankName.trim(),
      bankAccountNumber: number,
      bankAccountHolder: request.bankAccountHolder.trim().replace(/\s+/g, " ").toUpperCase(),
    };
    PAYOUT_ACCOUNTS[email] = next;
    return { ...next };
  },

  /** GET /api/partner/payouts */
  async listPayouts(): Promise<PayoutDto[]> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", "/partner/payouts", "Không tải được lịch sử rút tiền.");
    await mockDelay(300);
    return updateMockDb((db) => {
      const email = currentUserEmail();
      partnerWallet(db, email, todayIso());
      return db.payouts.filter((item) => item.ownerEmail === email).map(stripOwner).sort((a, b) => b.requestedAt.localeCompare(a.requestedAt));
    });
  },

  /** POST /api/partner/payouts : chỉ chủ cơ sở (quyền FINANCE_PAYOUT không cấp cho nhân viên) */
  async createPayout(request: PayoutRequest): Promise<PayoutDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", "/partner/payouts", "Không tạo được lệnh rút tiền.", request);
    await mockDelay(600);
    assertOwner();
    return updateMockDb((db) => {
      const email = currentUserEmail();
      const today = todayIso();
      const wallet = partnerWallet(db, email, today);
      const { account } = wallet;
      if (!account.bankAccountNumber) throw new PartnerApiError("Chưa có tài khoản ngân hàng nhận tiền trong hồ sơ đối tác.", 400);
      if (!Number.isInteger(request.amount) || request.amount < MIN_PAYOUT) throw new PartnerApiError(`Số tiền rút tối thiểu ${MIN_PAYOUT.toLocaleString("vi-VN")} ₫.`, 400);
      if (request.amount > wallet.availableBalance) throw new PartnerApiError("Số tiền rút vượt số dư khả dụng.", 400);
      if (wallet.requestedToday + request.amount > DAILY_PAYOUT_LIMIT) throw new PartnerApiError("Vượt hạn mức rút trong ngày.", 400);
      if (request.note.trim().length > 200) throw new PartnerApiError("Ghi chú tối đa 200 ký tự.", 400);
      const id = nextMockId(db);
      const payout = {
        id,
        code: `PO-${String(id).slice(-4)}${today.slice(5, 7)}`,
        amount: request.amount,
        status: "PENDING" as const,
        requestedAt: new Date().toISOString(),
        processedAt: null,
        bankName: account.bankName ?? "",
        bankAccountMasked: maskAccount(account.bankAccountNumber),
        accountHolder: account.bankAccountHolder ?? "",
        note: request.note.trim() || null,
        referenceCode: null,
        rejectReason: null,
        ownerEmail: email,
      };
      db.payouts.push(payout);
      return stripOwner(payout);
    });
  },

  /** POST /api/partner/payouts/{id}/cancel : hủy lệnh còn chờ duyệt (lưu là REJECTED kèm lý do) */
  async cancelPayout(payoutId: number): Promise<PayoutDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/payouts/${payoutId}/cancel`, "Không hủy được lệnh rút tiền.");
    await mockDelay(400);
    assertOwner();
    return updateMockDb((db) => {
      const payout = db.payouts.find((item) => item.id === payoutId && item.ownerEmail === currentUserEmail());
      if (!payout) throw new PartnerApiError("Không tìm thấy lệnh rút tiền.", 404);
      if (payout.status !== "PENDING") throw new PartnerApiError("Chỉ hủy được lệnh đang chờ duyệt.", 400);
      Object.assign(payout, { status: "REJECTED", processedAt: new Date().toISOString(), rejectReason: "Đối tác đã hủy lệnh." });
      return stripOwner(payout);
    });
  },
};

export default partnerFinanceApi;
