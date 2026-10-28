import { useEffect, useMemo, useState } from "react";
import { toast } from "react-toastify";
import AddOutlined from "@mui/icons-material/AddOutlined";
import ContentCopyOutlined from "@mui/icons-material/ContentCopyOutlined";
import DeleteOutlineOutlined from "@mui/icons-material/DeleteOutlineOutlined";
import EditOutlined from "@mui/icons-material/EditOutlined";
import SearchOffOutlined from "@mui/icons-material/SearchOffOutlined";
import SearchOutlined from "@mui/icons-material/SearchOutlined";
import HotelRequired from "../components/layout/HotelRequired";
import PromotionFormModal from "../components/promotions/PromotionFormModal";
import { conditionsLabel, discountLabel, PROMOTION_STATUS_META, roomTypesLabel, weekdaysLabel } from "../components/promotions/promotionMeta";
import LoadError from "../components/shared/LoadError";
import partnerPromotionApi from "../services/partnerPromotionApi";
import partnerRoomApi from "../services/partnerRoomApi";
import type { HotelSummaryDto, PromotionDto, PromotionRequest, PromotionStatsDto, PromotionStatus, RoomTypeDto } from "../types/backend.types";
import { formatCompactVnd, formatDate, formatVnd } from "../utils/formatters";

type Tab = "ALL" | "RUNNING" | "SCHEDULED" | "PAUSED" | "ENDED";

const TAB_MATCH: Record<Tab, (status: PromotionStatus) => boolean> = {
  ALL: () => true,
  RUNNING: (status) => status === "RUNNING",
  SCHEDULED: (status) => status === "SCHEDULED",
  PAUSED: (status) => status === "PAUSED",
  ENDED: (status) => status === "EXPIRED" || status === "EXHAUSTED",
};

interface LoadState {
  key: string;
  promotions: PromotionDto[] | null;
  stats: PromotionStatsDto | null;
  roomTypes: RoomTypeDto[];
  error: string | null;
}

const KpiTile = ({ label, value, hint, tone = "text-slate-900" }: { label: string; value: string; hint: string; tone?: string }) => (
  <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
    <p className="text-xs font-semibold text-slate-500">{label}</p>
    <p className={`mt-1 whitespace-nowrap text-2xl font-extrabold ${tone}`}>{value}</p>
    <p className="text-xs text-slate-500">{hint}</p>
  </div>
);

