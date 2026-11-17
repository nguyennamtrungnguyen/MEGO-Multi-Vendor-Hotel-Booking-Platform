import { useEffect, useMemo, useState } from "react";
import { Link, useLocation, useNavigate, useSearchParams } from "react-router-dom";
import ChevronLeftOutlined from "@mui/icons-material/ChevronLeftOutlined";
import ChevronRightOutlined from "@mui/icons-material/ChevronRightOutlined";
import FlightLandOutlined from "@mui/icons-material/FlightLandOutlined";
import FlightTakeoffOutlined from "@mui/icons-material/FlightTakeoffOutlined";
import HotelOutlined from "@mui/icons-material/HotelOutlined";
import PeopleOutlined from "@mui/icons-material/PeopleOutlined";
import PaymentsOutlined from "@mui/icons-material/PaymentsOutlined";
import ReportProblemOutlined from "@mui/icons-material/ReportProblemOutlined";
import RestartAltOutlined from "@mui/icons-material/RestartAltOutlined";
import SearchOffOutlined from "@mui/icons-material/SearchOffOutlined";
import SearchOutlined from "@mui/icons-material/SearchOutlined";
import type { SvgIconComponent } from "@mui/icons-material";
import { BOOKING_STATUS_META, BOOKING_STATUS_ORDER, CHANNEL_LABELS, MEMBER_TIER_META, paymentSummary } from "../components/bookings/bookingMeta";
import HotelRequired from "../components/layout/HotelRequired";
import LoadError from "../components/shared/LoadError";
import partnerBookingApi from "../services/partnerBookingApi";
import partnerRoomApi from "../services/partnerRoomApi";
import type {
  BookingChannel,
  BookingListFilters,
  BookingQuickFilter,
  BookingStatsDto,
  BookingStatus,
  BookingSummaryDto,
  HotelSummaryDto,
  PageDto,
  RoomTypeDto,
} from "../types/backend.types";
import { formatDayMonth, formatDate, formatVnd } from "../utils/formatters";

const PAGE_SIZES = [10, 20];
const QUICK_FILTERS: BookingQuickFilter[] = ["ARRIVING_TODAY", "IN_HOUSE", "DEPARTING_TODAY", "NEEDS_ACTION", "AWAITING_PAYMENT"];

interface LoadState<T> {
  key: string;
  data: T | null;
  error: string | null;
}

/** Bộ lọc nằm trên URL để quay lại từ trang chi tiết vẫn giữ nguyên. */
const readFilters = (params: URLSearchParams) => {
  const status = params.get("status") as BookingStatus | null;
  const quick = params.get("quick") as BookingQuickFilter | null;
  const channel = params.get("channel") as BookingChannel | null;
  const filters: BookingListFilters = {
    status: status && BOOKING_STATUS_ORDER.includes(status) ? status : undefined,
    quick: quick && QUICK_FILTERS.includes(quick) ? quick : undefined,
    q: params.get("q") ?? undefined,
    roomTypeId: Number(params.get("roomTypeId")) || undefined,
    channel: channel && channel in CHANNEL_LABELS ? channel : undefined,
    from: params.get("from") ?? undefined,
    to: params.get("to") ?? undefined,
  };
  const size = PAGE_SIZES.includes(Number(params.get("size"))) ? Number(params.get("size")) : PAGE_SIZES[0];
  const page = Math.max(0, Number(params.get("page")) || 0);
  return { filters, page, size };
};

