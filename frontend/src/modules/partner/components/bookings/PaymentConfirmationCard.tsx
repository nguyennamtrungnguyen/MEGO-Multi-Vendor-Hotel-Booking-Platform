import { useState } from "react";
import { toast } from "react-toastify";
import PaymentsOutlined from "@mui/icons-material/PaymentsOutlined";
import partnerBookingApi from "../../services/partnerBookingApi";
import type { BookingDto } from "../../types/backend.types";
import { formatVnd } from "../../utils/formatters";
import { PAYMENT_METHOD_LABELS } from "./bookingMeta";

const cardClass = "rounded-3xl border border-slate-200/80 bg-white p-5";

/**
 * Đơn khách đã thanh toán, chờ khách sạn xác nhận đã nhận tiền. Có thể xác nhận cả khi khách chưa tải ảnh giao dịch
 * (tự đối chiếu sao kê); không nhận được tiền thì từ chối kèm lý do để khách gửi lại ảnh.
 */
export const PaymentConfirmationCard = ({ booking, onChange }: { booking: BookingDto; onChange: (booking: BookingDto) => void }) => {
  const rejected = booking.paymentStatus === "REJECTED";
  const [reason, setReason] = useState("");
  const [rejecting, setRejecting] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const confirm = async () => {
    const warning = booking.paymentProofUrl ? "" : "\nLưu ý: khách chưa tải ảnh giao dịch.";
    if (!window.confirm(`Xác nhận đã nhận ${formatVnd(booking.totalAmount)} cho đơn #${booking.code}?${warning}\nĐơn sẽ chuyển sang Đã xác nhận.`)) return;
    setBusy(true);
    try {
      onChange(await partnerBookingApi.confirmPayment(booking.id));
      toast.success(`Đã xác nhận thanh toán đơn #${booking.code}.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Không xác nhận được thanh toán.");
      setBusy(false);
    }
  };

  const reject = async () => {
    if (reason.trim().length < 5) return setError("Nhập lý do từ chối (ít nhất 5 ký tự) để gửi cho khách.");
    setBusy(true);
    try {
      onChange(await partnerBookingApi.rejectPayment(booking.id, reason));
      toast.success("Đã từ chối xác nhận thanh toán, khách sẽ được báo để gửi lại ảnh.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Không từ chối được thanh toán.");
      setBusy(false);
    }
  };

  return (
    <section className={`${cardClass} space-y-4 border-amber-200 bg-amber-50/60`} aria-label="Xác nhận thanh toán">
      <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
        <PaymentsOutlined className="text-amber-600" />
        {rejected ? "Đã từ chối xác nhận thanh toán" : "Khách đã thanh toán, chờ bạn xác nhận"}
      </h2>
      <div className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-3">
        <div><p className="text-xs font-semibold text-slate-500">Số tiền</p><p className="text-lg font-extrabold text-slate-900">{formatVnd(booking.totalAmount)}</p></div>
        <div><p className="text-xs font-semibold text-slate-500">Hình thức</p><p className="font-semibold text-slate-800">{PAYMENT_METHOD_LABELS[booking.paymentMethod] ?? booking.paymentMethod}</p></div>
        <div><p className="text-xs font-semibold text-slate-500">Ảnh giao dịch</p><p className="font-semibold text-slate-800">{booking.paymentProofUrl ? "Đã tải lên" : "Chưa có"}</p></div>
      </div>
      {booking.paymentProofUrl ? (
        <a href={booking.paymentProofUrl} target="_blank" rel="noreferrer" className="block w-fit">
          <img src={booking.paymentProofUrl} alt="Ảnh giao dịch của khách" className="max-h-64 rounded-xl border border-white object-contain shadow-sm" />
          <span className="mt-1 block text-xs text-[#1677FF] underline">Mở ảnh đầy đủ</span>
        </a>
      ) : (
        <p className="rounded-xl bg-white/80 p-3 text-xs text-slate-600">Khách chưa tải ảnh giao dịch (có thể bổ sung sau). Bạn vẫn xác nhận được nếu đã thấy tiền về tài khoản.</p>
      )}
      {rejected && <p className="text-sm text-red-600">Lý do đã gửi khách: {booking.paymentNote}. Đang chờ khách gửi lại ảnh giao dịch.</p>}

      {rejecting && (
        <label className="block text-sm font-semibold text-slate-700">
          Lý do từ chối (gửi cho khách)
          <textarea value={reason} onChange={(event) => { setReason(event.target.value); setError(null); }} rows={2} maxLength={500}
            placeholder="VD: Chưa thấy tiền về tài khoản / ảnh không khớp số tiền"
            className="mt-1.5 w-full resize-y rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm font-normal outline-none focus:border-[#1677FF]" />
        </label>
      )}
      {error && <p role="alert" className="text-sm font-semibold text-red-500">{error}</p>}

      <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        {rejecting ? (
          <>
            <button type="button" disabled={busy} onClick={() => { setRejecting(false); setError(null); }} className="rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">Hủy</button>
            <button type="button" disabled={busy} onClick={() => { void reject(); }} className="rounded-xl bg-red-500 px-4 py-2.5 text-sm font-semibold text-white hover:bg-red-600 disabled:opacity-50">Gửi từ chối</button>
          </>
        ) : (
          <>
            {!rejected && <button type="button" disabled={busy} onClick={() => setRejecting(true)} className="rounded-xl border border-red-200 bg-white px-4 py-2.5 text-sm font-semibold text-red-600 hover:bg-red-50 disabled:opacity-50">Từ chối</button>}
            <button type="button" disabled={busy || rejected} onClick={() => { void confirm(); }} className="rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">Xác nhận đã nhận tiền</button>
          </>
        )}
      </div>
    </section>
  );
};