const PromotionsContent = ({ hotel }: { hotel: HotelSummaryDto }) => {
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<LoadState>({ key: "", promotions: null, stats: null, roomTypes: [], error: null });
  const [tab, setTab] = useState<Tab>("ALL");
  const [query, setQuery] = useState("");
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<PromotionDto | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);
  const key = `${hotel.id}#${requestId}`;

  useEffect(() => {
    let cancelled = false;
    Promise.all([partnerPromotionApi.list(hotel.id), partnerPromotionApi.stats(hotel.id), partnerRoomApi.listRoomTypes(hotel.id)])
      .then(([promotions, stats, roomTypes]) => { if (!cancelled) setState({ key, promotions, stats, roomTypes, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ key, promotions: null, stats: null, roomTypes: [], error: error instanceof Error ? error.message : "Không tải được khuyến mãi." }); });
    return () => { cancelled = true; };
  }, [hotel.id, key]);

  const reload = () => setRequestId((id) => id + 1);
  const promotions = useMemo(() => state.promotions ?? [], [state.promotions]);
  const visible = useMemo(() => {
    const keyword = query.trim().toLowerCase();
    return promotions.filter((item) => TAB_MATCH[tab](item.status) && (!keyword || `${item.name} ${item.code}`.toLowerCase().includes(keyword)));
  }, [promotions, tab, query]);

  const handleSubmit = async (request: PromotionRequest) => {
    const saved = editing ? await partnerPromotionApi.update(editing.id, request) : await partnerPromotionApi.create(hotel.id, request);
    toast.success(editing ? `Đã lưu "${saved.name}".` : `Đã tạo mã ${saved.code}.`);
    setFormOpen(false);
    setEditing(null);
    reload();
  };

  const toggle = async (promotion: PromotionDto) => {
    const activating = promotion.status === "PAUSED";
    if (!activating && !window.confirm(`Tạm dừng "${promotion.name}"? Khách sẽ không dùng được mã ${promotion.code} cho tới khi bạn bật lại.`)) return;
    setBusyId(promotion.id);
    try {
      await partnerPromotionApi.setActive(promotion.id, activating);
      toast.success(activating ? `Đã bật lại mã ${promotion.code}.` : `Đã tạm dừng mã ${promotion.code}.`);
      reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không cập nhật được trạng thái.");
    } finally {
      setBusyId(null);
    }
  };

  const remove = async (promotion: PromotionDto) => {
    if (!window.confirm(`Xóa chương trình "${promotion.name}" (mã ${promotion.code})? Thao tác này không hoàn tác được.`)) return;
    setBusyId(promotion.id);
    try {
      await partnerPromotionApi.remove(promotion.id);
      toast.success(`Đã xóa mã ${promotion.code}.`);
      reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không xóa được.");
    } finally {
      setBusyId(null);
    }
  };

  const copy = (code: string) => {
    void navigator.clipboard?.writeText(code).then(() => toast.success(`Đã sao chép ${code}.`), () => toast.info(code));
  };

  if (state.error && state.key === key) return <LoadError message={state.error} onRetry={reload} />;
  if (!state.promotions || !state.stats) return <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải khuyến mãi" />;

  const { stats, roomTypes } = state;
  const count = (value: Tab) => promotions.filter((item) => TAB_MATCH[value](item.status)).length;
  const TABS: Array<{ value: Tab; label: string }> = [
    { value: "ALL", label: "Tất cả" },
    { value: "RUNNING", label: "Đang chạy" },
    { value: "SCHEDULED", label: "Sắp diễn ra" },
    { value: "PAUSED", label: "Tạm dừng" },
    { value: "ENDED", label: "Đã kết thúc" },
  ];

  return (
    <div className="space-y-5">
      <section className="flex flex-col gap-4 rounded-3xl border border-slate-200/80 bg-white p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Khuyến mãi & mã giảm giá</h1>
          <p className="mt-1 text-sm text-slate-500">{hotel.name} · mã do khách sạn tài trợ, khách nhập khi đặt phòng</p>
        </div>
        <button type="button" onClick={() => { setEditing(null); setFormOpen(true); }} className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-[#1677FF] px-4 py-2.5 text-sm font-semibold text-white shadow-sm shadow-blue-500/30 hover:bg-blue-600">
          <AddOutlined sx={{ fontSize: 19 }} /> Tạo khuyến mãi
        </button>
      </section>

      <section className="grid grid-cols-2 gap-4 xl:grid-cols-4" aria-label="Thống kê khuyến mãi">
        <KpiTile label="Chương trình đang chạy" value={`${stats.running}/${stats.total}`} hint="Theo ngày hiệu lực hôm nay" />
        <KpiTile label="Tổng lượt dùng mã" value={stats.totalRedemptions.toLocaleString("vi-VN")} hint="Cộng dồn mọi chương trình" />
        <KpiTile label="Doanh thu đơn dùng mã" value={formatCompactVnd(stats.revenueWithCode)} hint={`${stats.bookingsWithCode} đơn trong 30 ngày qua`} tone="text-[#1677FF]" />
        <KpiTile label="Giảm giá đã tài trợ" value={formatCompactVnd(stats.discountGiven)} hint="Trên các đơn đó, 30 ngày qua" tone="text-[#B45309] dark:text-amber-400" />
      </section>

      <section className="rounded-3xl border border-slate-200/80 bg-white">
        <div className="flex flex-col gap-3 p-5 lg:flex-row lg:items-center lg:justify-between sm:p-6">
          <div role="tablist" aria-label="Lọc theo trạng thái" className="-mx-1 flex gap-1 overflow-x-auto px-1 pb-1">
            {TABS.map((item) => (
              <button key={item.value} type="button" role="tab" aria-selected={tab === item.value} onClick={() => setTab(item.value)} className={`whitespace-nowrap rounded-xl px-3 py-1.5 text-sm font-semibold ${tab === item.value ? "bg-[#1677FF] text-white" : "text-slate-600 hover:bg-slate-100"}`}>
                {item.label} <span className="text-xs opacity-75">({count(item.value)})</span>
              </button>
            ))}
          </div>
          <label className="relative w-full lg:w-72">
            <span className="sr-only">Tìm theo tên hoặc mã</span>
            <SearchOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Tên chương trình, mã voucher..." className="w-full rounded-xl border border-slate-200 bg-slate-50 py-2 pl-9 pr-3 text-sm outline-none focus:border-[#1677FF] focus:bg-white" />
          </label>
        </div>

        {visible.length === 0 ? (
          <div className="flex flex-col items-center gap-2 border-t border-slate-100 px-6 py-12 text-center">
            <SearchOffOutlined className="text-slate-300" sx={{ fontSize: 40 }} />
            <p className="font-semibold text-slate-700">{promotions.length ? "Không có chương trình phù hợp" : "Chưa có chương trình khuyến mãi"}</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[1040px] text-left text-sm">
              <thead className="bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-500 dark:bg-white/5">
                <tr>
                  <th scope="col" className="w-[26%] px-5 py-3">Chương trình & điều kiện</th>
                  <th scope="col" className="px-4 py-3">Mã</th>
                  <th scope="col" className="px-4 py-3">Mức giảm</th>
                  <th scope="col" className="px-4 py-3">Hạng phòng</th>
                  <th scope="col" className="px-4 py-3">Hiệu lực</th>
                  <th scope="col" className="px-4 py-3">Lượt dùng</th>
                  <th scope="col" className="px-4 py-3">Trạng thái</th>
                  <th scope="col" className="px-5 py-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {visible.map((promotion) => {
                  const meta = PROMOTION_STATUS_META[promotion.status];
                  const pct = promotion.usageLimit ? Math.min(100, Math.round((promotion.usedCount / promotion.usageLimit) * 100)) : null;
                  const toggleable = promotion.status === "RUNNING" || promotion.status === "SCHEDULED" || promotion.status === "PAUSED";
                  const editable = promotion.status !== "EXPIRED";
                  return (
                    <tr key={promotion.id} className={promotion.status === "EXPIRED" || promotion.status === "EXHAUSTED" ? "text-slate-500" : ""}>
                      <td className="px-5 py-3.5">
                        <p className="font-semibold text-slate-900">{promotion.name}</p>
                        <p className="text-xs text-slate-500">{conditionsLabel(promotion)}</p>
                      </td>
                      <td className="px-4 py-3.5">
                        <button type="button" onClick={() => copy(promotion.code)} className="inline-flex items-center gap-1 rounded-lg border border-dashed border-slate-300 px-2 py-1 font-mono text-xs font-bold text-slate-800 hover:border-[#1677FF]" title="Sao chép mã">
                          {promotion.code} <ContentCopyOutlined sx={{ fontSize: 13 }} className="text-slate-400" />
                        </button>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3.5 font-bold text-slate-900">{discountLabel(promotion)}</td>
                      <td className="max-w-[180px] px-4 py-3.5 text-slate-700"><span className="line-clamp-2" title={roomTypesLabel(promotion.roomTypeIds, roomTypes)}>{roomTypesLabel(promotion.roomTypeIds, roomTypes)}</span></td>
                      <td className="whitespace-nowrap px-4 py-3.5 text-slate-700">
                        {formatDate(promotion.startDate)} – {formatDate(promotion.endDate)}
                        <span className="block text-xs text-slate-500">{weekdaysLabel(promotion.weekdays)}</span>
                      </td>
                      <td className="min-w-[130px] px-4 py-3.5">
                        <p className="text-sm font-semibold text-slate-800">{promotion.usedCount}{promotion.usageLimit ? ` / ${promotion.usageLimit}` : ""}</p>
                        {pct !== null && (
                          <div className="mt-1 h-1.5 overflow-hidden rounded-full bg-slate-100 dark:bg-white/10" title={`${pct}% số lượt`}>
                            <div className={`h-full rounded-full ${pct >= 90 ? "bg-red-500" : "bg-[#1677FF]"}`} style={{ width: `${pct}%` }} />
                          </div>
                        )}
                      </td>
                      <td className="px-4 py-3.5">
                        <div className="flex items-center gap-2">
                          <span className={`whitespace-nowrap rounded-full px-2.5 py-1 text-xs font-bold ${meta.className}`}>{meta.label}</span>
                          {toggleable && (
                            <button
                              type="button"
                              role="switch"
                              aria-checked={promotion.status !== "PAUSED"}
                              aria-label={promotion.status === "PAUSED" ? `Bật lại ${promotion.code}` : `Tạm dừng ${promotion.code}`}
                              disabled={busyId === promotion.id}
                              onClick={() => { void toggle(promotion); }}
                              className={`relative inline-flex h-5 w-9 shrink-0 items-center rounded-full transition-colors disabled:opacity-50 ${promotion.status === "PAUSED" ? "bg-slate-300" : "bg-emerald-500"}`}
                            >
                              <span className={`absolute h-4 w-4 rounded-full bg-white shadow transition-transform ${promotion.status === "PAUSED" ? "translate-x-0.5" : "translate-x-[18px]"}`} />
                            </button>
                          )}
                        </div>
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="flex justify-end gap-1">
                          {editable && (
                            <button type="button" onClick={() => { setEditing(promotion); setFormOpen(true); }} className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100" aria-label={`Sửa ${promotion.name}`} title="Sửa">
                              <EditOutlined sx={{ fontSize: 18 }} />
                            </button>
                          )}
                          {promotion.usedCount === 0 && (
                            <button type="button" disabled={busyId === promotion.id} onClick={() => { void remove(promotion); }} className="rounded-lg p-1.5 text-slate-400 hover:bg-red-50 hover:text-red-500" aria-label={`Xóa ${promotion.name}`} title="Xóa (chỉ khi chưa có lượt dùng)">
                              <DeleteOutlineOutlined sx={{ fontSize: 18 }} />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        <p className="border-t border-slate-100 px-5 py-3 text-xs text-slate-500 sm:px-6">
          Mã đã có lượt dùng không xóa được, chỉ tạm dừng; số tiền giảm hiển thị trên đơn và trừ vào doanh thu của khách sạn ({formatVnd(stats.discountGiven)} trong 30 ngày qua).
        </p>
      </section>

      <PromotionFormModal open={formOpen} promotion={editing} roomTypes={roomTypes} onClose={() => { setFormOpen(false); setEditing(null); }} onSubmit={handleSubmit} />
    </div>
  );
};

export const PartnerPromotionsPage = () => {
  useEffect(() => {
    document.title = "Khuyến mãi & mã giảm giá | MeGo Partner";
  }, []);

  return <HotelRequired>{(hotel) => <PromotionsContent key={hotel.id} hotel={hotel} />}</HotelRequired>;
};

export default PartnerPromotionsPage;
