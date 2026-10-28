import { useEffect, useState } from "react";
import SearchOutlined from "@mui/icons-material/SearchOutlined";
import TaskAltOutlined from "@mui/icons-material/TaskAltOutlined";
import HotelRequired from "../components/layout/HotelRequired";
import ReviewCard, { Stars } from "../components/reviews/ReviewCard";
import LoadError from "../components/shared/LoadError";
import partnerReviewApi, { REVIEW_SLA_HOURS } from "../services/partnerReviewApi";
import partnerRoomApi from "../services/partnerRoomApi";
import type { HotelSummaryDto, ReviewCriteria, ReviewDto, ReviewFilter, ReviewListQuery, ReviewPageDto, RoomTypeDto } from "../types/backend.types";

const CRITERIA_LABELS: Record<keyof ReviewCriteria, string> = {
  cleanliness: "Vệ sinh & sạch sẽ",
  service: "Phục vụ & lễ tân",
  amenities: "Tiện nghi phòng",
  location: "Vị trí",
  value: "Tương xứng giá tiền",
};

const FILTERS: Array<{ value: ReviewFilter; label: string }> = [
  { value: "ALL", label: "Tất cả" },
  { value: "UNREPLIED", label: "Chưa phản hồi" },
  { value: "REPLIED", label: "Đã phản hồi" },
  { value: "WITH_PHOTOS", label: "Có hình ảnh" },
  { value: "NEGATIVE", label: "Tiêu cực (< 3 sao)" },
];

