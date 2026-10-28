import { useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";
import AccessTimeOutlined from "@mui/icons-material/AccessTimeOutlined";
import CalculateOutlined from "@mui/icons-material/CalculateOutlined";
import partnerBookingApi from "../../services/partnerBookingApi";
import type { BookingDto, HotelPolicyDto } from "../../types/backend.types";
import { penaltyError, quoteCancellation } from "../../utils/cancellationRules";
import { addDays, formatDate, formatDayMonth, formatTime, formatVnd, todayIso } from "../../utils/formatters";
import { MEMBER_TIER_META, PAYMENT_METHOD_LABELS } from "./bookingMeta";

/** Thời hạn khách sạn phải phản hồi yêu cầu hủy (giờ) */
export const CANCEL_SLA_HOURS = 24;

const cardClass = "rounded-3xl border border-slate-200/80 bg-white p-5";
const textareaClass = "mt-1.5 w-full resize-y rounded-xl border bg-slate-50/60 px-3 py-2 text-sm font-normal outline-none focus:bg-white";

const errorMessage = (error: unknown, fallback: string) => (error instanceof Error ? error.message : fallback);

const GuestLine = ({ booking }: { booking: BookingDto }) => (
  <div className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-3">
    <div>
      <p className="text-xs font-semibold uppercase text-slate-500">Khách hàng</p>
      <p className="font-bold text-slate-900">
        {booking.guestName}
        {booking.memberTier && <span className={`ml-1.5 rounded px-1.5 py-0.5 text-[10px] font-bold ${MEMBER_TIER_META[booking.memberTier].className}`}>{MEMBER_TIER_META[booking.memberTier].label}</span>}
      </p>
      <a href={`tel:${booking.guestPhone}`} className="text-slate-600 hover:text-[#1677FF]">{booking.guestPhone}</a>
    </div>
    <div>
      <p className="text-xs font-semibold uppercase text-slate-500">Hạng phòng</p>
      <p className="line-clamp-2 font-semibold text-slate-800">{booking.roomTypeName}</p>
      <p className="text-slate-600">{formatDayMonth(booking.checkIn)} → {formatDate(booking.checkOut)} · {booking.nights} đêm</p>
    </div>
    <div>
      <p className="text-xs font-semibold uppercase text-slate-500">Thanh toán</p>
      <p className="font-semibold text-slate-800">{formatVnd(booking.paidAmount)} / {formatVnd(booking.totalAmount)}</p>
      <p className="text-slate-600">{PAYMENT_METHOD_LABELS[booking.paymentMethod]}</p>
    </div>
  </div>
);

const slaLabel = (requestedAt: string, now: number) => {
  const remainingMinutes = Math.round((new Date(requestedAt).getTime() + CANCEL_SLA_HOURS * 3_600_000 - now) / 60_000);
  if (remainingMinutes <= 0) return { text: "Quá hạn phản hồi", urgent: true };
  const hours = Math.floor(remainingMinutes / 60);
  return { text: `Còn ${hours ? `${hours} giờ ` : ""}${remainingMinutes % 60} phút để phản hồi`, urgent: remainingMinutes < 4 * 60 };
};

interface CardProps {
  booking: BookingDto;
  policy: HotelPolicyDto | null;
  now: number;
  onDone: () => void;
}

/** Thẻ yêu cầu hủy chờ duyệt: bảng tính phí theo chính sách + chỉnh tay + duyệt / từ chối. */
export const CancellationRequestCard = ({ booking, policy, now, onDone }: CardProps) => {
  const requestedAt = booking.cancellation?.requestedAt ?? booking.createdAt;
  const quote = quoteCancellation(booking, policy, requestedAt);
  const [penalty, setPenalty] = useState(String(quote.penalty));
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const sla = slaLabel(requestedAt, now);
  const penaltyValue = Number(penalty);
  const penaltyProblem = penalty.trim() === "" ? "Nhập phí hủy." : penaltyError(penaltyValue, booking.paidAmount);
  const refund = penaltyProblem ? null : booking.paidAmount - penaltyValue;
  const adjusted = !penaltyProblem && penaltyValue !== quote.penalty;

  const approve = async () => {
    if (penaltyProblem) return setError(penaltyProblem);
    if (adjusted && note.trim().length < 5) return setError("Phí hủy khác chính sách: ghi rõ lý do điều chỉnh (ít nhất 5 ký tự).");
    if (!window.confirm(`Duyệt hủy đơn #${booking.code}?\nPhí hủy: ${formatVnd(penaltyValue)} · Hoàn cho khách: ${formatVnd(refund ?? 0)}.\nPhòng các đêm còn lại sẽ được mở bán lại.`)) return;
    setBusy(true);
    try {
      await partnerBookingApi.approveCancellation(booking.id, penaltyValue, note);
      toast.success(`Đã duyệt hủy đơn #${booking.code}.`);
      onDone();
    } catch (err) {
      setError(errorMessage(err, "Không duyệt được yêu cầu hủy."));
      setBusy(false);
    }
  };

  const reject = async () => {
    if (note.trim().length < 5) return setError("Nhập lý do từ chối (ít nhất 5 ký tự) để gửi cho khách.");
    if (!window.confirm(`Từ chối yêu cầu hủy đơn #${booking.code}? Đơn vẫn giữ nguyên và khách nhận được lý do bạn ghi.`)) return;
    setBusy(true);
    try {
      await partnerBookingApi.rejectCancellation(booking.id, note);
      toast.success(`Đã từ chối yêu cầu hủy đơn #${booking.code}.`);
      onDone();
    } catch (err) {
      setError(errorMessage(err, "Không từ chối được yêu cầu hủy."));
      setBusy(false);
    }
  };

  return (
    <article className={`${cardClass} space-y-4`} aria-label={`Yêu cầu hủy đơn ${booking.code}`}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2">
          <Link to={`/partner/bookings/${booking.id}`} className="text-lg font-extrabold text-[#1677FF] hover:underline">#{booking.code}</Link>
          <span className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-xs font-bold ${sla.urgent ? "bg-red-50 text-red-600" : "bg-amber-50 text-amber-700"}`}>
            <AccessTimeOutlined sx={{ fontSize: 14 }} /> {sla.text}
          </span>
        </div>
        <p className="text-xs text-slate-500">Gửi lúc {formatTime(requestedAt)} {formatDate(requestedAt)}</p>
      </div>

      <GuestLine booking={booking} />

      <blockquote className="rounded-2xl bg-slate-50 p-3 text-sm text-slate-700 dark:bg-white/5">
        <span className="font-semibold">Lý do của khách:</span> “{booking.cancellation?.reason}”
      </blockquote>

      <div className="rounded-2xl border border-slate-200 p-4">
        <p className="mb-3 flex items-center gap-1.5 text-sm font-bold text-slate-900"><CalculateOutlined sx={{ fontSize: 18 }} className="text-[#1677FF]" /> Tính phí hủy</p>
        <div className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-3">
          <div>
            <p className="text-xs text-slate-500">Theo chính sách</p>
            <p className="font-bold text-slate-900">{formatVnd(quote.penalty)}</p>
            <p className="text-xs text-slate-500">{quote.explanation}</p>
          </div>
          <label className="text-xs text-slate-500">
            Phí hủy áp dụng (VND)
            <input
              type="number"
              inputMode="numeric"
              min={0}
              max={booking.paidAmount}
              step={1000}
              value={penalty}
              onChange={(event) => { setPenalty(event.target.value); setError(null); }}
              className={`mt-1 w-full rounded-xl border px-3 py-2 text-sm font-bold text-slate-900 outline-none focus:ring-2 ${penaltyProblem ? "border-red-400 focus:ring-red-200" : "border-slate-200 bg-slate-50/60 focus:border-[#1677FF] focus:ring-blue-100"}`}
            />
            {penaltyProblem ? <span className="mt-1 block font-semibold text-red-500">{penaltyProblem}</span> : adjusted && <span className="mt-1 block font-semibold text-amber-600">Khác mức chính sách</span>}
          </label>
          <div>
            <p className="text-xs text-slate-500">Hoàn cho khách</p>
            <p className="text-lg font-extrabold text-emerald-600">{refund === null ? "—" : formatVnd(refund)}</p>
            {booking.paidAmount === 0 && <p className="text-xs text-slate-500">Khách chưa thanh toán trước, không phát sinh hoàn tiền.</p>}
          </div>
        </div>
      </div>

      <label className="block text-sm font-semibold text-slate-700">
        Ghi chú gửi khách
        <textarea value={note} onChange={(event) => { setNote(event.target.value); setError(null); }} rows={2} maxLength={500} placeholder="Bắt buộc khi từ chối hoặc khi chỉnh phí khác chính sách" className={`${textareaClass} border-slate-200 focus:border-[#1677FF]`} />
      </label>
      {error && <p role="alert" className="text-sm font-semibold text-red-500">{error}</p>}

      <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        <button type="button" disabled={busy} onClick={() => { void reject(); }} className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">
          Từ chối hủy
        </button>
        <button type="button" disabled={busy} onClick={() => { void approve(); }} className="rounded-xl bg-red-500 px-4 py-2.5 text-sm font-semibold text-white hover:bg-red-600 disabled:opacity-50">
          Duyệt hủy · hoàn {refund === null ? "—" : formatVnd(refund)}
        </button>
      </div>
    </article>
  );
};

/** Thẻ đơn quá giờ nhận phòng: ghi No-show hoặc gia hạn giờ đến. */
export const OverdueArrivalCard = ({ booking, policy, onDone }: Omit<CardProps, "now">) => {
  const today = todayIso();
  const [note, setNote] = useState("");
  const [time, setTime] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const lastNight = addDays(booking.checkOut, -1);
  const releaseFrom = booking.checkIn > today ? booking.checkIn : today;
  const releaseNights = releaseFrom > lastNight ? 0 : Math.round((Date.parse(lastNight) - Date.parse(releaseFrom)) / 86_400_000) + 1;
  const arrivingToday = booking.checkIn === today;

  const markNoShow = async () => {
    if (!window.confirm(`Ghi nhận No-show cho đơn #${booking.code} (${booking.guestName})?\n${releaseNights ? `${releaseNights} đêm còn lại sẽ được trả về tồn kho để bán lại.` : "Không còn đêm nào để trả về tồn kho."}`)) return;
    setBusy(true);
    try {
      await partnerBookingApi.markNoShow(booking.id, note);
      toast.success(`Đã ghi nhận No-show đơn #${booking.code}.`);
      onDone();
    } catch (err) {
      setError(errorMessage(err, "Không ghi nhận được No-show."));
      setBusy(false);
    }
  };

  const extend = async () => {
    if (!time) return setError("Chọn giờ khách dự kiến đến.");
    setBusy(true);
    try {
      await partnerBookingApi.extendArrival(booking.id, time);
      toast.success(`Đã giữ phòng cho khách tới ${time}.`);
      onDone();
    } catch (err) {
      setError(errorMessage(err, "Không gia hạn được."));
      setBusy(false);
    }
  };

  return (
    <article className={`${cardClass} space-y-4`} aria-label={`Đơn quá giờ nhận phòng ${booking.code}`}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Link to={`/partner/bookings/${booking.id}`} className="text-lg font-extrabold text-[#1677FF] hover:underline">#{booking.code}</Link>
        <span className="rounded-full bg-red-50 px-2.5 py-1 text-xs font-bold text-red-600">
          {arrivingToday ? `Quá ${(booking.expectedArrival ?? policy?.checkInUntil ?? "").slice(0, 5)} hôm nay` : `Đến ngày ${formatDate(booking.checkIn)}, chưa nhận phòng`}
        </span>
      </div>
      <GuestLine booking={booking} />
      <label className="block text-sm font-semibold text-slate-700">
        Ghi chú (không bắt buộc)
        <textarea value={note} onChange={(event) => setNote(event.target.value)} rows={2} maxLength={300} placeholder="VD: Đã gọi 2 lần và nhắn Zalo, khách không phản hồi" className={`${textareaClass} border-slate-200 focus:border-[#1677FF]`} />
      </label>
      {error && <p role="alert" className="text-sm font-semibold text-red-500">{error}</p>}
      <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-end">
        {arrivingToday && (
          <div className="flex items-end gap-2">
            <label className="text-xs font-semibold text-slate-500">
              Khách báo đến lúc
              <input type="time" value={time} onChange={(event) => { setTime(event.target.value); setError(null); }} className="mt-1 block rounded-xl border border-slate-200 bg-slate-50/60 px-3 py-2 text-sm outline-none focus:border-[#1677FF]" />
            </label>
            <button type="button" disabled={busy} onClick={() => { void extend(); }} className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">
              Giữ phòng tới giờ này
            </button>
          </div>
        )}
        <button type="button" disabled={busy} onClick={() => { void markNoShow(); }} className="rounded-xl bg-rose-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-50">
          Ghi nhận No-show
        </button>
      </div>
    </article>
  );
};
