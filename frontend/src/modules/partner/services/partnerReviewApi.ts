import { generateHotelReviews } from "../data/promotionReviewSeedMock";
import type { ReviewCriteria, ReviewDto, ReviewFilter, ReviewListQuery, ReviewPageDto, ReviewReportReason, ReviewSummaryDto } from "../types/backend.types";
import { ensureHotelBookings } from "./partnerBookingApi";
import { mockDelay, PARTNER_USE_MOCK, PartnerApiError, partnerRequest } from "./partnerHttp";
import { assertOwnsHotel, currentUserEmail, updateMockDb, type PartnerMockDb } from "./partnerMockDb";

/** Hạn phản hồi đánh giá (giờ) */
export const REVIEW_SLA_HOURS = 48;
export const REVIEW_WINDOW_DAYS = 90;

const hoursSince = (iso: string) => (Date.now() - new Date(iso).getTime()) / 3_600_000;

const ensureHotelReviews = (db: PartnerMockDb, hotelId: number) => {
  if (db.reviewHotels.includes(hotelId)) return;
  ensureHotelBookings(db, hotelId);
  db.reviewHotels.push(hotelId);
  db.reviews.push(...generateHotelReviews(hotelId, db.roomTypes.filter((item) => item.hotelId === hotelId), db.bookings, hotelId * 1000 + 700));
};

const matchesFilter = (review: ReviewDto, filter: ReviewFilter) => {
  switch (filter) {
    case "UNREPLIED": return !review.reply;
    case "REPLIED": return !!review.reply;
    case "WITH_PHOTOS": return review.photoUrls.length > 0;
    case "NEGATIVE": return review.rating < 3;
    default: return true;
  }
};

const round1 = (value: number) => Math.round(value * 10) / 10;

const summarize = (db: PartnerMockDb, hotelId: number, reviews: ReviewDto[]): ReviewSummaryDto => {
  const hotel = db.hotels.find((item) => item.id === hotelId);
  const count = reviews.length;
  const avg = (pick: (review: ReviewDto) => number) => (count ? round1(reviews.reduce((sum, item) => sum + pick(item), 0) / count) : 0);
  const keys: Array<keyof ReviewCriteria> = ["cleanliness", "service", "amenities", "location", "value"];
  const replied = reviews.filter((item) => item.reply);
  const filters: ReviewFilter[] = ["ALL", "UNREPLIED", "REPLIED", "WITH_PHOTOS", "NEGATIVE"];
  return {
    hotelAvgRating: hotel?.avgRating ?? null,
    hotelReviewCount: hotel?.reviewCount ?? 0,
    windowDays: REVIEW_WINDOW_DAYS,
    count,
    average: avg((item) => item.rating),
    distribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0, ...Object.fromEntries([1, 2, 3, 4, 5].map((star) => [star, reviews.filter((item) => item.rating === star).length])) },
    criteria: Object.fromEntries(keys.map((key) => [key, avg((item) => item.criteria[key])])) as unknown as ReviewCriteria,
    replied: replied.length,
    unreplied: count - replied.length,
    overdue: reviews.filter((item) => !item.reply && item.status !== "REPORTED" && hoursSince(item.createdAt) > REVIEW_SLA_HOURS).length,
    negative: reviews.filter((item) => item.rating < 3).length,
    withPhotos: reviews.filter((item) => item.photoUrls.length).length,
    avgResponseHours: replied.length
      ? round1(replied.reduce((sum, item) => sum + (new Date(item.reply?.repliedAt ?? item.createdAt).getTime() - new Date(item.createdAt).getTime()) / 3_600_000, 0) / replied.length)
      : null,
    counts: Object.fromEntries(filters.map((filter) => [filter, reviews.filter((item) => matchesFilter(item, filter)).length])) as Record<ReviewFilter, number>,
  };
};

const findOwned = (db: PartnerMockDb, reviewId: number) => {
  const review = db.reviews.find((item) => item.id === reviewId);
  if (!review) throw new PartnerApiError("Không tìm thấy đánh giá.", 404);
  assertOwnsHotel(review.hotelId);
  return review;
};

export const partnerReviewApi = {
  /**
   * GET /api/partner/hotels/{hotelId}/reviews?filter=&rating=&roomTypeId=&q=&sort=
   * Trả cả summary (90 ngày gần đây) để KPI và danh sách dùng chung một nguồn.
   */
  async list(hotelId: number, query: ReviewListQuery): Promise<ReviewPageDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", `/partner/hotels/${hotelId}/reviews`, "Không tải được đánh giá.", undefined, { params: query });
    await mockDelay(350);
    assertOwnsHotel(hotelId);
    return updateMockDb((db) => {
      ensureHotelReviews(db, hotelId);
      const windowStart = Date.now() - REVIEW_WINDOW_DAYS * 86_400_000;
      const recent = db.reviews.filter((item) => item.hotelId === hotelId && new Date(item.createdAt).getTime() >= windowStart);
      const keyword = query.q?.trim().toLowerCase().replace(/^#/, "") ?? "";
      const content = recent
        .filter((item) =>
          matchesFilter(item, query.filter) &&
          (!query.rating || item.rating === query.rating) &&
          (!query.roomTypeId || item.roomTypeId === query.roomTypeId) &&
          (!keyword || `${item.guestName} ${item.bookingCode} ${item.title} ${item.content}`.toLowerCase().includes(keyword)))
        .sort((a, b) => {
          if (query.sort === "LOWEST") return a.rating - b.rating || b.createdAt.localeCompare(a.createdAt);
          if (query.sort === "HIGHEST") return b.rating - a.rating || b.createdAt.localeCompare(a.createdAt);
          return query.sort === "OLDEST" ? a.createdAt.localeCompare(b.createdAt) : b.createdAt.localeCompare(a.createdAt);
        });
      return { summary: summarize(db, hotelId, recent), content: structuredClone(content) };
    });
  },

  /** PUT /api/partner/reviews/{id}/reply  body: { content } (tạo mới hoặc sửa phản hồi công khai) */
  async reply(reviewId: number, content: string): Promise<ReviewDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("put", `/partner/reviews/${reviewId}/reply`, "Không gửi được phản hồi.", { content });
    await mockDelay(450);
    return updateMockDb((db) => {
      const review = findOwned(db, reviewId);
      const text = content.trim();
      if (text.length < 10) throw new PartnerApiError("Phản hồi tối thiểu 10 ký tự.", 400);
      if (text.length > 1000) throw new PartnerApiError("Phản hồi tối đa 1.000 ký tự.", 400);
      review.reply = { content: text, repliedAt: new Date().toISOString(), repliedBy: currentUserEmail() || "Ban quản lý khách sạn" };
      return structuredClone(review);
    });
  },

  /** POST /api/partner/reviews/{id}/report  body: { reason, note } → REPORTED, chờ admin kiểm duyệt */
  async report(reviewId: number, reason: ReviewReportReason, note: string): Promise<ReviewDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/reviews/${reviewId}/report`, "Không gửi được báo cáo.", { reason, note });
    await mockDelay(450);
    return updateMockDb((db) => {
      const review = findOwned(db, reviewId);
      if (review.status === "REPORTED") throw new PartnerApiError("Đánh giá này đã được báo cáo, đang chờ MeGo kiểm duyệt.", 400);
      const text = note.trim();
      if (text.length < 10) throw new PartnerApiError("Mô tả lý do báo cáo tối thiểu 10 ký tự.", 400);
      review.status = "REPORTED";
      review.report = { reason, note: text, reportedAt: new Date().toISOString() };
      return structuredClone(review);
    });
  },
};

export default partnerReviewApi;