const decimal = (value: number) => value.toLocaleString("vi-VN", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const controlClass = "rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-700 outline-none focus:border-[#1677FF] focus:bg-white";

const ReviewsContent = ({ hotel }: { hotel: HotelSummaryDto }) => {
  const [query, setQuery] = useState<ReviewListQuery>({ filter: "ALL", sort: "NEWEST" });
  const [search, setSearch] = useState("");
  const [roomTypes, setRoomTypes] = useState<RoomTypeDto[]>([]);
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<{ key: string; page: ReviewPageDto | null; error: string | null }>({ key: "", page: null, error: null });
  const key = `${hotel.id}#${requestId}#${JSON.stringify(query)}`;

  // Tìm kiếm: áp dụng sau khi ngừng gõ 300ms
  useEffect(() => {
    const timer = window.setTimeout(() => setQuery((current) => (current.q === (search.trim() || undefined) ? current : { ...current, q: search.trim() || undefined })), 300);
    return () => window.clearTimeout(timer);
  }, [search]);

  useEffect(() => {
    let cancelled = false;
    partnerRoomApi.listRoomTypes(hotel.id).then((data) => { if (!cancelled) setRoomTypes(data); }).catch(() => undefined);
    return () => { cancelled = true; };
  }, [hotel.id]);

  useEffect(() => {
    let cancelled = false;
    partnerReviewApi
      .list(hotel.id, query)
      .then((page) => { if (!cancelled) setState({ key, page, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ key, page: null, error: error instanceof Error ? error.message : "Không tải được đánh giá." }); });
    return () => { cancelled = true; };
  }, [hotel.id, query, key]);

  /** Sau khi trả lời / báo cáo: cập nhật thẻ ngay rồi tải lại để số liệu tổng hợp khớp */
  const handleChange = (updated: ReviewDto) => {
    setState((current) => current.page ? { ...current, page: { ...current.page, content: current.page.content.map((item) => (item.id === updated.id ? updated : item)) } } : current);
    setRequestId((id) => id + 1);
  };

  if (state.error && state.key === key) return <LoadError message={state.error} onRetry={() => setRequestId((id) => id + 1)} />;
  if (!state.page) return <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải đánh giá" />;

  const { summary, content } = state.page;
  const refreshing = state.key !== key;
  const maxBar = Math.max(1, ...Object.values(summary.distribution));
  const replyRate = summary.count ? Math.round((summary.replied / summary.count) * 100) : 0;

  return (
    <div className="space-y-5">
      <section className="rounded-3xl border border-slate-200/80 bg-white p-5 sm:p-6">
        <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Đánh giá từ khách</h1>
        <p className="mt-1 text-sm text-slate-500">{hotel.name} · phản hồi trong {REVIEW_SLA_HOURS} giờ để giữ điểm uy tín trên MeGo</p>
      </section>

      <section className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-4" aria-label="Tổng hợp đánh giá">
        <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
          <p className="text-xs font-semibold text-slate-500">Điểm tổng thể (toàn thời gian)</p>
          <p className="mt-1 text-3xl font-extrabold text-slate-900">{summary.hotelAvgRating !== null ? decimal(summary.hotelAvgRating) : "—"}<span className="text-base font-semibold text-slate-400"> /5</span></p>
          {summary.hotelAvgRating !== null && <Stars value={summary.hotelAvgRating} />}
          <p className="mt-1 text-xs text-slate-500">{summary.hotelReviewCount.toLocaleString("vi-VN")} đánh giá trên hồ sơ khách sạn</p>
          <p className="mt-2 border-t border-slate-100 pt-2 text-xs text-slate-600">{summary.windowDays} ngày qua: <strong>{decimal(summary.average)}</strong> từ {summary.count} đánh giá</p>
        </div>

        <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
          <p className="mb-2 text-xs font-semibold text-slate-500">Phân bố sao ({summary.windowDays} ngày)</p>
          <ul className="space-y-1.5">
            {([5, 4, 3, 2, 1] as const).map((star) => (
              <li key={star} className="flex items-center gap-2 text-xs">
                <button type="button" onClick={() => setQuery({ ...query, rating: query.rating === star ? undefined : star })} aria-pressed={query.rating === star} className={`w-7 font-semibold ${query.rating === star ? "text-[#1677FF]" : "text-slate-600"}`}>{star}★</button>
                <span className="h-2 flex-1 overflow-hidden rounded bg-slate-100 dark:bg-white/10">
                  <span className="block h-full rounded bg-amber-400" style={{ width: `${(summary.distribution[star] / maxBar) * 100}%` }} />
                </span>
                <span className="w-14 text-right text-slate-600">{summary.distribution[star]} <span className="text-slate-400">({summary.count ? Math.round((summary.distribution[star] / summary.count) * 100) : 0}%)</span></span>
              </li>
            ))}
          </ul>
        </div>

        <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
          <p className="mb-2 text-xs font-semibold text-slate-500">Điểm theo tiêu chí ({summary.windowDays} ngày)</p>
          <dl className="space-y-1.5 text-sm">
            {(Object.keys(CRITERIA_LABELS) as Array<keyof ReviewCriteria>).map((criterion) => (
              <div key={criterion} className="flex justify-between gap-2">
                <dt className="text-slate-600">{CRITERIA_LABELS[criterion]}</dt>
                <dd className={`font-bold ${summary.criteria[criterion] < 4 ? "text-amber-600" : "text-slate-900"}`}>{decimal(summary.criteria[criterion])}</dd>
              </div>
            ))}
          </dl>
        </div>

        <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
          <p className="text-xs font-semibold text-slate-500">Tình trạng phản hồi</p>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">{summary.replied}<span className="text-base text-slate-400">/{summary.count}</span> <span className="text-sm font-semibold text-emerald-600">{replyRate}%</span></p>
          <div className="mt-2 h-2 overflow-hidden rounded bg-slate-100 dark:bg-white/10"><span className="block h-full rounded bg-[#1677FF]" style={{ width: `${replyRate}%` }} /></div>
          <p className="mt-2 text-xs text-slate-600">Thời gian phản hồi TB: <strong>{summary.avgResponseHours !== null ? `${decimal(summary.avgResponseHours)} giờ` : "—"}</strong></p>
          {summary.overdue > 0 ? (
            <button type="button" onClick={() => setQuery({ ...query, filter: "UNREPLIED", sort: "OLDEST" })} className="mt-2 w-full rounded-xl bg-red-50 px-3 py-2 text-left text-xs font-semibold text-red-600 hover:bg-red-100 dark:bg-red-500/15 dark:text-red-300">
              {summary.overdue} đánh giá quá {REVIEW_SLA_HOURS} giờ chưa phản hồi →
            </button>
          ) : (
            <p className="mt-2 flex items-center gap-1 text-xs font-semibold text-emerald-600"><TaskAltOutlined sx={{ fontSize: 15 }} /> Không có đánh giá quá hạn</p>
          )}
        </div>
      </section>

      <section className="space-y-3 rounded-3xl border border-slate-200/80 bg-white p-5 sm:p-6">
        <div role="tablist" aria-label="Lọc đánh giá" className="-mx-1 flex gap-1 overflow-x-auto px-1 pb-1">
          {FILTERS.map((item) => (
            <button key={item.value} type="button" role="tab" aria-selected={query.filter === item.value} onClick={() => setQuery({ ...query, filter: item.value })} className={`whitespace-nowrap rounded-xl px-3 py-1.5 text-sm font-semibold ${query.filter === item.value ? "bg-[#1677FF] text-white" : "text-slate-600 hover:bg-slate-100"}`}>
              {item.label} <span className="text-xs opacity-75">({summary.counts[item.value]})</span>
            </button>
          ))}
        </div>
        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-[minmax(0,1.5fr)_repeat(3,minmax(0,1fr))]">
          <label className="relative">
            <span className="sr-only">Tìm theo tên khách, mã đơn hoặc nội dung</span>
            <SearchOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Tên khách, mã đơn, nội dung..." className={`${controlClass} w-full pl-9`} />
          </label>
          <select aria-label="Lọc theo số sao" value={query.rating ?? ""} onChange={(event) => setQuery({ ...query, rating: event.target.value ? Number(event.target.value) : undefined })} className={controlClass}>
            <option value="">Mọi số sao</option>
            {[5, 4, 3, 2, 1].map((star) => <option key={star} value={star}>{star} sao</option>)}
          </select>
          <select aria-label="Lọc theo hạng phòng" value={query.roomTypeId ?? ""} onChange={(event) => setQuery({ ...query, roomTypeId: event.target.value ? Number(event.target.value) : undefined })} className={controlClass}>
            <option value="">Mọi hạng phòng</option>
            {roomTypes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
          </select>
          <select aria-label="Sắp xếp" value={query.sort} onChange={(event) => setQuery({ ...query, sort: event.target.value as ReviewListQuery["sort"] })} className={controlClass}>
            <option value="NEWEST">Mới nhất</option>
            <option value="OLDEST">Cũ nhất</option>
            <option value="LOWEST">Điểm thấp trước</option>
            <option value="HIGHEST">Điểm cao trước</option>
          </select>
        </div>
      </section>

      <div className={`space-y-4 ${refreshing ? "opacity-70" : ""}`} aria-busy={refreshing}>
        {content.length === 0 ? (
          <p className="rounded-3xl border border-dashed border-slate-300 bg-white px-6 py-12 text-center text-sm text-slate-500">Không có đánh giá phù hợp.</p>
        ) : (
          content.map((review) => <ReviewCard key={`${review.id}-${review.reply?.repliedAt ?? ""}-${review.status}`} review={review} onChange={handleChange} />)
        )}
      </div>
    </div>
  );
};

export const PartnerReviewsPage = () => {
  useEffect(() => {
    document.title = "Đánh giá từ khách | MeGo Partner";
  }, []);

  return <HotelRequired>{(hotel) => <ReviewsContent key={hotel.id} hotel={hotel} />}</HotelRequired>;
};

export default PartnerReviewsPage;
