import { generateHotelPromotions } from "../data/promotionReviewSeedMock";
import type { PromotionDto, PromotionRequest, PromotionStatsDto, PromotionStatus } from "../types/backend.types";
import { addDays, dateRange, todayIso } from "../utils/formatters";
import { ensureHotelBookings } from "./partnerBookingApi";
import { mockDelay, PARTNER_USE_MOCK, PartnerApiError, partnerRequest } from "./partnerHttp";
import { assertOwnsHotel, nextMockId, updateMockDb, type PartnerMockDb } from "./partnerMockDb";

/** Lỗi gắn với một trường của form khuyến mãi */
export class PromotionFieldError extends PartnerApiError {
  field: keyof PromotionRequest;

  constructor(field: keyof PromotionRequest, message: string) {
    super(message, 400);
    this.name = "PromotionFieldError";
    this.field = field;
  }
}

export const CODE_PATTERN = /^[A-Z0-9]{4,20}$/;

/** Trạng thái hiển thị: không lưu DB, tính từ ngày + active + lượt dùng */
export const promotionStatus = (promotion: Omit<PromotionDto, "status">, today: string): PromotionStatus => {
  if (promotion.endDate < today) return "EXPIRED";
  if (promotion.usageLimit !== null && promotion.usedCount >= promotion.usageLimit) return "EXHAUSTED";
  if (!promotion.active) return "PAUSED";
  if (promotion.startDate > today) return "SCHEDULED";
  return "RUNNING";
};

const withStatus = (promotion: Omit<PromotionDto, "status">): PromotionDto => ({ ...structuredClone(promotion), status: promotionStatus(promotion, todayIso()) });

const ensureHotelPromotions = (db: PartnerMockDb, hotelId: number) => {
  if (db.promotionHotels.includes(hotelId)) return;
  db.promotionHotels.push(hotelId);
  db.promotions.push(...generateHotelPromotions(hotelId, db.roomTypes.filter((item) => item.hotelId === hotelId), hotelId * 1000 + 600));
};

const findOwned = (db: PartnerMockDb, promotionId: number) => {
  const promotion = db.promotions.find((item) => item.id === promotionId);
  if (!promotion) throw new PartnerApiError("Không tìm thấy chương trình khuyến mãi.", 404);
  assertOwnsHotel(promotion.hotelId);
  return promotion;
};