const KpiButton = ({ icon: Icon, label, value, hint, active, tone, onClick }: {
  icon: SvgIconComponent; label: string; value: string | number; hint: string; active: boolean; tone: string; onClick: () => void;
}) => (
  <button
    type="button"
    aria-pressed={active}
    onClick={onClick}
    className={`flex items-start justify-between gap-3 rounded-2xl border bg-white p-4 text-left transition-shadow hover:shadow-md ${active ? "border-[#1677FF] ring-2 ring-blue-100 dark:ring-blue-500/30" : "border-slate-200/80"}`}
  >
    <span className="min-w-0">
      <span className="block text-xs font-semibold text-slate-500">{label}</span>
      <span className="mt-1 block text-2xl font-extrabold text-slate-900">{value}</span>
      <span className="block text-xs text-slate-400">{hint}</span>
    </span>
    <span className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${tone}`}><Icon sx={{ fontSize: 21 }} /></span>
  </button>
);

const filterControlClass = "rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-700 outline-none focus:border-[#1677FF] focus:bg-white";

const BookingsContent = ({ hotel }: { hotel: HotelSummaryDto }) => {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { filters, page, size } = useMemo(() => readFilters(params), [params]);
  const [query, setQuery] = useState(filters.q ?? "");
  const [reloadKey, setReloadKey] = useState(1);
  const [roomTypes, setRoomTypes] = useState<RoomTypeDto[]>([]);
  const [stats, setStats] = useState<LoadState<BookingStatsDto>>({ key: "", data: null, error: null });
  const [list, setList] = useState<LoadState<PageDto<BookingSummaryDto>>>({ key: "", data: null, error: null });

  const update = (patch: Record<string, string | number | undefined>, resetPage = true) => {
    const next = new URLSearchParams(params);
    Object.entries(patch).forEach(([key, value]) => {
      if (value === undefined || value === "") next.delete(key);
      else next.set(key, String(value));
    });
    if (resetPage) next.delete("page");
    setParams(next, { replace: true });
  };

  // Tìm kiếm: cập nhật URL sau khi ngừng gõ 300ms
  useEffect(() => {
    if ((filters.q ?? "") === query.trim()) return;
    const timer = window.setTimeout(() => {
      const next = new URLSearchParams(params);
      if (query.trim()) next.set("q", query.trim());
      else next.delete("q");
      next.delete("page");
      setParams(next, { replace: true });
    }, 300);
    return () => window.clearTimeout(timer);
  }, [query, filters.q, params, setParams]);

  useEffect(() => {
    let cancelled = false;
    partnerRoomApi.listRoomTypes(hotel.id).then((data) => { if (!cancelled) setRoomTypes(data); }).catch(() => undefined);
    return () => { cancelled = true; };
  }, [hotel.id]);

  const statsKey = `${hotel.id}#${reloadKey}`;
  useEffect(() => {
    let cancelled = false;
    partnerBookingApi
      .stats(hotel.id)
      .then((data) => { if (!cancelled) setStats({ key: statsKey, data, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setStats({ key: statsKey, data: null, error: error instanceof Error ? error.message : "Không tải được thống kê." }); });
    return () => { cancelled = true; };
  }, [hotel.id, statsKey]);

  const listKey = `${hotel.id}#${reloadKey}#${params.toString()}`;
  useEffect(() => {
    let cancelled = false;
    partnerBookingApi
      .list(hotel.id, filters, page, size)
      .then((data) => { if (!cancelled) setList({ key: listKey, data, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setList({ key: listKey, data: null, error: error instanceof Error ? error.message : "Không tải được danh sách đơn." }); });
    return () => { cancelled = true; };
  }, [hotel.id, filters, page, size, listKey]);

  const reload = () => setReloadKey((key) => key + 1);
  const statsData = stats.data;
  const loaded = list.key === listKey && !!list.data;
  const hasFilters = !!(filters.status || filters.quick || filters.q || filters.roomTypeId || filters.channel || filters.from || filters.to);
  const totalPages = list.data ? Math.max(1, Math.ceil(list.data.totalElements / size)) : 1;
  const openBooking = (id: number) => navigate(`/partner/bookings/${id}`, { state: { from: `${location.pathname}${location.search}` } });

  const tabs: Array<{ value: BookingStatus | undefined; label: string; count?: number }> = [
    { value: undefined, label: "Tất cả", count: statsData?.total },
    ...BOOKING_STATUS_ORDER.map((status) => ({ value: status, label: BOOKING_STATUS_META[status].label, count: statsData?.byStatus[status] })),
  ];

  return (
    <div className="space-y-5">
      <section className="rounded-3xl border border-slate-200/80 bg-white p-5 sm:p-6">
        <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Quản lý đơn đặt phòng</h1>
        <p className="mt-1 text-sm text-slate-500">{hotel.name} · bấm vào chỉ số để lọc nhanh</p>
      </section>

      {stats.error && stats.key === statsKey ? (
        <LoadError message={stats.error} onRetry={reload} />
      ) : (
        <section className="grid grid-cols-2 gap-4 lg:grid-cols-5" aria-label="Chỉ số đặt phòng">
          <KpiButton icon={FlightLandOutlined} label="Đến hôm nay" value={statsData?.arrivingToday ?? "–"} hint="Đơn chờ nhận phòng" tone="bg-blue-50 text-[#1677FF]" active={filters.quick === "ARRIVING_TODAY"} onClick={() => update({ quick: filters.quick === "ARRIVING_TODAY" ? undefined : "ARRIVING_TODAY", status: undefined })} />
          <KpiButton icon={HotelOutlined} label="Đang lưu trú" value={statsData ? `${statsData.inHouse}/${statsData.totalRooms}` : "–"} hint="Đơn đang ở / tổng phòng mở bán" tone="bg-emerald-50 text-emerald-600" active={filters.quick === "IN_HOUSE"} onClick={() => update({ quick: filters.quick === "IN_HOUSE" ? undefined : "IN_HOUSE", status: undefined })} />
          <KpiButton icon={FlightTakeoffOutlined} label="Trả phòng hôm nay" value={statsData?.departingToday ?? "–"} hint="Khách đang ở, đi hôm nay" tone="bg-violet-50 text-violet-600" active={filters.quick === "DEPARTING_TODAY"} onClick={() => update({ quick: filters.quick === "DEPARTING_TODAY" ? undefined : "DEPARTING_TODAY", status: undefined })} />
          <KpiButton icon={ReportProblemOutlined} label="Cần xử lý" value={statsData ? statsData.pendingCancellations + statsData.overdueArrivals : "–"} hint={statsData ? `${statsData.pendingCancellations} yêu cầu hủy · ${statsData.overdueArrivals} quá giờ đến` : " "} tone="bg-red-50 text-red-500" active={filters.quick === "NEEDS_ACTION"} onClick={() => update({ quick: filters.quick === "NEEDS_ACTION" ? undefined : "NEEDS_ACTION", status: undefined })} />
          <KpiButton icon={PaymentsOutlined} label="Chờ xác nhận thanh toán" value={statsData?.awaitingPayments ?? "–"} hint="Khách đã thanh toán, chờ bạn xác nhận" tone="bg-amber-50 text-amber-600" active={filters.quick === "AWAITING_PAYMENT"} onClick={() => update({ quick: filters.quick === "AWAITING_PAYMENT" ? undefined : "AWAITING_PAYMENT", status: undefined })} />
        </section>
      )}

      <section className="rounded-3xl border border-slate-200/80 bg-white">
        <div className="space-y-3 p-5 sm:p-6">
          <div role="tablist" aria-label="Lọc theo trạng thái đơn" className="-mx-1 flex gap-1 overflow-x-auto px-1 pb-1">
            {tabs.map((tab) => {
              const active = !filters.quick && filters.status === tab.value;
              return (
                <button
                  key={tab.label}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => update({ status: tab.value, quick: undefined })}
                  className={`whitespace-nowrap rounded-xl px-3.5 py-2 text-sm font-semibold ${active ? "bg-[#1677FF] text-white" : "text-slate-600 hover:bg-slate-100"}`}
                >
                  {tab.label}{tab.count !== undefined && <span className="ml-1 text-xs opacity-75">({tab.count})</span>}
                </button>
              );
            })}
          </div>

          <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 xl:grid-cols-[minmax(0,1.4fr)_repeat(4,minmax(0,1fr))_auto]">
            <label className="relative">
              <span className="sr-only">Tìm theo mã đơn, tên khách hoặc số điện thoại</span>
              <SearchOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
              <input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Mã đơn, tên khách, SĐT..." className={`${filterControlClass} w-full pl-9`} />
            </label>
            <select aria-label="Lọc theo hạng phòng" value={filters.roomTypeId ?? ""} onChange={(event) => update({ roomTypeId: event.target.value || undefined })} className={filterControlClass}>
              <option value="">Mọi hạng phòng</option>
              {roomTypes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
            <select aria-label="Lọc theo kênh đặt" value={filters.channel ?? ""} onChange={(event) => update({ channel: event.target.value || undefined })} className={filterControlClass}>
              <option value="">Mọi kênh</option>
              {(Object.keys(CHANNEL_LABELS) as BookingChannel[]).map((channel) => <option key={channel} value={channel}>{CHANNEL_LABELS[channel]}</option>)}
            </select>
            <input type="date" aria-label="Lưu trú từ ngày" value={filters.from ?? ""} max={filters.to} onChange={(event) => update({ from: event.target.value || undefined })} className={filterControlClass} />
            <input type="date" aria-label="Lưu trú đến ngày" value={filters.to ?? ""} min={filters.from} onChange={(event) => update({ to: event.target.value || undefined })} className={filterControlClass} />
            <button
              type="button"
              disabled={!hasFilters && !query}
              onClick={() => { setQuery(""); setParams(new URLSearchParams(), { replace: true }); }}
              className="inline-flex items-center justify-center gap-1 rounded-xl border border-slate-200 px-3 py-2 text-sm font-semibold text-slate-600 hover:bg-slate-50 disabled:opacity-40"
            >
              <RestartAltOutlined sx={{ fontSize: 18 }} /> Đặt lại
            </button>
          </div>
        </div>

        {list.error && list.key === listKey ? (
          <div className="border-t border-slate-100 p-6"><LoadError message={list.error} onRetry={reload} /></div>
        ) : !loaded ? (
          <div className="mx-5 mb-5 h-80 animate-pulse rounded-2xl bg-slate-100 dark:bg-white/5 sm:mx-6" aria-busy="true" aria-label="Đang tải danh sách đơn" />
        ) : list.data?.content.length === 0 ? (
          <div className="flex flex-col items-center gap-2 border-t border-slate-100 px-6 py-12 text-center">
            <SearchOffOutlined className="text-slate-300" sx={{ fontSize: 40 }} />
            <p className="font-semibold text-slate-700">Không có đơn phù hợp</p>
            {hasFilters && <p className="text-sm text-slate-500">Thử bỏ bớt bộ lọc hoặc chọn tab khác.</p>}
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[920px] text-left text-sm">
                <thead className="bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-500 dark:bg-white/5">
                  <tr>
                    <th scope="col" className="px-5 py-3">Mã đơn & kênh</th>
                    <th scope="col" className="px-4 py-3">Khách hàng</th>
                    <th scope="col" className="px-4 py-3">Hạng phòng</th>
                    <th scope="col" className="px-4 py-3">Lịch trình lưu trú</th>
                    <th scope="col" className="px-5 py-3 text-right">Tổng tiền & thanh toán</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {list.data?.content.map((booking) => {
                    const statusMeta = BOOKING_STATUS_META[booking.status];
                    const payment = paymentSummary(booking);
                    return (
                      <tr key={booking.id} onClick={() => openBooking(booking.id)} className="cursor-pointer hover:bg-slate-50/70 dark:hover:bg-white/5">
                        <td className="px-5 py-3.5 align-top">
                          <Link
                            to={`/partner/bookings/${booking.id}`}
                            state={{ from: `${location.pathname}${location.search}` }}
                            onClick={(event) => event.stopPropagation()}
                            className="font-bold text-[#1677FF] hover:underline"
                          >
                            #{booking.code}
                          </Link>
                          <div className="mt-1 flex flex-wrap gap-1">
                            <span className="rounded-md bg-slate-100 px-1.5 py-0.5 text-[11px] font-semibold text-slate-600 dark:bg-white/10">{CHANNEL_LABELS[booking.channel]}</span>
                            <span className={`rounded-md px-1.5 py-0.5 text-[11px] font-semibold ${statusMeta.className}`}>{statusMeta.label}</span>
                          </div>
                          {(booking.hasPendingCancellation || booking.overdueArrival) && (
                            <span className="mt-1 inline-block rounded-md bg-red-50 px-1.5 py-0.5 text-[11px] font-bold text-red-600">
                              {booking.hasPendingCancellation ? "Chờ duyệt hủy" : "Quá giờ nhận phòng"}
                            </span>
                          )}
                        </td>
                        <td className="px-4 py-3.5 align-top">
                          <p className="font-semibold text-slate-900">
                            {booking.guestName}
                            {booking.memberTier && <span className={`ml-1.5 rounded px-1.5 py-0.5 text-[10px] font-bold ${MEMBER_TIER_META[booking.memberTier].className}`}>{MEMBER_TIER_META[booking.memberTier].label}</span>}
                          </p>
                          <p className="text-xs text-slate-500">{booking.guestPhone}</p>
                        </td>
                        <td className="px-4 py-3.5 align-top">
                          <p className="line-clamp-2 font-medium text-slate-800">{booking.roomTypeName}</p>
                          <p className="inline-flex items-center gap-1 text-xs text-slate-500">
                            <PeopleOutlined sx={{ fontSize: 14 }} /> {booking.roomCount} phòng · {booking.adults} NL{booking.children ? ` + ${booking.children} TE` : ""}
                          </p>
                        </td>
                        <td className="whitespace-nowrap px-4 py-3.5 align-top">
                          <p className="font-semibold text-slate-800" title={`${formatDate(booking.checkIn)} → ${formatDate(booking.checkOut)}`}>{formatDayMonth(booking.checkIn)} → {formatDate(booking.checkOut)}</p>
                          <p className="text-xs text-slate-500">{booking.nights} đêm</p>
                        </td>
                        <td className="px-5 py-3.5 text-right align-top">
                          <p className="whitespace-nowrap font-bold text-slate-900">{formatVnd(booking.totalAmount)}</p>
                          <p className={`text-xs font-semibold ${payment.className}`}>{payment.label}</p>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            <div className="flex flex-col gap-3 border-t border-slate-100 px-5 py-4 text-sm text-slate-600 sm:flex-row sm:items-center sm:justify-between sm:px-6">
              <p>
                Hiển thị {page * size + 1}–{Math.min((page + 1) * size, list.data?.totalElements ?? 0)} trên {list.data?.totalElements} đơn
              </p>
              <div className="flex items-center gap-2">
                <select aria-label="Số đơn mỗi trang" value={size} onChange={(event) => update({ size: event.target.value })} className={filterControlClass}>
                  {PAGE_SIZES.map((value) => <option key={value} value={value}>{value} / trang</option>)}
                </select>
                <button type="button" disabled={page === 0} onClick={() => update({ page: page - 1 }, false)} className="rounded-lg border border-slate-200 p-1.5 disabled:opacity-40" aria-label="Trang trước">
                  <ChevronLeftOutlined fontSize="small" />
                </button>
                <span className="min-w-16 text-center font-semibold text-slate-800">{page + 1} / {totalPages}</span>
                <button type="button" disabled={page + 1 >= totalPages} onClick={() => update({ page: page + 1 }, false)} className="rounded-lg border border-slate-200 p-1.5 disabled:opacity-40" aria-label="Trang sau">
                  <ChevronRightOutlined fontSize="small" />
                </button>
              </div>
            </div>
          </>
        )}
      </section>
    </div>
  );
};

export const PartnerBookingsPage = () => {
  useEffect(() => {
    document.title = "Quản lý đơn đặt phòng | MeGo Partner";
  }, []);

  return <HotelRequired>{(hotel) => <BookingsContent key={hotel.id} hotel={hotel} />}</HotelRequired>;
};

export default PartnerBookingsPage;
