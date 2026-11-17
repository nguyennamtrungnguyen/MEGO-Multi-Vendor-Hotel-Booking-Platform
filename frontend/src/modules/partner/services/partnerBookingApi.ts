import { generateHotelBookings } from "../data/bookingSeedMock";
import type {
  BookingActionQueueDto,
  BookingDto,
  BookingListFilters,
  BookingStatsDto,
  BookingStatus,
  BookingSummaryDto,
  PageDto,
  SurchargeType,
} from "../types/backend.types";
import { amountPaid, isOverdueArrival, refundError } from "../utils/cancellationRules";
import { addDays, dateRange, formatDate, formatVnd, todayIso } from "../utils/formatters";
import { mockDelay, PARTNER_USE_MOCK, PartnerApiError, partnerRequest } from "./partnerHttp";
import { releaseInventoryInMockDb } from "./partnerInventoryApi";
import { assertOwnsHotel, currentUserEmail, nextMockId, updateMockDb, type PartnerMockDb } from "./partnerMockDb";

export interface SurchargeRequest {
  type: SurchargeType;
  description: string;
  amount: number;
}

const BOOKING_STATUSES: BookingStatus[] = ["PENDING_PAYMENT", "CONFIRMED", "CHECKED_IN", "COMPLETED", "CANCELLED", "NO_SHOW"];
/** Tab vận hành: sắp xếp theo ngày đến tăng dần; còn lại mới nhất trước */
const UPCOMING_STATUSES: BookingStatus[] = ["PENDING_PAYMENT", "CONFIRMED", "CHECKED_IN"];

const fail = (message: string): never => {
  throw new PartnerApiError(message, 400);
};

/** Sinh đơn mock cho khách sạn ở lần truy cập đầu (giữ nguyên các thay đổi sau đó). */
export const ensureHotelBookings = (db: PartnerMockDb, hotelId: number) => {
  if (db.bookingHotels.includes(hotelId)) return;
  const roomTypes = db.roomTypes.filter((item) => item.hotelId === hotelId);
  const roomTypeIds = new Set(roomTypes.map((item) => item.id));
  const { bookings, occupiedRoomIds } = generateHotelBookings({
    hotelId,
    roomTypes,
    rooms: db.rooms.filter((room) => roomTypeIds.has(room.roomTypeId)),
    policy: db.policies[hotelId] ?? null,
    firstId: hotelId * 1000 + 1,
  });
  db.bookings.push(...bookings);
  occupiedRoomIds.forEach((roomId) => {
    const room = db.rooms.find((item) => item.id === roomId);
    if (room) room.status = "OCCUPIED";
  });
  db.bookingHotels.push(hotelId);
};

/** Trường tính tại thời điểm đọc (backend tính tương tự khi trả DTO) */
const decorate = (db: PartnerMockDb, booking: BookingDto): BookingDto => ({
  ...structuredClone(booking),
  hasPendingCancellation: booking.cancellation?.status === "PENDING",
  overdueArrival: isOverdueArrival(booking, db.policies[booking.hotelId] ?? null, new Date(), todayIso()),
});

const SUMMARY_KEYS: Array<keyof BookingSummaryDto> = [
  "id", "code", "hotelId", "roomTypeId", "roomTypeName", "roomCount", "guestName", "guestPhone", "guestEmail", "memberTier",
  "adults", "children", "checkIn", "checkOut", "nights", "channel", "status", "paymentMethod", "paymentStatus",
  "totalAmount", "paidAmount", "hasPendingCancellation", "overdueArrival", "createdAt",
];

const toSummary = (booking: BookingDto): BookingSummaryDto =>
  Object.fromEntries(SUMMARY_KEYS.map((key) => [key, booking[key]])) as unknown as BookingSummaryDto;

const matchesQuick = (booking: BookingDto, quick: BookingListFilters["quick"], today: string): boolean => {
  switch (quick) {
    case "ARRIVING_TODAY":
      return booking.status === "CONFIRMED" && booking.checkIn === today;
    case "IN_HOUSE":
      return booking.status === "CHECKED_IN";
    case "DEPARTING_TODAY":
      return booking.status === "CHECKED_IN" && booking.checkOut === today;
    case "NEEDS_ACTION":
      return booking.hasPendingCancellation || booking.overdueArrival;
    case "AWAITING_PAYMENT":
      return booking.status === "PENDING_PAYMENT" && booking.paymentStatus === "AWAITING_CONFIRMATION";
    default:
      return true;
  }
};