/** Kiểm tra giống backend; field error để form đưa người dùng về đúng ô */
const validate = (db: PartnerMockDb, hotelId: number, request: PromotionRequest, current?: Omit<PromotionDto, "status">) => {
  const today = todayIso();
  const name = request.name.trim();
  if (name.length < 3 || name.length > 60) throw new PromotionFieldError("name", "Tên chương trình từ 3 đến 60 ký tự.");
  if (!CODE_PATTERN.test(request.code)) throw new PromotionFieldError("code", "Mã gồm 4–20 chữ in hoa hoặc số, không dấu, không khoảng trắng.");
  if (request.code.startsWith("MEGO")) throw new PromotionFieldError("code", "Tiền tố MEGO dành cho mã của sàn.");
  if (current && current.usedCount > 0 && current.code !== request.code) throw new PromotionFieldError("code", "Mã đã có khách sử dụng, không thể đổi.");
  if (db.promotions.some((item) => item.hotelId === hotelId && item.id !== current?.id && item.code === request.code)) {
    throw new PromotionFieldError("code", `Mã ${request.code} đã tồn tại ở khách sạn này.`);
  }
  if (request.type === "PERCENT" && (!Number.isInteger(request.value) || request.value < 1 || request.value > 90)) throw new PromotionFieldError("value", "Phần trăm giảm từ 1 đến 90.");
  if (request.type === "FIXED_AMOUNT" && (!Number.isInteger(request.value) || request.value < 10_000 || request.value > 50_000_000)) throw new PromotionFieldError("value", "Số tiền giảm từ 10.000 ₫ đến 50.000.000 ₫.");
  if (request.maxDiscount !== null && (request.type !== "PERCENT" || request.maxDiscount < 10_000)) throw new PromotionFieldError("maxDiscount", "Giảm tối đa chỉ áp dụng cho giảm theo %, tối thiểu 10.000 ₫.");
  if (request.minOrderAmount !== null && request.minOrderAmount < 0) throw new PromotionFieldError("minOrderAmount", "Giá trị đơn tối thiểu không âm.");
  if (request.type === "FIXED_AMOUNT" && request.minOrderAmount !== null && request.minOrderAmount <= request.value) {
    throw new PromotionFieldError("minOrderAmount", "Đơn tối thiểu phải lớn hơn số tiền giảm.");
  }
  if (!Number.isInteger(request.minNights) || request.minNights < 1 || request.minNights > 30) throw new PromotionFieldError("minNights", "Số đêm tối thiểu từ 1 đến 30.");
  if (!request.startDate || !request.endDate || request.startDate > request.endDate) throw new PromotionFieldError("endDate", "Ngày kết thúc phải sau ngày bắt đầu.");
  if (request.endDate < today) throw new PromotionFieldError("endDate", "Ngày kết thúc không được ở quá khứ.");
  if (dateRange(request.startDate, request.endDate).length > 366) throw new PromotionFieldError("endDate", "Thời gian hiệu lực tối đa 366 ngày.");
  if (!request.weekdays.length) throw new PromotionFieldError("weekdays", "Chọn ít nhất một thứ áp dụng.");
  const ownRoomTypes = new Set(db.roomTypes.filter((item) => item.hotelId === hotelId).map((item) => item.id));
  if (request.roomTypeIds.some((id) => !ownRoomTypes.has(id))) throw new PromotionFieldError("roomTypeIds", "Hạng phòng không thuộc khách sạn.");
  if (request.usageLimit !== null && (!Number.isInteger(request.usageLimit) || request.usageLimit < Math.max(1, current?.usedCount ?? 0))) {
    throw new PromotionFieldError("usageLimit", current?.usedCount ? `Giới hạn không nhỏ hơn số lượt đã dùng (${current.usedCount}).` : "Giới hạn lượt dùng tối thiểu 1.");
  }
};

const normalize = (request: PromotionRequest): PromotionRequest => ({
  ...request,
  name: request.name.trim().replace(/\s+/g, " "),
  code: request.code.trim().toUpperCase(),
  weekdays: [...new Set(request.weekdays)].sort((a, b) => a - b),
  roomTypeIds: [...new Set(request.roomTypeIds)].sort((a, b) => a - b),
});

