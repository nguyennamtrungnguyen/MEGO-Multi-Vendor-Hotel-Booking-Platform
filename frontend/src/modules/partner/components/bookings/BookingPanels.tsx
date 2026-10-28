import { useEffect, useState, type FormEvent } from "react";
import { toast } from "react-toastify";
import AddOutlined from "@mui/icons-material/AddOutlined";
import DeleteOutlineOutlined from "@mui/icons-material/DeleteOutlineOutlined";
import KeyOutlined from "@mui/icons-material/KeyOutlined";
import ReceiptLongOutlined from "@mui/icons-material/ReceiptLongOutlined";
import RoomServiceOutlined from "@mui/icons-material/RoomServiceOutlined";
import partnerBookingApi, { outstandingAmount } from "../../services/partnerBookingApi";
import partnerRoomApi from "../../services/partnerRoomApi";
import type { BookingDto, RoomDto, SurchargeType } from "../../types/backend.types";
import { formatDate, formatTime, formatVnd } from "../../utils/formatters";
import { roomStatusMeta } from "../roomTypes/roomStatus";
import { PAYMENT_METHOD_LABELS, SURCHARGE_LABELS } from "./bookingMeta";

const cardClass = "rounded-3xl border border-slate-200/80 bg-white p-5";
const inputClass = "w-full rounded-xl border border-slate-200 bg-slate-50/60 px-3 py-2.5 text-sm outline-none focus:border-[#1677FF] focus:bg-white focus:ring-2 focus:ring-blue-100";

interface PanelProps {
  booking: BookingDto;
  today: string;
  onChange: (booking: BookingDto) => void;
}

const errorMessage = (error: unknown, fallback: string) => (error instanceof Error ? error.message : fallback);

/** Nhận phòng: chọn buồng trống cùng hạng phòng. */
export const CheckInPanel = ({ booking, today, onChange }: PanelProps) => {
  const [rooms, setRooms] = useState<RoomDto[] | null>(null);
  const [roomsError, setRoomsError] = useState<string | null>(null);
  const [roomId, setRoomId] = useState<number | "">("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let cancelled = false;
    partnerRoomApi
      .listRooms(booking.roomTypeId)
      .then((data) => { if (!cancelled) setRooms(data); })
      .catch((error: unknown) => { if (!cancelled) setRoomsError(errorMessage(error, "Không tải được danh sách buồng.")); });
    return () => { cancelled = true; };
  }, [booking.roomTypeId]);

  const available = (rooms ?? []).filter((room) => room.status === "AVAILABLE").sort((a, b) => a.roomNumber.localeCompare(b.roomNumber, "vi", { numeric: true }));
  const others = (rooms ?? []).filter((room) => room.status !== "AVAILABLE");
  const notYet = booking.checkIn > today;
  const blocked = booking.hasPendingCancellation ? "Đơn đang có yêu cầu hủy chờ duyệt." : notYet ? `Khách nhận phòng ngày ${formatDate(booking.checkIn)}.` : null;

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (roomId === "") return toast.error("Chọn buồng giao cho khách.");
    setSaving(true);
    try {
      const updated = await partnerBookingApi.checkIn(booking.id, roomId);
      toast.success(`Đã nhận phòng, giao buồng ${updated.roomNumber}.`);
      onChange(updated);
    } catch (error) {
      toast.error(errorMessage(error, "Không nhận phòng được."));
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className={`${cardClass} space-y-4`}>
      <h2 className="flex items-center gap-2 text-base font-bold text-slate-900"><KeyOutlined className="text-[#1677FF]" /> Nhận phòng</h2>
      {booking.expectedArrival && <p className="rounded-xl bg-amber-50 p-3 text-xs font-semibold text-amber-800">Khách báo đến muộn, giữ phòng tới {booking.expectedArrival}.</p>}
      {roomsError ? (
        <p className="text-sm font-semibold text-red-500">{roomsError}</p>
      ) : !rooms ? (
        <div className="h-11 animate-pulse rounded-xl bg-slate-100 dark:bg-white/5" />
      ) : (
        <label className="block text-sm font-semibold text-slate-700">
          Chọn buồng giao cho khách
          <select value={roomId} disabled={!!blocked} onChange={(event) => setRoomId(event.target.value ? Number(event.target.value) : "")} className={`${inputClass} mt-1.5`}>
            <option value="">{available.length ? `— ${available.length} buồng sẵn sàng —` : "Không còn buồng sẵn sàng"}</option>
            {available.map((room) => <option key={room.id} value={room.id}>Buồng {room.roomNumber}{room.floor !== null ? ` · tầng ${room.floor}` : ""}</option>)}
            {others.map((room) => <option key={room.id} value={room.id} disabled>Buồng {room.roomNumber} · {roomStatusMeta(room.status).label}</option>)}
          </select>
        </label>
      )}
      {blocked && <p className="text-xs font-semibold text-amber-600">{blocked}</p>}
      <button type="submit" disabled={saving || !!blocked || roomId === ""} className="flex w-full items-center justify-center gap-2 rounded-xl bg-[#004CCD] px-4 py-3 text-sm font-semibold text-white hover:bg-[#003db3] disabled:cursor-not-allowed disabled:opacity-50">
        {saving && <span className="h-4 w-4 animate-spin rounded-full border-2 border-white border-t-transparent" />}
        Xác nhận nhận phòng
      </button>
    </form>
  );
};

