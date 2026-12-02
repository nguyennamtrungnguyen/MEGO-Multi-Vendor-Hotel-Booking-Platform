import { useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";
import AccessTimeOutlined from "@mui/icons-material/AccessTimeOutlined";
import FlagOutlined from "@mui/icons-material/FlagOutlined";
import ReplyOutlined from "@mui/icons-material/ReplyOutlined";
import StarRounded from "@mui/icons-material/StarRounded";
import VerifiedOutlined from "@mui/icons-material/VerifiedOutlined";
import partnerReviewApi, { REVIEW_SLA_HOURS } from "../../services/partnerReviewApi";
import type { ReviewDto, ReviewReportReason, TravelType } from "../../types/backend.types";
import { formatDate, formatRelativeTime, nameInitials } from "../../utils/formatters";
import { memberTierMeta } from "../bookings/bookingMeta";
import Overlay from "../shared/Overlay";

const TRAVEL_LABELS: Record<TravelType, string> = {
  COUPLE: "Cặp đôi",
  FAMILY: "Gia đình",
  BUSINESS: "Công tác",
  SOLO: "Đi một mình",
  FRIENDS: "Nhóm bạn",
};

const REPORT_REASONS: Array<{ value: ReviewReportReason; label: string }> = [
  { value: "NOT_A_GUEST", label: "Người viết không phải khách lưu trú" },
  { value: "OFFENSIVE", label: "Ngôn từ xúc phạm, thù ghét" },
  { value: "SPAM", label: "Quảng cáo / spam" },
  { value: "WRONG_HOTEL", label: "Đánh giá nhầm khách sạn" },
  { value: "OTHER", label: "Thông tin sai sự thật / lý do khác" },
];

const firstName = (name: string) => name.trim().split(/\s+/).slice(-1)[0] ?? name;

const TEMPLATES = [
  { label: "Cảm ơn", text: (name: string) => `Cảm ơn anh/chị ${name} đã lựa chọn và dành thời gian đánh giá khách sạn. Chúng tôi rất vui khi anh/chị hài lòng và mong sớm được đón tiếp anh/chị lần tới!` },
  { label: "Xin lỗi & khắc phục", text: (name: string) => `Khách sạn thành thật xin lỗi anh/chị ${name} vì trải nghiệm chưa trọn vẹn. Chúng tôi đã chuyển góp ý tới bộ phận liên quan để khắc phục ngay và sẽ liên hệ trực tiếp để hỗ trợ anh/chị.` },
  { label: "Ghi nhận góp ý", text: (name: string) => `Cảm ơn anh/chị ${name} đã góp ý chi tiết. Khách sạn ghi nhận các điểm anh/chị nêu và đang cải thiện để phục vụ tốt hơn.` },
];

export const Stars = ({ value, size = 18 }: { value: number; size?: number }) => (
  <span className="inline-flex" aria-label={`${value} trên 5 sao`}>
    {[1, 2, 3, 4, 5].map((star) => <StarRounded key={star} sx={{ fontSize: size }} className={star <= Math.round(value) ? "text-amber-400" : "text-slate-200 dark:text-white/15"} />)}
  </span>
);

const ReportDialog = ({ review, onClose, onDone }: { review: ReviewDto; onClose: () => void; onDone: (review: ReviewDto) => void }) => {
  const [reason, setReason] = useState<ReviewReportReason>("NOT_A_GUEST");
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const submit = async () => {
    if (note.trim().length < 10) return setError("Mô tả lý do tối thiểu 10 ký tự để MeGo kiểm tra.");
    setSaving(true);
    try {
      onDone(await partnerReviewApi.report(review.id, reason, note));
      toast.success("Đã gửi báo cáo, MeGo sẽ kiểm duyệt trong 24 giờ.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Không gửi được báo cáo.");
      setSaving(false);
    }
  };

  return (
    <Overlay
      open
      onClose={onClose}
      widthClass="max-w-lg"
      title="Báo cáo đánh giá vi phạm"
      subtitle={`Đánh giá của ${review.guestName} · ${review.rating} sao`}
      footer={
        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="rounded-xl px-4 py-2.5 text-sm font-semibold text-slate-600 hover:bg-slate-100">Hủy</button>
          <button type="button" disabled={saving} onClick={() => { void submit(); }} className="rounded-xl bg-red-500 px-5 py-2.5 text-sm font-semibold text-white hover:bg-red-600 disabled:opacity-60">{saving ? "Đang gửi..." : "Gửi báo cáo"}</button>
        </div>
      }
    >
      <div className="space-y-4">
        <p className="rounded-xl bg-amber-50 p-3 text-xs leading-relaxed text-amber-800">Khách sạn không tự ẩn được đánh giá. MeGo sẽ xem xét theo quy định kiểm duyệt; đánh giá chỉ bị ẩn nếu vi phạm.</p>
        <fieldset className="space-y-1.5">
          <legend className="mb-1 text-sm font-semibold text-slate-700">Lý do</legend>
          {REPORT_REASONS.map((item) => (
            <label key={item.value} className="flex cursor-pointer items-center gap-2 text-sm text-slate-700">
              <input type="radio" name="report-reason" checked={reason === item.value} onChange={() => setReason(item.value)} className="accent-red-500" /> {item.label}
            </label>
          ))}
        </fieldset>
        <label className="block text-sm font-semibold text-slate-700">
          Mô tả chi tiết
          <textarea value={note} onChange={(event) => { setNote(event.target.value); setError(null); }} rows={3} maxLength={500} placeholder="VD: Không có mã đặt phòng tương ứng trong ngày khách nêu" className="mt-1.5 w-full resize-y rounded-xl border border-slate-200 bg-slate-50/60 px-3 py-2 text-sm font-normal outline-none focus:border-[#1677FF] focus:bg-white" />
        </label>
        {error && <p role="alert" className="text-sm font-semibold text-red-500">{error}</p>}
      </div>
    </Overlay>
  );
};

export const ReviewCard = ({ review, onChange }: { review: ReviewDto; onChange: (review: ReviewDto) => void }) => {
  const [editing, setEditing] = useState(!review.reply && review.status !== "REPORTED");
  const [draft, setDraft] = useState(review.reply?.content ?? "");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [reporting, setReporting] = useState(false);
  // Thời điểm tính hạn phản hồi: lấy một lần khi thẻ được tạo (thẻ mount lại sau mỗi lần tải)
  const [now] = useState(() => Date.now());
  const ageHours = (now - new Date(review.createdAt).getTime()) / 3_600_000;
  const slaLeft = Math.ceil(REVIEW_SLA_HOURS - ageHours);
  const name = firstName(review.guestName);

  const send = async () => {
    const text = draft.trim();
    if (text.length < 10) return setError("Phản hồi tối thiểu 10 ký tự.");
    setSaving(true);
    try {
      const updated = await partnerReviewApi.reply(review.id, text);
      onChange(updated);
      setEditing(false);
      setError(null);
      toast.success(review.reply ? "Đã cập nhật phản hồi." : "Đã đăng phản hồi công khai.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Không gửi được phản hồi.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <article className={`rounded-3xl border bg-white p-5 ${!review.reply && slaLeft <= 0 && review.status !== "REPORTED" ? "border-red-200" : "border-slate-200/80"}`} aria-label={`Đánh giá của ${review.guestName}`}>
      <header className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div className="flex min-w-0 gap-3">
          <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-blue-100 text-sm font-bold text-[#1677FF]">{nameInitials(review.guestName)}</span>
          <div className="min-w-0">
            <p className="flex flex-wrap items-center gap-1.5 font-bold text-slate-900">
              {review.guestName}
              {memberTierMeta(review.memberTier) && <span className={`rounded px-1.5 py-0.5 text-[10px] font-bold ${memberTierMeta(review.memberTier)!.className}`}>{memberTierMeta(review.memberTier)!.label}</span>}
              {review.bookingId && <span className="inline-flex items-center gap-0.5 text-[11px] font-semibold text-emerald-600"><VerifiedOutlined sx={{ fontSize: 14 }} /> Đã lưu trú</span>}
            </p>
            <p className="text-xs text-slate-500">
              {review.bookingId ? <Link to={`/partner/bookings/${review.bookingId}`} className="font-semibold text-[#1677FF] hover:underline">#{review.bookingCode}</Link> : `#${review.bookingCode}`}
              {" · "}{review.roomTypeName} · {formatDate(review.stayFrom)} – {formatDate(review.stayTo)} · {TRAVEL_LABELS[review.travelType]}
            </p>
          </div>
        </div>
        <div className="flex shrink-0 flex-col items-start gap-1 sm:items-end">
          <span className="flex items-center gap-1.5"><Stars value={review.rating} /> <strong className="text-slate-900">{review.rating.toFixed(1).replace(".", ",")}</strong></span>
          <span className="text-xs text-slate-500" title={new Date(review.createdAt).toLocaleString("vi-VN")}>{formatRelativeTime(review.createdAt)}</span>
          {review.status === "REPORTED" ? (
            <span className="rounded-full bg-amber-50 px-2 py-0.5 text-[11px] font-bold text-amber-700 dark:bg-amber-400/15 dark:text-amber-300">Đã báo cáo · chờ MeGo kiểm duyệt</span>
          ) : !review.reply && (
            <span className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-bold ${slaLeft <= 0 ? "bg-red-50 text-red-600 dark:bg-red-500/15 dark:text-red-300" : "bg-blue-50 text-[#004CCD] dark:bg-blue-500/20 dark:text-blue-300"}`}>
              <AccessTimeOutlined sx={{ fontSize: 13 }} /> {slaLeft <= 0 ? "Quá hạn phản hồi" : `Còn ${slaLeft} giờ để phản hồi`}
            </span>
          )}
        </div>
      </header>

      <h3 className="mt-4 font-bold text-slate-900">“{review.title}”</h3>
      <p className="mt-1 text-sm leading-relaxed text-slate-700">{review.content}</p>
      {review.language === "en" && <p className="mt-1 text-[11px] font-semibold uppercase text-slate-400">Tiếng Anh</p>}

      {review.photoUrls.length > 0 && (
        <div className="mt-3 flex gap-2 overflow-x-auto">
          {review.photoUrls.map((url, index) => (
            <a key={`${url}-${index}`} href={url} target="_blank" rel="noreferrer" className="shrink-0">
              <img src={url} alt={`Ảnh khách đăng ${index + 1}`} loading="lazy" className="h-20 w-28 rounded-xl object-cover" />
            </a>
          ))}
        </div>
      )}

      {review.report && (
        <p className="mt-3 rounded-xl bg-slate-50 p-3 text-xs text-slate-600 dark:bg-white/5">
          <strong>Lý do báo cáo:</strong> {REPORT_REASONS.find((item) => item.value === review.report?.reason)?.label}. {review.report.note}
        </p>
      )}

      {review.reply && !editing ? (
        <div className="mt-4 rounded-2xl border-l-4 border-[#1677FF] bg-blue-50/50 p-4 dark:bg-blue-500/10">
          <div className="mb-1 flex items-center justify-between gap-2">
            <p className="text-xs font-bold text-slate-800">Phản hồi của khách sạn · {formatRelativeTime(review.reply.repliedAt)}</p>
            <button type="button" onClick={() => { setDraft(review.reply?.content ?? ""); setEditing(true); }} className="text-xs font-semibold text-[#1677FF] hover:underline">Sửa phản hồi</button>
          </div>
          <p className="text-sm leading-relaxed text-slate-700">{review.reply.content}</p>
        </div>
      ) : editing ? (
        <div className="mt-4 space-y-2 rounded-2xl bg-slate-50 p-4 dark:bg-white/5">
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-xs font-semibold text-slate-500">Mẫu nhanh:</span>
            {TEMPLATES.map((template) => (
              <button key={template.label} type="button" onClick={() => { setDraft(template.text(name)); setError(null); }} className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs font-semibold text-slate-700 hover:border-blue-300">
                {template.label}
              </button>
            ))}
          </div>
          <textarea
            aria-label={`Phản hồi đánh giá của ${review.guestName}`}
            value={draft}
            onChange={(event) => { setDraft(event.target.value); setError(null); }}
            rows={3}
            maxLength={1000}
            placeholder="Phản hồi công khai, khách và mọi người xem được"
            className="w-full resize-y rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm outline-none focus:border-[#1677FF]"
          />
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs text-slate-400">{draft.trim().length}/1000</span>
            <div className="flex gap-2">
              {review.reply && <button type="button" onClick={() => { setEditing(false); setError(null); }} className="rounded-xl px-3 py-2 text-sm font-semibold text-slate-600 hover:bg-slate-100">Hủy</button>}
              <button type="button" disabled={saving} onClick={() => { void send(); }} className="inline-flex items-center gap-1.5 rounded-xl bg-[#004CCD] px-4 py-2 text-sm font-semibold text-white hover:bg-[#003db3] disabled:opacity-60">
                <ReplyOutlined sx={{ fontSize: 17 }} /> {saving ? "Đang gửi..." : review.reply ? "Lưu phản hồi" : "Đăng phản hồi"}
              </button>
            </div>
          </div>
          {error && <p role="alert" className="text-xs font-semibold text-red-500">{error}</p>}
        </div>
      ) : null}

      {review.status !== "REPORTED" && (
        <div className="mt-3 flex justify-end">
          <button type="button" onClick={() => setReporting(true)} className="inline-flex items-center gap-1 text-xs font-semibold text-slate-500 hover:text-red-600">
            <FlagOutlined sx={{ fontSize: 15 }} /> Báo cáo vi phạm
          </button>
        </div>
      )}

      {reporting && <ReportDialog review={review} onClose={() => setReporting(false)} onDone={(updated) => { setReporting(false); setEditing(false); onChange(updated); }} />}
    </article>
  );
};

export default ReviewCard;
