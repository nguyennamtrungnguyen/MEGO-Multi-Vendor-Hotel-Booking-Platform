import { useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";
import AccessTimeOutlined from "@mui/icons-material/AccessTimeOutlined";
import CalculateOutlined from "@mui/icons-material/CalculateOutlined";
import partnerBookingApi from "../../services/partnerBookingApi";
import type { BookingDto, HotelPolicyDto } from "../../types/backend.types";
import { amountPaid, quoteCancellation, refundError } from "../../utils/cancellationRules";
import { addDays, formatDate, formatDayMonth, formatTime, formatVnd, todayIso } from "../../utils/formatters";
import { memberTierMeta, paymentMethodLabel } from "./bookingMeta";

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
        {memberTierMeta(booking.memberTier) && <span className={`ml-1.5 rounded px-1.5 py-0.5 text-[10px] font-bold ${memberTierMeta(booking.memberTier)!.className}`}>{memberTierMeta(booking.memberTier)!.label}</span>}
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
      <p className="text-slate-600">{paymentMethodLabel(booking.paymentMethod)}</p>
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

/** Thẻ yêu cầu hủy chờ duyệt: gợi ý hoàn tiền theo chính sách, khách sạn nhập số tiền hoàn rồi duyệt / từ chối. */
export const CancellationRequestCard = ({ booking, policy, now, onDone }: CardProps) => {
  const requestedAt = booking.cancellation?.requestedAt ?? booking.createdAt;
  const paid = amountPaid(booking);
  const quote = quoteCancellation({ ...booking, paidAmount: paid }, policy, requestedAt);
  const [refundInput, setRefundInput] = useState(String(quote.refund));
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const sla = slaLabel(requestedAt, now);
  const refundValue = Number(refundInput);
  const refundProblem = refundInput.trim() === "" ? "Nhập số tiền hoàn cho khách." : refundError(refundValue, paid);
  const kept = refundProblem ? null : paid - refundValue;
  const adjusted = !refundProblem && refundValue !== quote.refund;

  const approve = async () => {
    if (refundProblem) return setError(refundProblem);
    if (adjusted && note.trim().length < 5) return setError("Số tiền hoàn khác gợi ý theo chính sách: ghi rõ lý do (ít nhất 5 ký tự).");
    if (!window.confirm(`Duyệt hủy đơn #${booking.code}?\nHoàn cho khách: ${formatVnd(refundValue)}${kept ? ` · Khách sạn giữ lại: ${formatVnd(kept)}` : ""}.\nPhòng các đêm còn lại sẽ được mở bán lại.`)) return;
    setBusy(true);
    try {
      await partnerBookingApi.approveCancellation(booking.id, refundValue, note);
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
        <p className="mb-3 flex items-center gap-1.5 text-sm font-bold text-slate-900"><CalculateOutlined sx={{ fontSize: 18 }} className="text-[#1677FF]" /> Số tiền hoàn cho khách</p>
        <div className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-3">
          <div>
            <p className="text-xs text-slate-500">Khách đã thanh toán</p>
            <p className="font-bold text-slate-900">{formatVnd(paid)}</p>
            {booking.paymentStatus === "AWAITING_CONFIRMATION" && <p className="text-xs font-semibold text-amber-600">Khách báo đã thanh toán, bạn chưa xác nhận đã nhận tiền.</p>}
            <p className="text-xs text-slate-500">Gợi ý theo chính sách: hoàn {formatVnd(quote.refund)}. {quote.explanation}</p>
          </div>
          <label className="text-xs text-slate-500">
            Số tiền hoàn cho khách (VND)
            <input
              type="number"
              inputMode="numeric"
              min={0}
              max={paid}
              step={1000}
              value={refundInput}
              onChange={(event) => { setRefundInput(event.target.value); setError(null); }}
              className={`mt-1 w-full rounded-xl border px-3 py-2 text-sm font-bold text-slate-900 outline-none focus:ring-2 ${refundProblem ? "border-red-400 focus:ring-red-200" : "border-slate-200 bg-slate-50/60 focus:border-[#1677FF] focus:ring-blue-100"}`}
            />
            {refundProblem ? <span className="mt-1 block font-semibold text-red-500">{refundProblem}</span> : adjusted && <span className="mt-1 block font-semibold text-amber-600">Khác gợi ý theo chính sách</span>}
          </label>
          <div>
            <p className="text-xs text-slate-500">Khách sạn giữ lại</p>
            <p className="text-lg font-extrabold text-slate-900">{kept === null ? "—" : formatVnd(kept)}</p>
            {paid === 0 && <p className="text-xs text-slate-500">Khách chưa thanh toán trước, không phát sinh hoàn tiền.</p>}
          </div>
        </div>
      </div>

      <label className="block text-sm font-semibold text-slate-700">
        Ghi chú gửi khách
        <textarea value={note} onChange={(event) => { setNote(event.target.value); setError(null); }} rows={2} maxLength={500} placeholder="Bắt buộc khi từ chối hoặc khi số tiền hoàn khác gợi ý theo chính sách" className={`${textareaClass} border-slate-200 focus:border-[#1677FF]`} />
      </label>
      {error && <p role="alert" className="text-sm font-semibold text-red-500">{error}</p>}

      <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        <button type="button" disabled={busy} onClick={() => { void reject(); }} className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">
          Từ chối hủy
        </button>
        <button type="button" disabled={busy} onClick={() => { void approve(); }} className="rounded-xl bg-red-500 px-4 py-2.5 text-sm font-semibold text-white hover:bg-red-600 disabled:opacity-50">
          Duyệt hủy · hoàn {refundProblem ? "—" : formatVnd(refundValue)}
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
