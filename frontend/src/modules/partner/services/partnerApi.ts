/**
 * Dashboard & thông báo của cổng Partner.
 * Mock tính từ cùng nguồn với các màn khác (đặt phòng, doanh thu, đánh giá, hỗ trợ, phòng vật lý)
 * để mọi con số trên Tổng quan khớp với màn chi tiết tương ứng.
 */

import { PAYMENT_METHOD_LABELS } from "../components/bookings/bookingMeta";
import { MOCK_OCCUPANCY_TARGET } from "../data/partnerMock";
import type { BookingDto, RoomDto } from "../types/backend.types";
import type { DashboardPeriod, PartnerDashboardData, PartnerDashboardInsights, PartnerNotification, RecentBooking, RoomStatusSummary, UrgentTask } from "../types/partner.types";
import { addDays, dateRange, formatTime, todayIso, toIsoDate } from "../utils/formatters";
import partnerBookingApi from "./partnerBookingApi";
import partnerFinanceApi from "./partnerFinanceApi";
import { mockDelay, PARTNER_USE_MOCK, partnerRequest } from "./partnerHttp";
import { readMockDb } from "./partnerMockDb";
import partnerReviewApi from "./partnerReviewApi";
import partnerRoomApi from "./partnerRoomApi";
import partnerSupportApi from "./partnerSupportApi";

/** Tình trạng phòng hôm nay tính từ bảng inventory_rooms (RoomStatus). */
const summarizeRooms = (rooms: RoomDto[]): RoomStatusSummary => ({
  occupied: rooms.filter((room) => room.status === "OCCUPIED").length,
  vacantReady: rooms.filter((room) => room.status === "AVAILABLE").length,
  cleaning: rooms.filter((room) => room.status === "CLEANING").length,
  maintenance: rooms.filter((room) => room.status === "MAINTENANCE").length,
});

const periodRange = (period: DashboardPeriod, today: string) => {
  if (period === "TODAY") return { from: today, to: today };
  if (period === "LAST_7_DAYS") return { from: addDays(today, -6), to: today };
  return { from: `${today.slice(0, 7)}-01`, to: today };
};

const dayOf = (iso: string | null) => (iso ? toIsoDate(new Date(iso)) : null);

/** Công suất của một ngày = đêm phòng có khách (đang ở / đã ở) / tổng phòng mở bán */
const occupancyOn = (bookings: BookingDto[], date: string, totalRooms: number) => {
  if (!totalRooms) return 0;
  const occupied = bookings
    .filter((item) => (item.status === "CHECKED_IN" || item.status === "COMPLETED") && item.checkIn <= date && item.checkOut > date)
    .reduce((sum, item) => sum + item.roomCount, 0);
  return Math.min(100, Math.round((occupied / totalRooms) * 1000) / 10);
};

const averageOccupancy = (bookings: BookingDto[], from: string, to: string, totalRooms: number) => {
  const days = dateRange(from, to);
  return Math.round((days.reduce((sum, date) => sum + occupancyOn(bookings, date, totalRooms), 0) / days.length) * 10) / 10;
};

const toRecent = (booking: BookingDto, today: string, checkInFrom: string, checkOutUntil: string, bedType: string | null): RecentBooking => {
  const departing = booking.status === "CHECKED_IN" && booking.checkOut === today;
  const stayStatus: RecentBooking["stayStatus"] = departing ? "DEPARTING" : booking.status === "CHECKED_IN" ? "IN_HOUSE" : booking.checkIn === today ? "ARRIVING" : "CONFIRMED";
  return {
    id: booking.id,
    code: booking.code,
    guestName: booking.guestName,
    guestNote: booking.specialRequest ?? "",
    roomType: booking.roomTypeName,
    roomNumber: booking.roomNumber ?? "chưa gán",
    bedInfo: bedType ?? "",
    checkIn: booking.checkIn,
    checkOut: booking.checkOut,
    guests: booking.adults + booking.children,
    totalAmount: booking.totalAmount,
    paymentMethod: PAYMENT_METHOD_LABELS[booking.paymentMethod],
    paymentStatus: booking.paidAmount >= booking.totalAmount ? "PAID" : booking.paymentMethod === "PAY_AT_HOTEL" ? "PAY_AT_HOTEL" : "CARD_GUARANTEE",
    stayStatus,
    expectedTime: stayStatus === "ARRIVING" ? booking.expectedArrival ?? checkInFrom : stayStatus === "DEPARTING" ? checkOutUntil : undefined,
  };
};

