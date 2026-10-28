import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import EventBusyOutlined from "@mui/icons-material/EventBusyOutlined";
import HowToRegOutlined from "@mui/icons-material/HowToRegOutlined";
import TaskAltOutlined from "@mui/icons-material/TaskAltOutlined";
import { BOOKING_STATUS_META } from "../components/bookings/bookingMeta";
import { CANCEL_SLA_HOURS, CancellationRequestCard, OverdueArrivalCard } from "../components/bookings/CancellationCards";
import HotelRequired from "../components/layout/HotelRequired";
import LoadError from "../components/shared/LoadError";
import partnerBookingApi from "../services/partnerBookingApi";
import partnerHotelApi from "../services/partnerHotelApi";
import type { BookingActionQueueDto, BookingDto, HotelPolicyDto, HotelSummaryDto } from "../types/backend.types";
import { formatDate, formatTime, formatVnd } from "../utils/formatters";

type Tab = "requests" | "overdue" | "resolved";

interface LoadState {
  key: string;
  queue: BookingActionQueueDto | null;
  policy: HotelPolicyDto | null;
  error: string | null;
}

const resolution = (booking: BookingDto): { label: string; at: string; detail: string } => {
  if (booking.status === "NO_SHOW") return { label: "No-show", at: booking.noShowAt ?? "", detail: `Đã thu ${formatVnd(booking.paidAmount)}` };
  const cancellation = booking.cancellation;
  if (cancellation?.status === "APPROVED") {
    return { label: "Duyệt hủy", at: cancellation.decidedAt ?? "", detail: `Phí ${formatVnd(cancellation.penaltyAmount ?? 0)} · hoàn ${formatVnd(cancellation.refundAmount ?? 0)}` };
  }
  return { label: "Từ chối hủy", at: cancellation?.decidedAt ?? "", detail: cancellation?.note ?? "" };
};

const EmptyState = ({ text }: { text: string }) => (
  <div className="flex flex-col items-center gap-2 rounded-3xl border border-dashed border-slate-300 bg-white px-6 py-12 text-center">
    <TaskAltOutlined className="text-emerald-400" sx={{ fontSize: 40 }} />
    <p className="font-semibold text-slate-700">{text}</p>
  </div>
);