const withinLastDays = (iso: string | null, days: number) => !!iso && Date.now() - new Date(iso).getTime() <= days * 86_400_000;

/** Các đêm còn lại tính từ hôm nay (để trả về tồn kho khi hủy / No-show) */
const remainingNights = (booking: BookingDto, today: string): string[] => {
  const start = booking.checkIn > today ? booking.checkIn : today;
  const lastNight = addDays(booking.checkOut, -1);
  return start > lastNight ? [] : dateRange(start, lastNight);
};

const outstandingOf = (booking: BookingDto) =>
  booking.totalAmount + booking.surcharges.reduce((sum, item) => sum + item.amount, 0) - booking.paidAmount;

const nowTime = () => {
  const now = new Date();
  return `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
};

/** Đọc đơn (đã kiểm tra quyền sở hữu khách sạn), cho phép sửa, ghi lại và trả DTO mới. */
const mutateBooking = (bookingId: number, mutate: (booking: BookingDto, db: PartnerMockDb) => string) =>
  updateMockDb((db) => {
    const booking = db.bookings.find((item) => item.id === bookingId);
    if (!booking) throw new PartnerApiError("Không tìm thấy đơn đặt phòng.", 404);
    assertOwnsHotel(booking.hotelId);
    const current = decorate(db, booking);
    Object.assign(booking, { hasPendingCancellation: current.hasPendingCancellation, overdueArrival: current.overdueArrival });
    const message = mutate(booking, db);
    booking.history.push({ at: new Date().toISOString(), actor: currentUserEmail() || "Đối tác", message });
    return decorate(db, booking);
  });

export const partnerBookingApi = {
  /** GET /api/partner/hotels/{hotelId}/bookings?status=&quick=&q=&roomTypeId=&channel=&from=&to=&page=&size= */
  async list(hotelId: number, filters: BookingListFilters, page: number, size: number): Promise<PageDto<BookingSummaryDto>> {
    if (!PARTNER_USE_MOCK) {
      return partnerRequest("get", `/partner/hotels/${hotelId}/bookings`, "Không tải được danh sách đơn.", undefined, { params: { ...filters, page, size } });
    }
    await mockDelay(350);
    assertOwnsHotel(hotelId);
    return updateMockDb((db) => {
      ensureHotelBookings(db, hotelId);
      const today = todayIso();
      const keyword = filters.q?.trim().toLowerCase().replace(/^#/, "") ?? "";
      const rows = db.bookings
        .filter((item) => item.hotelId === hotelId)
        .map((item) => decorate(db, item))
        .filter((item) =>
          (!filters.status || item.status === filters.status) &&
          matchesQuick(item, filters.quick, today) &&
          (!filters.roomTypeId || item.roomTypeId === filters.roomTypeId) &&
          (!filters.channel || item.channel === filters.channel) &&
          (!filters.from || item.checkOut > filters.from) &&
          (!filters.to || item.checkIn <= filters.to) &&
          (!keyword || `${item.code} ${item.guestName} ${item.guestPhone}`.toLowerCase().includes(keyword)));
      const ascending = !!filters.quick || (!!filters.status && UPCOMING_STATUSES.includes(filters.status));
      rows.sort((a, b) => (ascending ? a.checkIn.localeCompare(b.checkIn) : b.checkIn.localeCompare(a.checkIn)) || a.id - b.id);
      return { content: rows.slice(page * size, page * size + size).map(toSummary), totalElements: rows.length, page, size };
    });
  },

  /** GET /api/partner/hotels/{hotelId}/bookings/stats */
  async stats(hotelId: number): Promise<BookingStatsDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", `/partner/hotels/${hotelId}/bookings/stats`, "Không tải được thống kê đơn.");
    await mockDelay(250);
    assertOwnsHotel(hotelId);
    return updateMockDb((db) => {
      ensureHotelBookings(db, hotelId);
      const today = todayIso();
      const rows = db.bookings.filter((item) => item.hotelId === hotelId).map((item) => decorate(db, item));
      const byStatus = Object.fromEntries(BOOKING_STATUSES.map((status) => [status, rows.filter((item) => item.status === status).length])) as Record<BookingStatus, number>;
      return {
        byStatus,
        total: rows.length,
        arrivingToday: rows.filter((item) => matchesQuick(item, "ARRIVING_TODAY", today)).length,
        inHouse: byStatus.CHECKED_IN,
        totalRooms: db.roomTypes.filter((item) => item.hotelId === hotelId && item.active).reduce((sum, item) => sum + item.totalRooms, 0),
        departingToday: rows.filter((item) => matchesQuick(item, "DEPARTING_TODAY", today)).length,
        pendingCancellations: rows.filter((item) => item.hasPendingCancellation).length,
        overdueArrivals: rows.filter((item) => item.overdueArrival).length,
        resolvedLast7Days: rows.filter((item) =>
          (item.cancellation && item.cancellation.status !== "PENDING" && withinLastDays(item.cancellation.decidedAt, 7)) || withinLastDays(item.noShowAt, 7)).length,
      };
    });
  },

  /**
   * GET /api/partner/hotels/{hotelId}/bookings/action-queue
   * Đơn chờ duyệt hủy, đơn quá giờ nhận phòng và đơn đã xử lý (duyệt/từ chối hủy, No-show) trong 30 ngày.
   */
  async actionQueue(hotelId: number): Promise<BookingActionQueueDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", `/partner/hotels/${hotelId}/bookings/action-queue`, "Không tải được danh sách cần xử lý.");
    await mockDelay(350);
    assertOwnsHotel(hotelId);
    return updateMockDb((db) => {
      ensureHotelBookings(db, hotelId);
      const rows = db.bookings.filter((item) => item.hotelId === hotelId).map((item) => decorate(db, item));
      const decidedAt = (item: BookingDto) => (item.cancellation && item.cancellation.status !== "PENDING" ? item.cancellation.decidedAt : null) ?? item.noShowAt ?? "";
      return {
        pendingCancellations: rows.filter((item) => item.hasPendingCancellation).sort((a, b) => (a.cancellation?.requestedAt ?? "").localeCompare(b.cancellation?.requestedAt ?? "")),
        overdueArrivals: rows.filter((item) => item.overdueArrival && !item.hasPendingCancellation).sort((a, b) => a.checkIn.localeCompare(b.checkIn)),
        resolved: rows
          .filter((item) => withinLastDays(decidedAt(item) || null, 30))
          .sort((a, b) => decidedAt(b).localeCompare(decidedAt(a))),
      };
    });
  },

  /** GET /api/partner/bookings/{id} */
  async get(bookingId: number): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", `/partner/bookings/${bookingId}`, "Không tải được đơn đặt phòng.");
    await mockDelay(300);
    return updateMockDb((db) => {
      const booking = db.bookings.find((item) => item.id === bookingId);
      if (!booking) throw new PartnerApiError("Không tìm thấy đơn đặt phòng.", 404);
      assertOwnsHotel(booking.hotelId);
      return decorate(db, booking);
    });
  },

  /** POST /api/partner/bookings/{id}/check-in  body: { roomId } */
  async checkIn(bookingId: number, roomId: number): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/check-in`, "Không nhận phòng được.", { roomId });
    await mockDelay(500);
    return mutateBooking(bookingId, (booking, db) => {
      const today = todayIso();
      if (booking.status !== "CONFIRMED") fail("Chỉ nhận phòng cho đơn đã xác nhận.");
      if (booking.hasPendingCancellation) fail("Đơn đang có yêu cầu hủy chờ duyệt, hãy xử lý yêu cầu trước.");
      if (booking.checkIn > today) fail(`Chưa tới ngày nhận phòng (${formatDate(booking.checkIn)}).`);
      if (booking.checkOut <= today) fail("Đã qua ngày trả phòng, hãy ghi nhận No-show thay vì nhận phòng.");
      const room = db.rooms.find((item) => item.id === roomId);
      if (!room || room.roomTypeId !== booking.roomTypeId) fail("Buồng không thuộc hạng phòng của đơn.");
      if (room && room.status !== "AVAILABLE") fail(`Buồng ${room.roomNumber} chưa sẵn sàng đón khách.`);
      if (!room) return "";
      room.status = "OCCUPIED";
      Object.assign(booking, { status: "CHECKED_IN", roomId: room.id, roomNumber: room.roomNumber, checkedInAt: new Date().toISOString(), expectedArrival: null });
      return `Nhận phòng, giao buồng ${room.roomNumber}.`;
    });
  },

  /** POST /api/partner/bookings/{id}/check-out  body: { collectedAmount } (phải bằng số còn phải thu) */
  async checkOut(bookingId: number, collectedAmount: number): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/check-out`, "Không trả phòng được.", { collectedAmount });
    await mockDelay(500);
    return mutateBooking(bookingId, (booking, db) => {
      if (booking.status !== "CHECKED_IN") fail("Chỉ trả phòng cho khách đang lưu trú.");
      const outstanding = outstandingOf(booking);
      if (collectedAmount !== outstanding) fail(`Số tiền thu (${formatVnd(collectedAmount)}) chưa khớp số còn phải thu (${formatVnd(outstanding)}).`);
      const room = db.rooms.find((item) => item.id === booking.roomId);
      if (room) room.status = "CLEANING";
      Object.assign(booking, { status: "COMPLETED", paidAmount: booking.paidAmount + collectedAmount, paymentStatus: "SUCCESS", checkedOutAt: new Date().toISOString() });
      return `Trả phòng${booking.roomNumber ? ` buồng ${booking.roomNumber}` : ""}${collectedAmount ? `, thu thêm ${formatVnd(collectedAmount)}` : ""}.`;
    });
  },

  /** POST /api/partner/bookings/{id}/surcharges */
  async addSurcharge(bookingId: number, request: SurchargeRequest): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/surcharges`, "Không thêm được phụ phí.", request);
    await mockDelay(350);
    return mutateBooking(bookingId, (booking, db) => {
      if (booking.status !== "CHECKED_IN") fail("Chỉ thêm phụ phí khi khách đang lưu trú.");
      const description = request.description.trim();
      if (!description || description.length > 200) fail("Nhập nội dung phụ phí (tối đa 200 ký tự).");
      if (!Number.isInteger(request.amount) || request.amount < 1_000 || request.amount > 50_000_000) fail("Số tiền phụ phí từ 1.000 ₫ đến 50.000.000 ₫.");
      booking.surcharges.push({ id: nextMockId(db), type: request.type, description, amount: request.amount, createdAt: new Date().toISOString() });
      return `Thêm phụ phí "${description}" ${formatVnd(request.amount)}.`;
    });
  },

  /** DELETE /api/partner/bookings/{id}/surcharges/{surchargeId} */
  async removeSurcharge(bookingId: number, surchargeId: number): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("delete", `/partner/bookings/${bookingId}/surcharges/${surchargeId}`, "Không xóa được phụ phí.");
    await mockDelay(300);
    return mutateBooking(bookingId, (booking) => {
      if (booking.status !== "CHECKED_IN") fail("Chỉ sửa phụ phí khi khách đang lưu trú.");
      const item = booking.surcharges.find((entry) => entry.id === surchargeId);
      if (!item) fail("Không tìm thấy phụ phí.");
      booking.surcharges = booking.surcharges.filter((entry) => entry.id !== surchargeId);
      return `Xóa phụ phí "${item?.description}".`;
    });
  },

  /** PUT /api/partner/bookings/{id}/special-request  body: { reply } */
  async replyRequest(bookingId: number, reply: string): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("put", `/partner/bookings/${bookingId}/special-request`, "Không lưu được phản hồi.", { reply });
    await mockDelay(300);
    return mutateBooking(bookingId, (booking) => {
      const text = reply.trim();
      if (text.length > 500) fail("Phản hồi tối đa 500 ký tự.");
      booking.requestReply = text || null;
      return text ? "Cập nhật xử lý yêu cầu đặc biệt." : "Xóa ghi chú xử lý yêu cầu đặc biệt.";
    });
  },

  /** POST /api/partner/bookings/{id}/payment/confirm : khách sạn xác nhận đã nhận tiền → đơn CONFIRMED */
  async confirmPayment(bookingId: number): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/payment/confirm`, "Không xác nhận được thanh toán.");
    await mockDelay(450);
    return mutateBooking(bookingId, (booking) => {
      if (booking.status !== "PENDING_PAYMENT" || booking.paymentStatus !== "AWAITING_CONFIRMATION") fail("Đơn không ở trạng thái chờ xác nhận thanh toán.");
      Object.assign(booking, { status: "CONFIRMED", paymentStatus: "PAID", paidAmount: booking.totalAmount, paymentNote: null });
      return `Đã xác nhận nhận thanh toán ${formatVnd(booking.totalAmount)}.`;
    });
  },

  /** POST /api/partner/bookings/{id}/payment/reject  body: { reason } (≥ 5 ký tự) : khách tải lại ảnh giao dịch */
  async rejectPayment(bookingId: number, reason: string): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/payment/reject`, "Không từ chối được thanh toán.", { reason });
    await mockDelay(450);
    return mutateBooking(bookingId, (booking) => {
      if (booking.status !== "PENDING_PAYMENT" || booking.paymentStatus !== "AWAITING_CONFIRMATION") fail("Đơn không ở trạng thái chờ xác nhận thanh toán.");
      const text = reason.trim();
      if (text.length < 5) fail("Nhập lý do từ chối (ít nhất 5 ký tự) để gửi cho khách.");
      Object.assign(booking, { paymentStatus: "REJECTED", paymentNote: text });
      return `Từ chối xác nhận thanh toán: ${text}`;
    });
  },

  /** POST /api/partner/bookings/{id}/cancellation/approve  body: { refundAmount, note } : khách sạn nhập số tiền hoàn cho khách */
  async approveCancellation(bookingId: number, refundAmount: number, note: string): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) {
      return partnerRequest("post", `/partner/bookings/${bookingId}/cancellation/approve`, "Không duyệt được yêu cầu hủy.", { refundAmount, note });
    }
    await mockDelay(500);
    return mutateBooking(bookingId, (booking, db) => {
      if (!booking.cancellation || booking.cancellation.status !== "PENDING") fail("Đơn không có yêu cầu hủy đang chờ duyệt.");
      if (booking.status !== "CONFIRMED" && booking.status !== "PENDING_PAYMENT") fail("Chỉ duyệt hủy cho đơn chưa nhận phòng.");
      const paid = amountPaid(booking);
      const problem = refundError(refundAmount, paid);
      if (problem) fail(problem);
      const refund = refundAmount;
      const penaltyAmount = paid - refund;
      const released = releaseInventoryInMockDb(db, booking.roomTypeId, remainingNights(booking, todayIso()), booking.roomCount);
      booking.cancellation = {
        ...booking.cancellation!,
        status: "APPROVED", penaltyAmount, refundAmount: refund,
        refundStatus: refund > 0 ? "PENDING" : null, decidedAt: new Date().toISOString(), note: note.trim() || null,
      };
      booking.status = "CANCELLED";
      if (paid > 0) booking.paymentStatus = refund === paid ? "REFUNDED" : refund > 0 ? "PARTIALLY_REFUNDED" : "PAID";
      return `Duyệt hủy: hoàn ${formatVnd(refund)}, giữ lại ${formatVnd(penaltyAmount)}; trả ${released} đêm về tồn kho.`;
    });
  },

  /** POST /api/partner/bookings/{id}/cancellation/reject  body: { note } (bắt buộc) */
  async rejectCancellation(bookingId: number, note: string): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/cancellation/reject`, "Không từ chối được yêu cầu hủy.", { note });
    await mockDelay(450);
    return mutateBooking(bookingId, (booking) => {
      if (!booking.cancellation || booking.cancellation.status !== "PENDING") fail("Đơn không có yêu cầu hủy đang chờ duyệt.");
      const text = note.trim();
      if (text.length < 5) fail("Nhập lý do từ chối (ít nhất 5 ký tự) để gửi cho khách.");
      booking.cancellation = { ...booking.cancellation!, status: "REJECTED", decidedAt: new Date().toISOString(), note: text };
      return `Từ chối yêu cầu hủy: ${text}`;
    });
  },

  /** POST /api/partner/bookings/{id}/no-show  body: { note } */
  async markNoShow(bookingId: number, note: string): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/no-show`, "Không ghi nhận được No-show.", { note });
    await mockDelay(450);
    return mutateBooking(bookingId, (booking, db) => {
      if (!booking.overdueArrival) fail("Chỉ ghi nhận No-show khi đơn đã quá giờ nhận phòng.");
      const released = releaseInventoryInMockDb(db, booking.roomTypeId, remainingNights(booking, todayIso()), booking.roomCount);
      Object.assign(booking, { status: "NO_SHOW", noShowAt: new Date().toISOString() });
      return `Ghi nhận No-show${note.trim() ? ` (${note.trim()})` : ""}; trả ${released} đêm về tồn kho.`;
    });
  },

  /** POST /api/partner/bookings/{id}/late-arrival  body: { expectedArrival: "HH:mm" } */
  async extendArrival(bookingId: number, expectedArrival: string): Promise<BookingDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/bookings/${bookingId}/late-arrival`, "Không gia hạn được giờ đến.", { expectedArrival });
    await mockDelay(350);
    return mutateBooking(bookingId, (booking) => {
      if (booking.status !== "CONFIRMED" || booking.checkIn !== todayIso()) fail("Chỉ gia hạn giờ đến cho khách nhận phòng hôm nay.");
      if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(expectedArrival) || expectedArrival <= nowTime()) fail("Giờ đến dự kiến phải sau thời điểm hiện tại (HH:mm).");
      booking.expectedArrival = expectedArrival;
      return `Khách báo đến muộn, giữ phòng tới ${expectedArrival}.`;
    });
  },
};

export const outstandingAmount = outstandingOf;

export default partnerBookingApi;
