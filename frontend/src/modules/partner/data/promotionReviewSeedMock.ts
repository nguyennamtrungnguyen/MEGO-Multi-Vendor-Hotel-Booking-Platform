/**
 * Khuyến mãi & đánh giá mock (backend mới có enum VoucherType/VoucherScope/ReviewStatus).
 * Sinh cố định theo khách sạn, tương đối với hôm nay. Đánh giá ưu tiên gắn với đơn COMPLETED
 * thật trong mock đặt phòng; phần còn lại là lượt lưu trú cũ (đơn đã lưu trữ, bookingId = null).
 */

import type { BookingDto, MemberTierCode, PromotionDto, ReviewDto, RoomTypeDto, TravelType } from "../types/backend.types";
import { addDays, todayIso } from "../utils/formatters";
import { noise } from "./partnerOpsSeedMock";

type PromotionSeed = Omit<PromotionDto, "id" | "hotelId" | "scope" | "createdAt" | "status" | "startDate" | "endDate"> & { startOffset: number; endOffset: number };

const PROMOTION_SEEDS = (roomTypes: RoomTypeDto[]): PromotionSeed[] => [
  { name: "Thu vàng – giảm 10% mọi hạng phòng", code: "THUVANG10", type: "PERCENT", value: 10, maxDiscount: 500_000, minNights: 1, minOrderAmount: null, roomTypeIds: [], startOffset: -30, endOffset: 60, weekdays: [1, 2, 3, 4, 5, 6, 7], usageLimit: 300, usedCount: 112, active: true },
  { name: "Cuối tuần thư giãn", code: "WEEKEND15", type: "PERCENT", value: 15, maxDiscount: 400_000, minNights: 2, minOrderAmount: null, roomTypeIds: [], startOffset: -10, endOffset: 80, weekdays: [5, 6, 7], usageLimit: 200, usedCount: 64, active: true },
  { name: "Đặt sớm – giảm thẳng 300.000 ₫", code: "EARLYBIRD", type: "FIXED_AMOUNT", value: 300_000, maxDiscount: null, minNights: 2, minOrderAmount: 3_000_000, roomTypeIds: [], startOffset: 3, endOffset: 120, weekdays: [1, 2, 3, 4, 5, 6, 7], usageLimit: 100, usedCount: 0, active: true },
  { name: "Nâng tầm hạng cao cấp", code: "SUITE20", type: "PERCENT", value: 20, maxDiscount: 1_000_000, minNights: 1, minOrderAmount: null, roomTypeIds: roomTypes.slice(-1).map((item) => item.id), startOffset: -20, endOffset: 40, weekdays: [1, 2, 3, 4, 5, 6, 7], usageLimit: 50, usedCount: 18, active: false },
  { name: "Flash sale 48 giờ", code: "FLASH500K", type: "FIXED_AMOUNT", value: 500_000, maxDiscount: null, minNights: 1, minOrderAmount: 2_000_000, roomTypeIds: [], startOffset: -5, endOffset: 5, weekdays: [1, 2, 3, 4, 5, 6, 7], usageLimit: 20, usedCount: 20, active: true },
  { name: "Hè rực rỡ", code: "SUMMER25", type: "PERCENT", value: 25, maxDiscount: 600_000, minNights: 2, minOrderAmount: null, roomTypeIds: [], startOffset: -150, endOffset: -40, weekdays: [1, 2, 3, 4, 5, 6, 7], usageLimit: 150, usedCount: 141, active: true },
];

export const generateHotelPromotions = (hotelId: number, roomTypes: RoomTypeDto[], firstId: number): Omit<PromotionDto, "status">[] => {
  const today = todayIso();
  return PROMOTION_SEEDS(roomTypes).map(({ startOffset, endOffset, ...seed }, index) => ({
    ...seed,
    id: firstId + index,
    hotelId,
    scope: "PARTNER",
    startDate: addDays(today, startOffset),
    endDate: addDays(today, endOffset),
    createdAt: new Date(`${addDays(today, startOffset - 7)}T09:00:00`).toISOString(),
  }));
};

// ─── Đánh giá ────────────────────────────────────────────────────────────────