export const partnerPromotionApi = {
  /** GET /api/partner/hotels/{hotelId}/promotions */
  async list(hotelId: number): Promise<PromotionDto[]> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", `/partner/hotels/${hotelId}/promotions`, "Không tải được khuyến mãi.");
    await mockDelay(350);
    assertOwnsHotel(hotelId);
    return updateMockDb((db) => {
      ensureHotelPromotions(db, hotelId);
      return db.promotions.filter((item) => item.hotelId === hotelId).map(withStatus).sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    });
  },

  /** GET /api/partner/hotels/{hotelId}/promotions/stats : số liệu 30 ngày qua tính từ đơn có mã */
  async stats(hotelId: number): Promise<PromotionStatsDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", `/partner/hotels/${hotelId}/promotions/stats`, "Không tải được thống kê khuyến mãi.");
    await mockDelay(250);
    assertOwnsHotel(hotelId);
    return updateMockDb((db) => {
      ensureHotelPromotions(db, hotelId);
      ensureHotelBookings(db, hotelId);
      const today = todayIso();
      const promotions = db.promotions.filter((item) => item.hotelId === hotelId);
      const codes = new Set(promotions.map((item) => item.code));
      const since = addDays(today, -30);
      const bookings = db.bookings.filter((item) =>
        item.hotelId === hotelId && item.voucherCode && codes.has(item.voucherCode) && item.status !== "CANCELLED" && item.createdAt.slice(0, 10) >= since);
      return {
        total: promotions.length,
        running: promotions.filter((item) => promotionStatus(item, today) === "RUNNING").length,
        totalRedemptions: promotions.reduce((sum, item) => sum + item.usedCount, 0),
        bookingsWithCode: bookings.length,
        revenueWithCode: bookings.reduce((sum, item) => sum + item.totalAmount, 0),
        // Chỉ phần giảm do mã của khách sạn (không gồm ưu đãi hạng thành viên của MeGo)
        discountGiven: bookings.reduce((sum, item) => {
          const promotion = promotions.find((entry) => entry.code === item.voucherCode);
          if (!promotion) return sum;
          const byRule = promotion.type === "PERCENT"
            ? Math.min(Math.round((item.roomAmount * promotion.value) / 100), promotion.maxDiscount ?? Number.POSITIVE_INFINITY)
            : promotion.value;
          return sum + Math.min(byRule, item.discountAmount);
        }, 0),
      };
    });
  },

  /** POST /api/partner/hotels/{hotelId}/promotions */
  async create(hotelId: number, request: PromotionRequest): Promise<PromotionDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/hotels/${hotelId}/promotions`, "Không tạo được khuyến mãi.", request);
    await mockDelay(550);
    assertOwnsHotel(hotelId);
    return updateMockDb((db) => {
      ensureHotelPromotions(db, hotelId);
      const data = normalize(request);
      validate(db, hotelId, data);
      const promotion = { ...data, id: nextMockId(db), hotelId, scope: "PARTNER" as const, usedCount: 0, active: true, createdAt: new Date().toISOString() };
      db.promotions.push(promotion);
      return withStatus(promotion);
    });
  },

  /** PUT /api/partner/promotions/{id} */
  async update(promotionId: number, request: PromotionRequest): Promise<PromotionDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("put", `/partner/promotions/${promotionId}`, "Không lưu được khuyến mãi.", request);
    await mockDelay(500);
    return updateMockDb((db) => {
      const promotion = findOwned(db, promotionId);
      if (promotion.endDate < todayIso()) throw new PartnerApiError("Chương trình đã kết thúc, không thể sửa.", 400);
      const data = normalize(request);
      validate(db, promotion.hotelId, data, promotion);
      Object.assign(promotion, data);
      return withStatus(promotion);
    });
  },

  /** PATCH /api/partner/promotions/{id}/active  body: { active } */
  async setActive(promotionId: number, active: boolean): Promise<PromotionDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("patch", `/partner/promotions/${promotionId}/active`, "Không cập nhật được trạng thái.", { active });
    await mockDelay(300);
    return updateMockDb((db) => {
      const promotion = findOwned(db, promotionId);
      if (promotion.endDate < todayIso()) throw new PartnerApiError("Chương trình đã kết thúc.", 400);
      promotion.active = active;
      return withStatus(promotion);
    });
  },

  /** DELETE /api/partner/promotions/{id} : chỉ khi chưa có lượt dùng (đã dùng thì tạm dừng thay vì xóa) */
  async remove(promotionId: number): Promise<void> {
    if (!PARTNER_USE_MOCK) return partnerRequest("delete", `/partner/promotions/${promotionId}`, "Không xóa được khuyến mãi.");
    await mockDelay(350);
    updateMockDb((db) => {
      const promotion = findOwned(db, promotionId);
      if (promotion.usedCount > 0) throw new PartnerApiError("Mã đã có khách sử dụng nên không xóa được, hãy tạm dừng chương trình.", 400);
      db.promotions = db.promotions.filter((item) => item.id !== promotionId);
    });
  },
};

export default partnerPromotionApi;
