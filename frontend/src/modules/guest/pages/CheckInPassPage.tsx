import { useSearchParams } from "react-router-dom";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import ScheduleIcon from "@mui/icons-material/Schedule";
import CancelIcon from "@mui/icons-material/Cancel";

export default function CheckInPassPage() {
  const [params] = useSearchParams();

  const code = params.get("code") || "—";
  const hotel = params.get("hotel") || "Khách sạn MeGo";
  const guest = params.get("guest") || "—";
  const phone = params.get("phone") || "";
  const room = params.get("room") || "—";
  const rooms = params.get("rooms") || "1";
  const guests = params.get("guests") || "2";
  const checkIn = params.get("checkIn") || "—";
  const checkOut = params.get("checkOut") || "—";
  const nights = params.get("nights") || "1";
  const payStatus = params.get("payStatus") || "UNPAID";
  const payMethod = params.get("payMethod") || "";
  const total = params.get("total") || "0 ₫";

  const isPaid = payStatus === "PAID";
  const isRejected = payStatus === "REJECTED";

  const payLabel = isPaid
    ? "Đã thanh toán"
    : payStatus === "AWAITING_CONFIRMATION"
      ? "Chờ xác nhận thanh toán"
      : isRejected
        ? "Thanh toán bị từ chối"
        : payStatus === "PARTIALLY_REFUNDED"
          ? "Đã hoàn tiền một phần"
          : payStatus === "REFUNDED"
            ? "Đã hoàn tiền"
            : "Chưa thanh toán";

  return (
    <main className="min-h-[75vh] bg-[#f4f7fc] px-4 py-8">
      <div className="mx-auto max-w-md overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
        <div className="bg-[#0F62FE] px-6 py-5 text-white">
          <p className="text-[11px] font-bold uppercase tracking-wider text-blue-100">
            MEGO FAST PRIORITY CHECK-IN
          </p>
          <h1 className="mt-1 text-xl font-extrabold">{hotel}</h1>
          <p className="mt-1 text-xs text-blue-100">
            Mã đơn: <strong className="text-white">{code}</strong>
          </p>
        </div>

        <div className="space-y-4 p-6 text-sm text-slate-700">
          <div
            className={`flex items-center gap-2.5 rounded-xl px-4 py-3 font-semibold ${
              isPaid
                ? "bg-emerald-50 text-emerald-700"
                : isRejected
                  ? "bg-red-50 text-red-700"
                  : "bg-amber-50 text-amber-800"
            }`}
          >
            {isPaid ? (
              <CheckCircleIcon fontSize="small" />
            ) : isRejected ? (
              <CancelIcon fontSize="small" />
            ) : (
              <ScheduleIcon fontSize="small" />
            )}
            <div>
              <div>{payLabel}</div>
              {payMethod && (
                <div className="text-xs font-normal opacity-80">
                  Phương thức: {payMethod}
                </div>
              )}
            </div>
          </div>

          <div className="divide-y divide-slate-100 rounded-xl border border-slate-100 bg-slate-50/70 px-4">
            <div className="flex justify-between gap-3 py-3">
              <span className="text-slate-500">Khách đặt phòng</span>
              <span className="text-right font-semibold text-slate-900">
                {guest}
                {phone ? ` (${phone})` : ""}
              </span>
            </div>
            <div className="flex justify-between gap-3 py-3">
              <span className="text-slate-500">Hạng phòng</span>
              <span className="text-right font-semibold text-slate-900">
                {room} × {rooms} phòng ({guests} khách)
              </span>
            </div>
            <div className="flex justify-between gap-3 py-3">
              <span className="text-slate-500">Nhận phòng</span>
              <span className="font-semibold text-slate-900">{checkIn}</span>
            </div>
            <div className="flex justify-between gap-3 py-3">
              <span className="text-slate-500">Trả phòng</span>
              <span className="font-semibold text-slate-900">
                {checkOut} ({nights} đêm)
              </span>
            </div>
            <div className="flex items-center justify-between gap-3 py-3">
              <span className="font-semibold text-slate-700">Tổng tiền</span>
              <span className="text-lg font-extrabold text-[#0F62FE]">{total}</span>
            </div>
          </div>
        </div>
      </div>
    </main>
  );
}
