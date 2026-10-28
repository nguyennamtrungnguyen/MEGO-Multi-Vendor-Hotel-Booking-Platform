/**
 * Đơn đặt phòng mock cho cổng Partner (backend chưa có bảng booking).
 * Sinh cố định theo khách sạn, tính tương đối với hôm nay để luôn có:
 *  - khách đến / đi hôm nay, khách đang ở (gán buồng thật của hạng phòng);
 *  - đơn quá giờ nhận phòng (để ghi No-show) và yêu cầu hủy chờ duyệt;
 *  - lịch sử đơn hoàn tất / đã hủy / No-show.
 */

import type {
  BookingChannel,
  BookingDto,
  BookingEventDto,
  BookingStatus,
  CancellationDto,
  HotelPolicyDto,
  MemberTierCode,
  PaymentMethod,
  RoomDto,
  RoomTypeDto,
} from "../types/backend.types";
import { addDays, todayIso } from "../utils/formatters";
import { noise } from "./partnerOpsSeedMock";

const LAST_NAMES = ["Nguyễn", "Trần", "Lê", "Phạm", "Hoàng", "Vũ", "Đặng", "Bùi", "Đỗ", "Hồ", "Ngô", "Dương"];
const MIDDLE_NAMES = ["Văn", "Thị", "Minh", "Thu", "Quốc", "Ngọc", "Hoài", "Đức", "Thanh", "Gia"];
const FIRST_NAMES = ["An", "Bình", "Châu", "Dũng", "Giang", "Hà", "Khánh", "Linh", "Mai", "Nam", "Phúc", "Quân", "Sơn", "Trang", "Tuấn", "Vy", "Yến", "Long"];
const PHONE_PREFIXES = ["090", "091", "093", "097", "098", "035", "038", "086", "070", "077"];

const SPECIAL_REQUESTS: Array<[string, string[]]> = [
  ["Gia đình có bé nhỏ, nhờ khách sạn chuẩn bị nôi em bé giúp mình.", ["Cần nôi em bé"]],
  ["Chuyến bay hạ cánh 13:45, mong được nhận phòng sớm nếu còn phòng.", ["Nhận phòng sớm"]],
  ["Kỷ niệm ngày cưới, nếu được xin phòng tầng cao và trang trí nhẹ.", ["Tầng cao", "Kỷ niệm"]],
  ["Phòng không hút thuốc, gối mềm giúp mình.", ["Phòng không hút thuốc"]],
  ["Cần xuất hóa đơn công ty, sẽ gửi thông tin khi nhận phòng.", ["Hóa đơn công ty"]],
];

const CANCEL_REASONS = [
  "Gia đình có việc đột xuất nên không thể đi đúng lịch.",
  "Chuyến bay bị hủy, chưa đặt được chuyến thay thế.",
  "Đổi kế hoạch công tác, muốn hủy để đặt lại ngày khác.",
  "Đặt nhầm ngày, xin hủy đơn này.",
];

const pick = <T,>(list: T[], r: number): T => list[Math.floor(r * list.length) % list.length];

const slug = (value: string) =>
  value.normalize("NFD").replace(/\p{M}/gu, "").replace(/đ/g, "d").replace(/Đ/g, "D").toLowerCase().replace(/\s+/g, ".");

/** ISO datetime tại ngày `date` lúc `time` (giờ địa phương) */
const at = (date: string, time: string) => new Date(`${date}T${time}:00`).toISOString();

interface Scenario {
  checkInOffset: number;
  nights: number;
  status: BookingStatus;
  pendingCancel?: boolean;
}