/** Thứ tự ưu tiên trên bảng "đơn gần nhất": trả phòng hôm nay → đến hôm nay → đang ở → sắp đến */
const RECENT_ORDER: Record<RecentBooking["stayStatus"], number> = { DEPARTING: 0, ARRIVING: 1, IN_HOUSE: 2, CONFIRMED: 3 };

export const partnerApi = {
  /**
   * GET /api/partner/hotels/{id}/dashboard/insights?period= : hôm nay cần làm gì, hiệu suất, khách và đơn, chất lượng.
   * Chế độ mock không có nguồn cho các số liệu này nên trả null (giao diện ẩn các mục mới).
   */
  async getDashboardInsights(hotelId: number, period: DashboardPeriod): Promise<PartnerDashboardInsights | null> {
    if (PARTNER_USE_MOCK) return null;
    return partnerRequest("get", `/partner/hotels/${hotelId}/dashboard/insights`, "Không thể tải số liệu điều hành.", undefined, { params: { period } });
  },

  /** GET /api/partner/dashboard?hotelId=&period= */
  async getDashboard(hotelId: number, period: DashboardPeriod): Promise<PartnerDashboardData> {
    if (!PARTNER_USE_MOCK) {
      return partnerRequest("get", "/partner/dashboard", "Không thể tải dữ liệu tổng quan.", undefined, { params: { hotelId, period } });
    }
    const today = todayIso();
    const { from, to } = periodRange(period, today);
    const [rooms, stats, report, trendReport, reviews] = await Promise.all([
      partnerRoomApi.listHotelRooms(hotelId),
      partnerBookingApi.stats(hotelId),
      partnerFinanceApi.getRevenueReport(hotelId, { from, to }),
      partnerFinanceApi.getRevenueReport(hotelId, { from: addDays(today, -13), to: today }),
      partnerReviewApi.list(hotelId, { filter: "ALL", sort: "NEWEST" }),
    ]);
    await mockDelay(100);

    const db = readMockDb();
    const bookings = db.bookings.filter((item) => item.hotelId === hotelId);
    const roomTypes = db.roomTypes.filter((item) => item.hotelId === hotelId);
    const policy = db.policies[hotelId];
    const totalRooms = stats.totalRooms;
    const days = dateRange(from, to).length;
    const previousFrom = addDays(from, -days);
    const previousTo = addDays(from, -1);
    const occupancyPct = averageOccupancy(bookings, from, to, totalRooms);
    const previousOccupancy = averageOccupancy(bookings, previousFrom, previousTo, totalRooms);
    const createdIn = (start: string, end: string) => bookings.filter((item) => item.createdAt.slice(0, 10) >= start && item.createdAt.slice(0, 10) <= end).length;

    const urgentTasks: UrgentTask[] = [
      { id: "cancellations", label: "yêu cầu hủy chờ duyệt", count: stats.pendingCancellations, to: "/partner/cancellations" },
      { id: "overdue", label: "đơn quá giờ nhận phòng", count: stats.overdueArrivals, to: "/partner/cancellations?tab=overdue" },
      { id: "arrivals", label: "khách đến hôm nay chưa nhận phòng", count: stats.arrivingToday, to: "/partner/bookings?quick=ARRIVING_TODAY" },
      { id: "reviews", label: "đánh giá quá hạn phản hồi", count: reviews.summary.overdue, to: "/partner/reviews" },
    ].filter((task) => task.count > 0);

    const recentBookings = bookings
      .filter((item) => (item.status === "CHECKED_IN" || item.status === "CONFIRMED") && item.checkIn <= addDays(today, 3) && item.checkOut >= today)
      .map((item) => toRecent(item, today, (policy?.checkInFrom ?? "14:00").slice(0, 5), (policy?.checkOutUntil ?? "12:00").slice(0, 5), roomTypes.find((type) => type.id === item.roomTypeId)?.bedType ?? null))
      .sort((a, b) => RECENT_ORDER[a.stayStatus] - RECENT_ORDER[b.stayStatus] || a.checkIn.localeCompare(b.checkIn));

    return {
      syncedAt: new Date().toISOString(),
      today,
      kpis: {
        revenue: report.grossAmount,
        revenueChangePct: report.grossChangePct,
        occupancyPct,
        occupancyChangePct: Math.round((occupancyPct - previousOccupancy) * 10) / 10,
        occupancyTargetPct: MOCK_OCCUPANCY_TARGET,
        bookings: createdIn(from, to),
        newBookings24h: bookings.filter((item) => Date.now() - new Date(item.createdAt).getTime() <= 86_400_000).length,
        checkInsToday: bookings.filter((item) => (item.status === "CONFIRMED" && item.checkIn === today) || dayOf(item.checkedInAt) === today).length,
        checkOutsToday: bookings.filter((item) => (item.status === "CHECKED_IN" && item.checkOut === today) || dayOf(item.checkedOutAt) === today).length,
      },
      trend: trendReport.byDay.map((point) => ({ date: point.key, revenue: point.grossAmount, occupancyPct: occupancyOn(bookings, point.key, totalRooms) })),
      roomStatus: summarizeRooms(rooms),
      urgentTasks,
      recentBookings,
      totalBookings: stats.total,
    };
  },

  /**
   * GET /api/partner/notifications : sự kiện mới cần chú ý (đơn mới, yêu cầu hủy, đánh giá, ticket).
   * Đã đọc / chưa đọc lưu phía frontend theo id (backend có thể thêm cột read_at).
   */
  async listNotifications(hotelId: number): Promise<PartnerNotification[]> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", "/partner/notifications", "Không tải được thông báo.", undefined, { params: { hotelId } });
    const [queue, reviews, tickets] = await Promise.all([
      partnerBookingApi.actionQueue(hotelId),
      partnerReviewApi.list(hotelId, { filter: "UNREPLIED", sort: "NEWEST" }),
      partnerSupportApi.listTickets(),
    ]);
    const db = readMockDb();
    const since = Date.now() - 3 * 86_400_000;
    const at = (iso: string) => ({ time: formatTime(iso), sortKey: iso });

    const items: Array<PartnerNotification & { sortKey: string }> = [
      ...db.bookings
        .filter((item) => item.hotelId === hotelId && new Date(item.createdAt).getTime() >= since && new Date(item.createdAt).getTime() <= Date.now() && item.status !== "CANCELLED")
        .map((item) => ({ id: `booking-${item.id}`, title: `Đơn mới #${item.code}`, description: `${item.guestName} · ${item.roomTypeName} · ${item.nights} đêm`, unread: true, to: `/partner/bookings/${item.id}`, ...at(item.createdAt) })),
      ...queue.pendingCancellations.map((item) => ({
        id: `cancel-${item.id}`, title: `Yêu cầu hủy #${item.code}`, description: `${item.guestName} · chờ khách sạn duyệt`, unread: true, to: "/partner/cancellations", ...at(item.cancellation?.requestedAt ?? item.createdAt),
      })),
      ...queue.overdueArrivals.map((item) => ({
        id: `overdue-${item.id}`, title: `Quá giờ nhận phòng #${item.code}`, description: `${item.guestName} · cần ghi nhận No-show hoặc gia hạn`, unread: true, to: "/partner/cancellations?tab=overdue", ...at(`${item.checkIn}T23:59:00`),
      })),
      ...reviews.content.slice(0, 5).map((item) => ({
        id: `review-${item.id}`, title: `Đánh giá mới ${item.rating}★`, description: `${item.guestName} · ${item.roomTypeName}`, unread: true, to: "/partner/reviews", ...at(item.createdAt),
      })),
      ...tickets.filter((item) => item.status === "ANSWERED").map((item) => ({
        id: `ticket-${item.id}-${item.updatedAt}`, title: `MeGo đã trả lời ${item.code}`, description: item.subject, unread: true, to: "/partner/support", ...at(item.updatedAt),
      })),
    ];
    return items
      .sort((a, b) => b.sortKey.localeCompare(a.sortKey))
      .slice(0, 12)
      .map(({ sortKey, ...item }) => ({ ...item, time: sortKey.slice(0, 10) === todayIso() ? item.time : `${item.time} ${sortKey.slice(8, 10)}/${sortKey.slice(5, 7)}` }));
  },

  /** Đánh dấu đã đọc thông báo "u-<id>" (thông báo v2 lưu ở backend); các loại khác chỉ nhớ phía trình duyệt. */
  async markNotificationRead(id: string): Promise<void> {
    if (PARTNER_USE_MOCK || !id.startsWith("u-")) return;
    await partnerRequest("post", `/partner/v2/notifications/${id.slice(2)}/read`, "Không đánh dấu được thông báo.");
  },

  async syncNow(): Promise<string> {
    if (!PARTNER_USE_MOCK) {
      return (await partnerRequest<{ syncedAt: string }>("post", "/partner/sync", "Đồng bộ thất bại.")).syncedAt;
    }
    await mockDelay(900);
    return new Date().toISOString();
  },
};

export default partnerApi;
