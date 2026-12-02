import { useEffect, useMemo, useState, type ReactNode } from "react";
import { Link } from "react-router-dom";
import AccountBalanceWalletOutlined from "@mui/icons-material/AccountBalanceWalletOutlined";
import ChevronLeftOutlined from "@mui/icons-material/ChevronLeftOutlined";
import ChevronRightOutlined from "@mui/icons-material/ChevronRightOutlined";
import SearchOutlined from "@mui/icons-material/SearchOutlined";
import { useAppSelector } from "../../../stores/store";
import { PAYMENT_METHOD_LABELS, paymentMethodLabel } from "../components/bookings/bookingMeta";
import RevenueChart from "../components/finance/RevenueChart";
import HotelRequired from "../components/layout/HotelRequired";
import LoadError from "../components/shared/LoadError";
import partnerFinanceApi from "../services/partnerFinanceApi";
import partnerRoomApi from "../services/partnerRoomApi";
import type { HotelSummaryDto, PaymentMethod, RevenueKind, RevenueReportDto, RevenueTransactionDto, RoomTypeDto } from "../types/backend.types";
import { addDays, formatCompactVnd, formatDate, formatVnd, todayIso } from "../utils/formatters";

type Preset = "THIS_MONTH" | "LAST_MONTH" | "LAST_30" | "CUSTOM";
type SettlementTab = "ALL" | "PENDING" | "SETTLED";

const PAGE_SIZE = 10;

const KIND_LABELS: Record<RevenueKind, string> = {
  STAY: "Lưu trú",
  NO_SHOW: "No-show",
  CANCELLATION_FEE: "Phí hủy",
};

const presetRange = (preset: Exclude<Preset, "CUSTOM">, today: string) => {
  const [year, month] = today.split("-").map(Number);
  const pad = (value: number) => String(value).padStart(2, "0");
  if (preset === "THIS_MONTH") return { from: `${year}-${pad(month)}-01`, to: today };
  if (preset === "LAST_30") return { from: addDays(today, -29), to: today };
  const first = new Date(year, month - 2, 1);
  const last = new Date(year, month - 1, 0);
  return { from: `${first.getFullYear()}-${pad(first.getMonth() + 1)}-01`, to: `${last.getFullYear()}-${pad(last.getMonth() + 1)}-${pad(last.getDate())}` };
};

const KpiCard = ({ label, value, hint, tone = "text-slate-900", children }: { label: string; value: string; hint?: string; tone?: string; children?: ReactNode }) => (
  <div className="flex flex-col rounded-2xl border border-slate-200/80 bg-white p-4">
    <p className="text-xs font-semibold text-slate-500">{label}</p>
    <p className={`mt-1 text-2xl font-extrabold ${tone}`}>{value}</p>
    {hint && <p className="mt-0.5 text-xs text-slate-500">{hint}</p>}
    {children}
  </div>
);

const filterClass = "rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-700 outline-none focus:border-[#1677FF] focus:bg-white";