/** 16 kịch bản cố định đầu tiên để màn nào cũng có dữ liệu; các đơn sau sinh ngẫu nhiên theo ngày. */
const FIXED_SCENARIOS: Scenario[] = [
  { checkInOffset: 0, nights: 2, status: "CONFIRMED" },
  { checkInOffset: 0, nights: 3, status: "CONFIRMED" },
  { checkInOffset: 0, nights: 1, status: "CONFIRMED" },
  { checkInOffset: -2, nights: 2, status: "CHECKED_IN" },
  { checkInOffset: -1, nights: 1, status: "CHECKED_IN" },
  { checkInOffset: -1, nights: 3, status: "CHECKED_IN" },
  { checkInOffset: -2, nights: 4, status: "CHECKED_IN" },
  { checkInOffset: -1, nights: 2, status: "CONFIRMED" },
  { checkInOffset: -1, nights: 1, status: "CONFIRMED" },
  // Hủy sát ngày đến → rơi vào khung phạt của mọi khách sạn mẫu (freeCancelBeforeHours ≥ 24)
  { checkInOffset: 0, nights: 2, status: "CONFIRMED", pendingCancel: true },
  { checkInOffset: 2, nights: 3, status: "CONFIRMED", pendingCancel: true },
  { checkInOffset: 6, nights: 2, status: "CONFIRMED", pendingCancel: true },
  { checkInOffset: 3, nights: 2, status: "PENDING_PAYMENT" },
  { checkInOffset: -4, nights: 2, status: "NO_SHOW" },
  { checkInOffset: 4, nights: 1, status: "CANCELLED" },
  { checkInOffset: -3, nights: 1, status: "COMPLETED" },
];

const RANDOM_COUNT = 30;

const statusForDates = (checkIn: string, checkOut: string, today: string, r: number): BookingStatus => {
  if (checkOut <= today) return r > 0.9 ? "CANCELLED" : r > 0.85 ? "NO_SHOW" : "COMPLETED";
  if (checkIn <= today) return "CHECKED_IN";
  if (r < 0.08) return "PENDING_PAYMENT";
  return r > 0.92 ? "CANCELLED" : "CONFIRMED";
};

export interface BookingSeedContext {
  hotelId: number;
  roomTypes: RoomTypeDto[];
  rooms: RoomDto[];
  policy: HotelPolicyDto | null;
  firstId: number;
}