const CancellationsContent = ({ hotel }: { hotel: HotelSummaryDto }) => {
  const [params, setParams] = useSearchParams();
  const tabParam = params.get("tab");
  const tab: Tab = tabParam === "overdue" || tabParam === "resolved" ? tabParam : "requests";
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<LoadState>({ key: "", queue: null, policy: null, error: null });
  const [now, setNow] = useState(() => Date.now());
  const key = `${hotel.id}#${requestId}`;

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 60_000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    let cancelled = false;
    Promise.all([partnerBookingApi.actionQueue(hotel.id), partnerHotelApi.getPolicy(hotel.id).catch(() => null)])
      .then(([queue, policy]) => { if (!cancelled) setState({ key, queue, policy, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ key, queue: null, policy: null, error: error instanceof Error ? error.message : "Không tải được danh sách cần xử lý." }); });
    return () => { cancelled = true; };
  }, [hotel.id, key]);

  const reload = () => setRequestId((id) => id + 1);
  const setTab = (value: Tab) => setParams(value === "requests" ? {} : { tab: value }, { replace: true });

  if (state.error && state.key === key) return <LoadError message={state.error} onRetry={reload} />;
  if (!state.queue) return <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải" />;

  const { pendingCancellations, overdueArrivals, resolved } = state.queue;
  const resolvedLast7Days = resolved.filter((item) => now - new Date(resolution(item).at).getTime() <= 7 * 86_400_000).length;
  const refreshing = state.key !== key;

  const TABS: Array<{ value: Tab; label: string; count: number }> = [
    { value: "requests", label: "Yêu cầu hủy chờ duyệt", count: pendingCancellations.length },
    { value: "overdue", label: "Quá giờ nhận phòng", count: overdueArrivals.length },
    { value: "resolved", label: "Đã xử lý (30 ngày)", count: resolved.length },
  ];

  return (
    <div className="space-y-5">
      <section className="rounded-3xl border border-slate-200/80 bg-white p-5 sm:p-6">
        <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Hủy phòng & No-show</h1>
        <p className="mt-1 text-sm text-slate-500">{hotel.name} · phản hồi yêu cầu hủy trong {CANCEL_SLA_HOURS} giờ</p>
      </section>

      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3" aria-label="Chỉ số cần xử lý">
        {[
          { icon: EventBusyOutlined, label: "Yêu cầu hủy chờ duyệt", value: pendingCancellations.length, tone: "bg-amber-50 text-amber-600", tab: "requests" as Tab },
          { icon: HowToRegOutlined, label: "Quá giờ nhận phòng", value: overdueArrivals.length, tone: "bg-red-50 text-red-500", tab: "overdue" as Tab },
          { icon: TaskAltOutlined, label: "Đã xử lý trong 7 ngày", value: resolvedLast7Days, tone: "bg-emerald-50 text-emerald-600", tab: "resolved" as Tab },
        ].map(({ icon: Icon, label, value, tone, tab: target }) => (
          <button key={label} type="button" onClick={() => setTab(target)} aria-pressed={tab === target} className={`flex items-center justify-between rounded-2xl border bg-white p-4 text-left hover:shadow-md ${tab === target ? "border-[#1677FF] ring-2 ring-blue-100 dark:ring-blue-500/30" : "border-slate-200/80"}`}>
            <span>
              <span className="block text-xs font-semibold text-slate-500">{label}</span>
              <span className="mt-1 block text-2xl font-extrabold text-slate-900">{value}</span>
            </span>
            <span className={`flex h-10 w-10 items-center justify-center rounded-xl ${tone}`}><Icon sx={{ fontSize: 21 }} /></span>
          </button>
        ))}
      </section>

      <div role="tablist" aria-label="Danh sách cần xử lý" className="-mx-1 flex gap-1 overflow-x-auto px-1 pb-1">
        {TABS.map((item) => (
          <button
            key={item.value}
            type="button"
            role="tab"
            aria-selected={tab === item.value}
            onClick={() => setTab(item.value)}
            className={`whitespace-nowrap rounded-xl px-3.5 py-2 text-sm font-semibold ${tab === item.value ? "bg-[#1677FF] text-white" : "bg-white text-slate-600 hover:bg-slate-100"}`}
          >
            {item.label} <span className="ml-1 text-xs opacity-75">({item.count})</span>
          </button>
        ))}
      </div>

      <div className={`space-y-4 ${refreshing ? "pointer-events-none opacity-60" : ""}`} aria-busy={refreshing}>
        {tab === "requests" && (pendingCancellations.length === 0
          ? <EmptyState text="Không có yêu cầu hủy nào đang chờ." />
          : pendingCancellations.map((booking) => <CancellationRequestCard key={booking.id} booking={booking} policy={state.policy} now={now} onDone={reload} />))}

        {tab === "overdue" && (overdueArrivals.length === 0
          ? <EmptyState text="Không có đơn nào quá giờ nhận phòng." />
          : overdueArrivals.map((booking) => <OverdueArrivalCard key={`${booking.id}-${booking.expectedArrival ?? ""}`} booking={booking} policy={state.policy} onDone={reload} />))}

        {tab === "resolved" && (resolved.length === 0 ? <EmptyState text="Chưa có đơn nào được xử lý trong 30 ngày." /> : (
          <div className="overflow-x-auto rounded-3xl border border-slate-200/80 bg-white">
            <table className="w-full min-w-[720px] text-left text-sm">
              <thead className="bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-500 dark:bg-white/5">
                <tr>
                  <th scope="col" className="px-5 py-3">Đơn</th>
                  <th scope="col" className="px-4 py-3">Khách</th>
                  <th scope="col" className="px-4 py-3">Kết quả</th>
                  <th scope="col" className="px-4 py-3">Chi tiết</th>
                  <th scope="col" className="px-5 py-3">Thời điểm</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {resolved.map((booking) => {
                  const result = resolution(booking);
                  return (
                    <tr key={booking.id}>
                      <td className="px-5 py-3">
                        <Link to={`/partner/bookings/${booking.id}`} className="font-bold text-[#1677FF] hover:underline">#{booking.code}</Link>
                        <span className={`ml-2 rounded px-1.5 py-0.5 text-[11px] font-semibold ${BOOKING_STATUS_META[booking.status].className}`}>{BOOKING_STATUS_META[booking.status].label}</span>
                      </td>
                      <td className="px-4 py-3 text-slate-800">{booking.guestName}</td>
                      <td className="px-4 py-3 font-semibold text-slate-800">{result.label}</td>
                      <td className="max-w-[260px] px-4 py-3 text-slate-600"><span className="line-clamp-2">{result.detail}</span></td>
                      <td className="whitespace-nowrap px-5 py-3 text-slate-600">{result.at ? `${formatTime(result.at)} ${formatDate(result.at)}` : "—"}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ))}
      </div>
    </div>
  );
};

export const PartnerCancellationsPage = () => {
  useEffect(() => {
    document.title = "Hủy phòng & No-show | MeGo Partner";
  }, []);

  return <HotelRequired>{(hotel) => <CancellationsContent key={hotel.id} hotel={hotel} />}</HotelRequired>;
};

export default PartnerCancellationsPage;