const NAMES = ["Nguyễn Thảo My", "Trần Quốc Bảo", "Lê Hoài An", "Phạm Gia Huy", "Đỗ Minh Châu", "Vũ Khánh Linh", "Hoàng Đức Anh", "Bùi Ngọc Hân", "David Harrison", "Emma Wilson", "Kim Min-ji", "Ngô Thanh Tùng"];
const TRAVEL: TravelType[] = ["COUPLE", "FAMILY", "BUSINESS", "SOLO", "FRIENDS"];

const POSITIVE_VI: Array<[string, string]> = [
  ["Kỳ nghỉ tuyệt vời", "Phòng sạch sẽ, view biển rất đẹp. Buffet sáng đa dạng, nhân viên lễ tân hỗ trợ rất nhiệt tình. Chắc chắn sẽ quay lại."],
  ["Đáng đồng tiền", "Vị trí thuận tiện, đi bộ ra biển vài phút. Phòng rộng, giường êm, cách âm tốt. Hồ bơi tầng thượng rất đáng trải nghiệm."],
  ["Dịch vụ chu đáo", "Nhân viên thân thiện, chuẩn bị phòng đúng yêu cầu đặt trước. Khu hồ bơi và phòng gym sạch sẽ, mở cửa sớm."],
  ["Phục vụ chuyên nghiệp", "Nhận phòng nhanh, được nâng hạng phòng miễn phí. Nhà hàng đồ ăn ngon, giá hợp lý so với chất lượng."],
];
const MIXED_VI: Array<[string, string]> = [
  ["Tốt nhưng còn vài điểm cần cải thiện", "Phòng đẹp, sạch nhưng thang máy giờ cao điểm chờ khá lâu. Bữa sáng ổn, tuy nhiên khu vực ăn sáng hơi đông sau 8 giờ."],
  ["Ổn so với giá", "Vị trí tốt, nhân viên dễ thương. Điều hòa phòng hơi ồn về đêm, mong khách sạn kiểm tra lại."],
];
const NEGATIVE_VI: Array<[string, string]> = [
  ["Không như kỳ vọng", "Phòng có mùi ẩm, khăn tắm chưa sạch. Gọi lễ tân hai lần mới có người lên xử lý. Rất thất vọng với khách sạn 5 sao."],
  ["Trải nghiệm nhận phòng tệ", "Đến đúng giờ nhưng phải chờ hơn 1 tiếng mới có phòng, không được giải thích rõ ràng. Phòng được giao khác hạng đã đặt."],
];
const POSITIVE_EN: Array<[string, string]> = [
  ["Exceptional ocean views", "The suite was immaculate and the balcony view was breathtaking. Staff were attentive and the concierge arranged a great day tour for us."],
];
const MIXED_EN: Array<[string, string]> = [
  ["Great stay, crowded breakfast", "Beautiful room and friendly staff. The breakfast lounge gets overcrowded at peak hours and we waited 10 minutes for coffee."],
];

const REPLIES = {
  positive: (name: string) => `Cảm ơn anh/chị ${name} đã dành thời gian chia sẻ. Đội ngũ rất vui khi kỳ nghỉ của anh/chị trọn vẹn và mong sớm được đón tiếp anh/chị quay lại!`,
  mixed: (name: string) => `Cảm ơn anh/chị ${name} đã góp ý chân thành. Khách sạn đã ghi nhận và đang điều chỉnh để phục vụ tốt hơn trong lần tới.`,
  negative: (name: string) => `Khách sạn thành thật xin lỗi anh/chị ${name} về trải nghiệm chưa tốt. Bộ phận chăm sóc khách hàng sẽ liên hệ trực tiếp để hỗ trợ anh/chị.`,
};

const pick = <T,>(list: T[], r: number): T => list[Math.floor(r * list.length) % list.length];
const clamp = (value: number) => Math.max(1, Math.min(5, Math.round(value * 10) / 10));

/** Phân bố lệch về 5 sao cho gần điểm trung bình thật của khách sạn (~4,8) */
const ratingFor = (r: number) => (r < 0.74 ? 5 : r < 0.93 ? 4 : r < 0.98 ? 3 : 2);

const PHOTO_IDS = ["photo-1566073771259-6a8506099945", "photo-1582719478250-c89cae4dc85b", "photo-1540555700478-4be289fbecef", "photo-1571896349842-33c89424de2d"];
const photo = (id: string) => `https://images.unsplash.com/${id}?auto=format&fit=crop&w=600&q=70`;

const TOTAL_REVIEWS = 32;