/** Phụ phí dịch vụ phát sinh trong lúc lưu trú. */
export const SurchargePanel = ({ booking, onChange }: Omit<PanelProps, "today">) => {
  const [type, setType] = useState<SurchargeType>("MINIBAR");
  const [description, setDescription] = useState("");
  const [amount, setAmount] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const editable = booking.status === "CHECKED_IN";
  const total = booking.surcharges.reduce((sum, item) => sum + item.amount, 0);

  const handleAdd = async (event: FormEvent) => {
    event.preventDefault();
    const value = Number(amount);
    if (!description.trim()) return setError("Nhập nội dung phụ phí.");
    if (!Number.isInteger(value) || value < 1_000 || value > 50_000_000) return setError("Số tiền từ 1.000 ₫ đến 50.000.000 ₫.");
    setBusy(true);
    try {
      onChange(await partnerBookingApi.addSurcharge(booking.id, { type, description, amount: value }));
      setDescription("");
      setAmount("");
      setError(null);
      toast.success("Đã thêm phụ phí.");
    } catch (err) {
      setError(errorMessage(err, "Không thêm được phụ phí."));
    } finally {
      setBusy(false);
    }
  };

  const remove = async (surchargeId: number, label: string) => {
    if (!window.confirm(`Xóa phụ phí "${label}"?`)) return;
    setBusy(true);
    try {
      onChange(await partnerBookingApi.removeSurcharge(booking.id, surchargeId));
    } catch (err) {
      toast.error(errorMessage(err, "Không xóa được phụ phí."));
    } finally {
      setBusy(false);
    }
  };

  if (!editable && booking.surcharges.length === 0) return null;

  return (
    <section className={`${cardClass} space-y-4`}>
      <h2 className="flex items-center gap-2 text-base font-bold text-slate-900"><RoomServiceOutlined className="text-[#1677FF]" /> Phụ phí dịch vụ</h2>
      {editable && (
        <form onSubmit={handleAdd} noValidate className="space-y-2 rounded-2xl bg-slate-50 p-3 dark:bg-white/5">
          <div className="grid gap-2">
            <select aria-label="Loại phụ phí" value={type} onChange={(event) => setType(event.target.value as SurchargeType)} className={inputClass}>
              {(Object.keys(SURCHARGE_LABELS) as SurchargeType[]).map((value) => <option key={value} value={value}>{SURCHARGE_LABELS[value]}</option>)}
            </select>
            <input aria-label="Số tiền (VND)" type="number" inputMode="numeric" min={0} step={1000} value={amount} onChange={(event) => { setAmount(event.target.value); setError(null); }} placeholder="Số tiền, VD: 120000" className={inputClass} />
          </div>
          <input aria-label="Nội dung phụ phí" value={description} maxLength={200} onChange={(event) => { setDescription(event.target.value); setError(null); }} placeholder="VD: 2 lon bia Heineken" className={inputClass} />
          {error && <p className="text-xs font-semibold text-red-500">{error}</p>}
          <button type="submit" disabled={busy} className="inline-flex w-full items-center justify-center gap-1 rounded-xl bg-blue-50 px-3 py-2 text-sm font-semibold text-[#1677FF] hover:bg-blue-100 disabled:opacity-60 dark:bg-blue-500/15">
            <AddOutlined sx={{ fontSize: 18 }} /> Thêm vào hóa đơn
          </button>
        </form>
      )}
      {booking.surcharges.length === 0 ? (
        <p className="text-sm text-slate-500">Chưa có phụ phí phát sinh.</p>
      ) : (
        <ul className="divide-y divide-slate-100">
          {booking.surcharges.map((item) => (
            <li key={item.id} className="flex items-start gap-3 py-2.5">
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-slate-800">{item.description}</p>
                <p className="text-xs text-slate-500">{SURCHARGE_LABELS[item.type]} · {formatTime(item.createdAt)} {formatDate(item.createdAt)}</p>
              </div>
              <span className="whitespace-nowrap text-sm font-bold text-slate-900">+{formatVnd(item.amount)}</span>
              {editable && (
                <button type="button" disabled={busy} onClick={() => { void remove(item.id, item.description); }} className="rounded-lg p-1 text-slate-400 hover:bg-red-50 hover:text-red-500" aria-label={`Xóa phụ phí ${item.description}`}>
                  <DeleteOutlineOutlined sx={{ fontSize: 17 }} />
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
      <p className="flex justify-between border-t border-slate-100 pt-3 text-sm font-semibold text-slate-700">Tổng phụ phí <span className="text-slate-900">{formatVnd(total)}</span></p>
    </section>
  );
};

const Row = ({ label, value, strong, tone = "text-slate-800" }: { label: string; value: string; strong?: boolean; tone?: string }) => (
  <div className={`flex justify-between gap-3 ${strong ? "text-base font-extrabold" : "text-sm"}`}>
    <span className="text-slate-600">{label}</span>
    <span className={`whitespace-nowrap ${strong ? "text-slate-900" : tone}`}>{value}</span>
  </div>
);

/** Tổng hợp tài chính (tính từ cùng một nguồn) + trả phòng. */
export const FinancePanel = ({ booking, onChange }: Omit<PanelProps, "today">) => {
  const [saving, setSaving] = useState(false);
  const surchargeTotal = booking.surcharges.reduce((sum, item) => sum + item.amount, 0);
  const outstanding = outstandingAmount(booking);
  const refund = booking.cancellation?.status === "APPROVED" ? booking.cancellation.refundAmount ?? 0 : 0;

  const checkOut = async () => {
    const message = outstanding > 0
      ? `Xác nhận trả phòng${booking.roomNumber ? ` buồng ${booking.roomNumber}` : ""} và đã thu ${formatVnd(outstanding)} tại quầy?`
      : `Xác nhận trả phòng${booking.roomNumber ? ` buồng ${booking.roomNumber}` : ""}? Khách đã thanh toán đủ.`;
    if (!window.confirm(message)) return;
    setSaving(true);
    try {
      onChange(await partnerBookingApi.checkOut(booking.id, outstanding));
      toast.success("Đã trả phòng, buồng chuyển sang trạng thái đang dọn.");
    } catch (error) {
      toast.error(errorMessage(error, "Không trả phòng được."));
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className={`${cardClass} space-y-3`}>
      <h2 className="flex items-center gap-2 text-base font-bold text-slate-900"><ReceiptLongOutlined className="text-[#1677FF]" /> Tổng hợp tài chính</h2>
      <Row label={`Tiền phòng (${booking.nights} đêm × ${booking.roomCount} phòng)`} value={formatVnd(booking.roomAmount)} />
      {booking.discountAmount > 0 && <Row label={`Giảm giá${booking.voucherCode ? ` (${booking.voucherCode})` : ""}`} value={`−${formatVnd(booking.discountAmount)}`} tone="text-emerald-600" />}
      <Row label="Tổng đơn" value={formatVnd(booking.totalAmount)} />
      {surchargeTotal > 0 && <Row label="Phụ phí phát sinh" value={`+${formatVnd(surchargeTotal)}`} />}
      <Row label={`Đã thanh toán (${PAYMENT_METHOD_LABELS[booking.paymentMethod]})`} value={`−${formatVnd(booking.paidAmount)}`} tone="text-emerald-600" />
      {refund > 0 && <Row label="Hoàn lại cho khách" value={formatVnd(refund)} tone="text-violet-600" />}
      <div className="border-t border-dashed border-slate-200 pt-3">
        <Row label={booking.status === "CHECKED_IN" ? "Cần thu tại quầy" : "Còn phải thu"} value={formatVnd(Math.max(0, outstanding))} strong />
      </div>
      {booking.status === "CHECKED_IN" && (
        <button type="button" disabled={saving} onClick={() => { void checkOut(); }} className="flex w-full items-center justify-center gap-2 rounded-xl bg-[#004CCD] px-4 py-3 text-sm font-semibold text-white hover:bg-[#003db3] disabled:opacity-60">
          {saving && <span className="h-4 w-4 animate-spin rounded-full border-2 border-white border-t-transparent" />}
          Xác nhận trả phòng{outstanding > 0 ? ` · thu ${formatVnd(outstanding)}` : ""}
        </button>
      )}
    </section>
  );
};