const RevenueContent = ({ hotel }: { hotel: HotelSummaryDto }) => {
  const today = todayIso();
  const isOwner = useAppSelector((state) => state.auth.user?.role) === "PARTNER";
  const [preset, setPreset] = useState<Preset>("THIS_MONTH");
  const [range, setRange] = useState(() => presetRange("THIS_MONTH", today));
  const [roomTypeId, setRoomTypeId] = useState<number | undefined>();
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod | undefined>();
  const [roomTypes, setRoomTypes] = useState<RoomTypeDto[]>([]);
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<{ key: string; report: RevenueReportDto | null; error: string | null }>({ key: "", report: null, error: null });
  const [tab, setTab] = useState<SettlementTab>("ALL");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);

  const key = `${range.from}#${range.to}#${roomTypeId ?? ""}#${paymentMethod ?? ""}#${requestId}`;

  useEffect(() => {
    let cancelled = false;
    partnerRoomApi.listRoomTypes(hotel.id).then((data) => { if (!cancelled) setRoomTypes(data); }).catch(() => undefined);
    return () => { cancelled = true; };
  }, [hotel.id]);

  useEffect(() => {
    if (!range.from || !range.to || range.from > range.to) return;
    let cancelled = false;
    partnerFinanceApi
      .getRevenueReport(hotel.id, { from: range.from, to: range.to, roomTypeId, paymentMethod })
      .then((report) => { if (!cancelled) setState({ key, report, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ key, report: null, error: error instanceof Error ? error.message : "Không tải được báo cáo doanh thu." }); });
    return () => { cancelled = true; };
  }, [hotel.id, range.from, range.to, roomTypeId, paymentMethod, key]);

  const report = state.report;
  const transactions = useMemo(() => {
    const keyword = query.trim().toLowerCase().replace(/^#/, "");
    return (report?.transactions ?? []).filter((tx) =>
      (tab === "ALL" || tx.settlementStatus === tab) && (!keyword || `${tx.bookingCode} ${tx.guestName}`.toLowerCase().includes(keyword)));
  }, [report, tab, query]);

  const choosePreset = (value: Preset) => {
    setPreset(value);
    if (value !== "CUSTOM") setRange(presetRange(value, today));
    setPage(0);
  };

  const invalidRange = !range.from || !range.to || range.from > range.to;
  const loading = state.key !== key && !invalidRange;
  const pageCount = Math.max(1, Math.ceil(transactions.length / PAGE_SIZE));
  const currentPage = Math.min(page, pageCount - 1);
  const pending = (report?.transactions ?? []).filter((tx) => tx.settlementStatus === "PENDING");

  const settlementBadge = (tx: RevenueTransactionDto) => tx.settlementStatus === "SETTLED"
    ? <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-[11px] font-bold text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300">Đã đối soát</span>
    : <span className="rounded-full bg-amber-50 px-2 py-0.5 text-[11px] font-bold text-amber-700 dark:bg-amber-400/15 dark:text-amber-300">Chờ đối soát · {formatDate(tx.settlesOn).slice(0, 5)}</span>;

  return (
    <div className="space-y-5">
      <section className="rounded-3xl border border-slate-200/80 bg-white p-5 sm:p-6">
        <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Doanh thu & lịch sử giao dịch</h1>
        <p className="mt-1 text-sm text-slate-500">{hotel.name} · ghi nhận khi khách trả phòng, MeGo chuyển tiền cho khách sạn ngay sau đó</p>
        <div className="mt-4 grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-[repeat(4,minmax(0,1fr))_auto]">
          <select aria-label="Khoảng thời gian" value={preset} onChange={(event) => choosePreset(event.target.value as Preset)} className={filterClass}>
            <option value="THIS_MONTH">Tháng này</option>
            <option value="LAST_MONTH">Tháng trước</option>
            <option value="LAST_30">30 ngày qua</option>
            <option value="CUSTOM">Tùy chỉnh</option>
          </select>
          <div className="grid grid-cols-2 gap-2">
            <input type="date" aria-label="Từ ngày" value={range.from} max={range.to} onChange={(event) => { setPreset("CUSTOM"); setRange({ ...range, from: event.target.value }); setPage(0); }} className={filterClass} />
            <input type="date" aria-label="Đến ngày" value={range.to} min={range.from} onChange={(event) => { setPreset("CUSTOM"); setRange({ ...range, to: event.target.value }); setPage(0); }} className={filterClass} />
          </div>
          <select aria-label="Hạng phòng" value={roomTypeId ?? ""} onChange={(event) => { setRoomTypeId(event.target.value ? Number(event.target.value) : undefined); setPage(0); }} className={filterClass}>
            <option value="">Mọi hạng phòng</option>
            {roomTypes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
          </select>
          <select aria-label="Phương thức thanh toán" value={paymentMethod ?? ""} onChange={(event) => { setPaymentMethod((event.target.value || undefined) as PaymentMethod | undefined); setPage(0); }} className={filterClass}>
            <option value="">Mọi phương thức</option>
            {(Object.keys(PAYMENT_METHOD_LABELS) as PaymentMethod[]).map((method) => <option key={method} value={method}>{PAYMENT_METHOD_LABELS[method]}</option>)}
          </select>
          <button type="button" onClick={() => { choosePreset("THIS_MONTH"); setRoomTypeId(undefined); setPaymentMethod(undefined); }} className="rounded-xl border border-slate-200 px-3 py-2 text-sm font-semibold text-slate-600 hover:bg-slate-50">
            Đặt lại
          </button>
        </div>
        {invalidRange && <p className="mt-2 text-xs font-semibold text-red-500">Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.</p>}
      </section>

      {state.error && state.key === key ? (
        <LoadError message={state.error} onRetry={() => setRequestId((id) => id + 1)} />
      ) : !report ? (
        <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải báo cáo" />
      ) : (
        <div className={`space-y-5 ${loading ? "pointer-events-none opacity-60" : ""}`} aria-busy={loading}>
          <section className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4" aria-label="Chỉ số doanh thu">
            <KpiCard
              label="Doanh thu gộp"
              value={formatCompactVnd(report.grossAmount)}
              hint={`${report.completedStays} lượt lưu trú hoàn tất${report.grossChangePct === null ? "" : ` · ${report.grossChangePct >= 0 ? "+" : ""}${report.grossChangePct.toLocaleString("vi-VN")}% so với kỳ trước`}`}
            />
            <KpiCard label={`Hoa hồng MeGo (${report.commissionRate}%)`} value={`−${formatCompactVnd(report.commissionAmount)}`} hint="Tính trên tiền phòng, phí hủy, No-show" tone="text-[#B45309] dark:text-amber-400" />
            <KpiCard label="Đối tác thực nhận" value={formatCompactVnd(report.netAmount)} hint={report.surchargeAmount ? `Gồm ${formatVnd(report.surchargeAmount)} phụ phí thu tại khách sạn` : "Sau khi trừ hoa hồng"} tone="text-[#1677FF]">
              {isOwner && (
                <Link to="/partner/payouts" className="mt-2 inline-flex items-center gap-1 self-start rounded-lg bg-blue-50 px-2.5 py-1.5 text-xs font-semibold text-[#1677FF] hover:bg-blue-100 dark:bg-blue-500/15">
                  <AccountBalanceWalletOutlined sx={{ fontSize: 16 }} /> Rút tiền
                </Link>
              )}
            </KpiCard>
            <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
              <p className="text-xs font-semibold text-slate-500">Giá phòng bình quân (ADR)</p>
              <p className="mt-1 text-2xl font-extrabold text-slate-900">{formatCompactVnd(report.adr)}<span className="text-sm font-semibold text-slate-500"> /đêm</span></p>
              <div className="mt-2 grid grid-cols-2 gap-2 text-xs text-slate-600">
                <p>RevPAR<br /><strong className="text-slate-900">{formatCompactVnd(report.revpar)}</strong></p>
                <p>Công suất<br /><strong className="text-slate-900">{report.occupancyPct.toLocaleString("vi-VN")}%</strong></p>
              </div>
            </div>
          </section>

          <RevenueChart byDay={report.byDay} byWeek={report.byWeek} byRoomType={report.byRoomType} />

          <section className="rounded-3xl border border-slate-200/80 bg-white">
            <div className="flex flex-col gap-3 p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
              <div>
                <h2 className="text-lg font-bold text-slate-900">Chi tiết giao dịch</h2>
                <p className="text-xs text-slate-500">{report.transactions.length} giao dịch · {pending.length} chờ đối soát ({formatVnd(pending.reduce((sum, tx) => sum + tx.netAmount, 0))})</p>
              </div>
              <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
                <div role="tablist" aria-label="Trạng thái đối soát" className="flex rounded-xl bg-slate-100 p-1 dark:bg-white/10">
                  {([["ALL", "Tất cả"], ["PENDING", "Chờ đối soát"], ["SETTLED", "Đã đối soát"]] as Array<[SettlementTab, string]>).map(([value, label]) => (
                    <button key={value} type="button" role="tab" aria-selected={tab === value} onClick={() => { setTab(value); setPage(0); }} className={`whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold ${tab === value ? "bg-white text-[#1677FF] shadow-sm" : "text-slate-600"}`}>{label}</button>
                  ))}
                </div>
                <label className="relative">
                  <span className="sr-only">Tìm theo mã đơn hoặc tên khách</span>
                  <SearchOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
                  <input value={query} onChange={(event) => { setQuery(event.target.value); setPage(0); }} placeholder="Mã đơn, tên khách..." className={`${filterClass} w-full pl-9 sm:w-56`} />
                </label>
              </div>
            </div>

            {transactions.length === 0 ? (
              <p className="border-t border-slate-100 px-6 py-10 text-center text-sm text-slate-500">Không có giao dịch phù hợp.</p>
            ) : (
              <>
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[920px] text-left text-sm">
                    <thead className="bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-500 dark:bg-white/5">
                      <tr>
                        <th scope="col" className="px-5 py-3">Đơn & loại</th>
                        <th scope="col" className="px-4 py-3">Khách · hạng phòng</th>
                        <th scope="col" className="px-4 py-3">Ghi nhận</th>
                        <th scope="col" className="px-4 py-3 text-right">Doanh thu</th>
                        <th scope="col" className="px-4 py-3 text-right">Hoa hồng</th>
                        <th scope="col" className="px-4 py-3 text-right">Phụ phí</th>
                        <th scope="col" className="px-4 py-3 text-right">Thực nhận</th>
                        <th scope="col" className="px-5 py-3">Đối soát</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {transactions.slice(currentPage * PAGE_SIZE, currentPage * PAGE_SIZE + PAGE_SIZE).map((tx) => (
                        <tr key={`${tx.bookingId}-${tx.kind}`}>
                          <td className="px-5 py-3">
                            <Link to={`/partner/bookings/${tx.bookingId}`} className="font-bold text-[#1677FF] hover:underline">#{tx.bookingCode}</Link>
                            <p className="text-xs text-slate-500">{KIND_LABELS[tx.kind]} · {paymentMethodLabel(tx.paymentMethod)}</p>
                          </td>
                          <td className="max-w-[220px] px-4 py-3">
                            <p className="font-medium text-slate-800">{tx.guestName}</p>
                            <p className="truncate text-xs text-slate-500" title={tx.roomTypeName}>{tx.roomTypeName}{tx.nights ? ` · ${tx.nights} đêm` : ""}</p>
                          </td>
                          <td className="whitespace-nowrap px-4 py-3 text-slate-700">{formatDate(tx.recognizedOn)}</td>
                          <td className="whitespace-nowrap px-4 py-3 text-right font-semibold text-slate-900">
                            {formatVnd(tx.grossAmount)}
                            {tx.discountAmount > 0 && <span className="block text-[11px] font-normal text-slate-500">đã giảm {formatVnd(tx.discountAmount)}</span>}
                          </td>
                          <td className="whitespace-nowrap px-4 py-3 text-right text-[#B45309] dark:text-amber-400">−{formatVnd(tx.commissionAmount)}</td>
                          <td className="whitespace-nowrap px-4 py-3 text-right text-slate-700">{tx.surchargeAmount ? `+${formatVnd(tx.surchargeAmount)}` : "—"}</td>
                          <td className="whitespace-nowrap px-4 py-3 text-right font-bold text-slate-900">{formatVnd(tx.netAmount)}</td>
                          <td className="whitespace-nowrap px-5 py-3">{settlementBadge(tx)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                <div className="flex items-center justify-between border-t border-slate-100 px-5 py-3 text-sm text-slate-600 sm:px-6">
                  <span>{currentPage * PAGE_SIZE + 1}–{Math.min((currentPage + 1) * PAGE_SIZE, transactions.length)} / {transactions.length}</span>
                  <div className="flex items-center gap-2">
                    <button type="button" disabled={currentPage === 0} onClick={() => setPage(currentPage - 1)} className="rounded-lg border border-slate-200 p-1.5 disabled:opacity-40" aria-label="Trang trước"><ChevronLeftOutlined fontSize="small" /></button>
                    <span className="font-semibold text-slate-800">{currentPage + 1} / {pageCount}</span>
                    <button type="button" disabled={currentPage + 1 >= pageCount} onClick={() => setPage(currentPage + 1)} className="rounded-lg border border-slate-200 p-1.5 disabled:opacity-40" aria-label="Trang sau"><ChevronRightOutlined fontSize="small" /></button>
                  </div>
                </div>
              </>
            )}
          </section>
        </div>
      )}
    </div>
  );
};

export const PartnerRevenuePage = () => {
  useEffect(() => {
    document.title = "Doanh thu & giao dịch | MeGo Partner";
  }, []);

  return <HotelRequired>{(hotel) => <RevenueContent key={hotel.id} hotel={hotel} />}</HotelRequired>;
};

export default PartnerRevenuePage;