export const generateHotelReviews = (hotelId: number, roomTypes: RoomTypeDto[], bookings: BookingDto[], firstId: number): ReviewDto[] => {
  const today = todayIso();
  const now = Date.now();
  const completed = bookings.filter((item) => item.hotelId === hotelId && item.status === "COMPLETED").sort((a, b) => b.checkOut.localeCompare(a.checkOut));
  const activeTypes = roomTypes.filter((item) => item.active);
  if (!activeTypes.length) return [];

  return Array.from({ length: TOTAL_REVIEWS }, (_, index): ReviewDto => {
    const r = (salt: number) => noise(hotelId * 977 + index, salt);
    const booking = completed[index];
    const roomType = booking ? activeTypes.find((item) => item.id === booking.roomTypeId) ?? activeTypes[0] : pick(activeTypes, r(1));
    const nights = booking?.nights ?? 1 + Math.floor(r(2) * 3);
    const stayTo = booking?.checkOut ?? addDays(today, -(12 + Math.floor(r(3) * 75)));
    const stayFrom = booking?.checkIn ?? addDays(stayTo, -nights);
    // Đánh giá gửi 0–2 ngày sau khi trả phòng (không vượt hiện tại)
    const createdMs = Math.min(now - 3_600_000 * (1 + index % 5), new Date(`${addDays(stayTo, Math.floor(r(4) * 3))}T${String(9 + Math.floor(r(5) * 12)).padStart(2, "0")}:15:00`).getTime());
    const createdAt = new Date(createdMs).toISOString();
    const ageHours = (now - createdMs) / 3_600_000;

    const rating = index === 3 ? 2 : index === 7 ? 1 : ratingFor(r(6));
    const english = r(7) > 0.85;
    const band = rating >= 5 ? "positive" : rating >= 3 ? "mixed" : "negative";
    const [title, content] = band === "positive"
      ? pick(english ? POSITIVE_EN : POSITIVE_VI, r(8))
      : band === "mixed" ? pick(english ? MIXED_EN : MIXED_VI, r(8)) : pick(NEGATIVE_VI, r(8));
    const guestName = booking?.guestName ?? pick(NAMES, r(9));
    const tierRoll = r(10);
    const memberTier: MemberTierCode | null = booking?.memberTier ?? (tierRoll > 0.85 ? "DIAMOND" : tierRoll > 0.65 ? "GOLD" : tierRoll > 0.4 ? "SILVER" : null);
    const crit = (salt: number) => clamp(rating + (r(salt) - 0.55) * 1.2);
    // Mới (< 48h) phần lớn chưa trả lời; cũ hơn thì 90% đã trả lời
    const replied = ageHours > 48 ? r(11) < 0.9 : r(11) < 0.25;
    const repliedAt = replied ? new Date(createdMs + (2 + r(12) * 30) * 3_600_000).toISOString() : null;
    const reported = index === 7;

    return {
      id: firstId + index,
      hotelId,
      bookingId: booking?.id ?? null,
      bookingCode: booking?.code ?? `MG-${String(hotelId).padStart(2, "0")}${String(8100 + index * 53).padStart(4, "0")}`,
      roomTypeId: roomType.id,
      roomTypeName: roomType.name,
      guestName,
      memberTier,
      travelType: pick(TRAVEL, r(13)),
      stayFrom,
      stayTo,
      rating,
      criteria: { cleanliness: crit(14), service: crit(15), amenities: crit(16), location: clamp(rating + 0.3), value: crit(17) },
      title,
      content,
      language: english ? "en" : "vi",
      photoUrls: r(18) > 0.72 ? [roomType.images[0]?.url ?? photo(PHOTO_IDS[0]), photo(pick(PHOTO_IDS, r(19))), photo(pick(PHOTO_IDS, r(20)))].slice(0, 2 + Math.floor(r(21) * 2)) : [],
      createdAt,
      status: reported ? "REPORTED" : "VISIBLE",
      reply: replied && repliedAt && new Date(repliedAt).getTime() < now && !reported
        ? { content: REPLIES[band](guestName.split(" ").slice(-1)[0] ?? guestName), repliedAt, repliedBy: "Ban quản lý khách sạn" }
        : null,
      report: reported ? { reason: "OTHER", note: "Nội dung sai sự thật: sự cố đã được xử lý và hoàn tiền 1 đêm ngay trong kỳ lưu trú.", reportedAt: new Date(createdMs + 5 * 3_600_000).toISOString() } : null,
    };
  });
};