/** Sinh đơn cho 1 khách sạn. Trả về đơn + id buồng cần chuyển sang OCCUPIED (khách đang ở). */
export const generateHotelBookings = ({ hotelId, roomTypes, rooms, policy, firstId }: BookingSeedContext): { bookings: BookingDto[]; occupiedRoomIds: number[] } => {
  const today = todayIso();
  const usedRooms = new Set<number>();
  const occupiedRoomIds: number[] = [];
  const activeTypes = roomTypes.filter((item) => item.active);
  if (!activeTypes.length) return { bookings: [], occupiedRoomIds };

  const scenarios: Scenario[] = [
    ...FIXED_SCENARIOS,
    ...Array.from({ length: RANDOM_COUNT }, (_, index) => {
      const r = noise(hotelId * 31 + index, 7);
      const checkInOffset = Math.floor(r * 50) - 28;
      const nights = 1 + Math.floor(noise(index, hotelId * 17) * 4);
      const checkIn = addDays(today, checkInOffset);
      return { checkInOffset, nights, status: statusForDates(checkIn, addDays(checkIn, nights), today, noise(hotelId, index * 13)) };
    }),
  ];

  const bookings = scenarios.map((scenario, index): BookingDto => {
    const r = (salt: number) => noise(hotelId * 1000 + index, salt);
    const roomType = pick(activeTypes, r(1));
    const checkIn = addDays(today, scenario.checkInOffset);
    const checkOut = addDays(checkIn, scenario.nights);
    const fullName = `${pick(LAST_NAMES, r(2))} ${pick(MIDDLE_NAMES, r(3))} ${pick(FIRST_NAMES, r(4))}`;
    const tierRoll = r(5);
    const memberTier: MemberTierCode | null = tierRoll > 0.9 ? "DIAMOND" : tierRoll > 0.75 ? "GOLD" : tierRoll > 0.55 ? "SILVER" : tierRoll > 0.35 ? "BRONZE" : null;
    const channel: BookingChannel = r(6) > 0.92 ? "WALK_IN" : r(6) > 0.5 ? "MEGO_APP" : "MEGO_WEB";
    const payAtHotelAllowed = policy?.allowPayAtHotel ?? false;
    const paymentRoll = r(7);
    const paymentMethod: PaymentMethod = channel === "WALK_IN" || (payAtHotelAllowed && paymentRoll > 0.7) ? "PAY_AT_HOTEL" : paymentRoll > 0.55 ? "BANK_TRANSFER" : "VNPAY";

    const roomAmount = roomType.basePrice * scenario.nights;
    // Mã khuyến mãi của khách sạn (seed trong promotionReviewSeedMock: THUVANG10 giảm 10%)
    const voucherCode = r(8) > 0.82 ? "THUVANG10" : null;
    const tierPercent = memberTier === "DIAMOND" ? 10 : memberTier === "GOLD" ? 5 : 0;
    const discountAmount = Math.round((roomAmount * ((voucherCode ? 10 : 0) + tierPercent)) / 100 / 1000) * 1000;
    const totalAmount = roomAmount - discountAmount;
    // Thời điểm đặt: vài ngày trước ngày đến nhưng không bao giờ ở tương lai (đơn của tháng sau đặt từ hôm nay trở về trước)
    const plannedCreatedAt = new Date(at(addDays(checkIn, -(2 + Math.floor(r(9) * 20))), "10:15")).getTime();
    const createdAt = new Date(Math.min(plannedCreatedAt, Date.now() - (1 + Math.floor(r(20) * 70)) * 3_600_000)).toISOString();

    const prepaid = paymentMethod !== "PAY_AT_HOTEL" && scenario.status !== "PENDING_PAYMENT";
    let paidAmount = prepaid ? totalAmount : 0;
    let paymentStatus: BookingDto["paymentStatus"] = prepaid ? "SUCCESS" : "PENDING";
    const history: BookingEventDto[] = [{ at: createdAt, actor: "Khách hàng", message: `Đặt ${roomType.name}, ${scenario.nights} đêm qua ${channel === "WALK_IN" ? "quầy lễ tân" : "MeGo"}.` }];
    if (prepaid) history.push({ at: createdAt, actor: "Hệ thống", message: `Thanh toán thành công ${totalAmount.toLocaleString("vi-VN")} ₫ qua ${paymentMethod === "VNPAY" ? "VNPAY" : "chuyển khoản"}.` });
    if (scenario.status !== "PENDING_PAYMENT") history.push({ at: createdAt, actor: "Hệ thống", message: "Đơn được xác nhận tự động." });

    let roomId: number | null = null;
    let roomNumber: string | null = null;
    let checkedInAt: string | null = null;
    let checkedOutAt: string | null = null;
    let noShowAt: string | null = null;
    let cancellation: CancellationDto | null = null;

    if (scenario.status === "CHECKED_IN" || scenario.status === "COMPLETED") {
      // Ưu tiên buồng đang "Có khách" trong seed để giữ lại buồng trống cho khách đến hôm nay
      const candidates = rooms
        .filter((item) => item.roomTypeId === roomType.id && !usedRooms.has(item.id) && item.status !== "MAINTENANCE")
        .sort((a, b) => Number(b.status === "OCCUPIED") - Number(a.status === "OCCUPIED"));
      const room = scenario.status === "COMPLETED" ? candidates[candidates.length - 1] : candidates[0];
      if (room) {
        usedRooms.add(room.id);
        roomId = room.id;
        roomNumber = room.roomNumber;
        if (scenario.status === "CHECKED_IN") occupiedRoomIds.push(room.id);
      }
      checkedInAt = at(checkIn, "14:20");
      history.push({ at: checkedInAt, actor: "Lễ tân", message: `Nhận phòng${roomNumber ? `, buồng ${roomNumber}` : ""}.` });
    }
    if (scenario.status === "COMPLETED") {
      checkedOutAt = at(checkOut, "11:30");
      paidAmount = totalAmount;
      paymentStatus = "SUCCESS";
      history.push({ at: checkedOutAt, actor: "Lễ tân", message: "Trả phòng, đã thanh toán đủ." });
    }
    if (scenario.status === "NO_SHOW") {
      noShowAt = at(addDays(checkIn, 1), "08:00");
      history.push({ at: noShowAt, actor: "Lễ tân", message: "Ghi nhận No-show: khách không đến nhận phòng." });
    }
    if (scenario.status === "CANCELLED") {
      const requestedAt = at(addDays(checkIn, -5), "09:00");
      const decidedAt = at(addDays(checkIn, -5), "11:00");
      cancellation = {
        requestedAt, reason: pick(CANCEL_REASONS, r(10)), status: "APPROVED",
        penaltyAmount: 0, refundAmount: paidAmount, refundStatus: paidAmount ? "PROCESSED" : null,
        decidedAt, note: "Hủy trong thời gian miễn phí.",
      };
      if (paidAmount) paymentStatus = "REFUNDED";
      history.push({ at: requestedAt, actor: "Khách hàng", message: "Gửi yêu cầu hủy đơn." }, { at: decidedAt, actor: "Hệ thống", message: "Duyệt hủy miễn phí, hoàn toàn bộ." });
    }
    if (scenario.pendingCancel) {
      const requestedAt = new Date(Date.now() - (2 + Math.floor(r(11) * 18)) * 3_600_000).toISOString();
      cancellation = { requestedAt, reason: pick(CANCEL_REASONS, r(12)), status: "PENDING", penaltyAmount: null, refundAmount: null, refundStatus: null, decidedAt: null, note: null };
      history.push({ at: requestedAt, actor: "Khách hàng", message: "Gửi yêu cầu hủy đơn, chờ khách sạn duyệt." });
    }

    const [specialRequest, requestTags] = r(13) > 0.55 ? pick(SPECIAL_REQUESTS, r(14)) : [null, []];
    const code = `MG-${String(hotelId).padStart(2, "0")}${String(4100 + index * 37).padStart(4, "0")}`;

    return {
      id: firstId + index,
      code,
      hotelId,
      roomTypeId: roomType.id,
      roomTypeName: roomType.name,
      roomCount: 1,
      guestName: fullName,
      guestPhone: `${pick(PHONE_PREFIXES, r(15))}${String(Math.floor(r(16) * 10_000_000)).padStart(7, "0")}`,
      guestEmail: `${slug(fullName)}${index}@gmail.com`,
      memberTier,
      adults: Math.min(roomType.maxAdults, 1 + Math.floor(r(17) * roomType.maxAdults) || 1),
      children: r(18) > 0.7 ? Math.min(roomType.maxChildren, 1) : 0,
      checkIn,
      checkOut,
      nights: scenario.nights,
      channel,
      status: scenario.status,
      paymentMethod,
      paymentStatus,
      totalAmount,
      paidAmount,
      hasPendingCancellation: cancellation?.status === "PENDING",
      overdueArrival: false,
      createdAt,
      roomId,
      roomNumber,
      roomAmount,
      discountAmount,
      voucherCode,
      specialRequest,
      requestTags,
      requestReply: null,
      surcharges: scenario.status === "CHECKED_IN" && r(19) > 0.5
        ? [{ id: firstId * 10 + index, type: "MINIBAR", description: "Nước suối & snack minibar", amount: 80_000, createdAt: at(today, "08:30") }]
        : [],
      cancellation,
      checkedInAt,
      checkedOutAt,
      noShowAt,
      expectedArrival: null,
      history: history.sort((a, b) => a.at.localeCompare(b.at)),
    };
  });

  return { bookings, occupiedRoomIds };
};
