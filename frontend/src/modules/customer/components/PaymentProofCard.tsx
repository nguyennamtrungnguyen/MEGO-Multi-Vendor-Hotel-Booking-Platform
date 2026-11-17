import { useRef, useState, type ChangeEvent } from "react";
import { Button } from "@mui/material";
import { AddPhotoAlternateOutlined } from "@mui/icons-material";
import { toast } from "react-toastify";
import { customerApiMethods } from "../services/customerApi";
import type { CustomerBooking } from "../types/customer.types";

interface PaymentProofCardProps {
  booking: CustomerBooking;
  onUpdated: (booking: CustomerBooking) => void;
}

/**
 * Khách đã gửi thanh toán, đang chờ khách sạn xác nhận. Ảnh giao dịch không bắt buộc:
 * khách tải ngay hoặc bổ sung / thay thế sau, trong thời gian phòng được giữ.
 */
export default function PaymentProofCard({ booking, onUpdated }: PaymentProofCardProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const rejected = booking.paymentStatus === "REJECTED";
  const hasProof = Boolean(booking.paymentProofUrl);
  const holdText = booking.holdUntil ? new Date(booking.holdUntil).toLocaleString("vi-VN") : null;

  const handleFile = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    setBusy(true);
    try {
      onUpdated(await customerApiMethods.submitPaymentProof(booking.id, file));
      toast.success("Đã gửi ảnh giao dịch cho khách sạn.");
    } catch (reason) {
      toast.error(reason instanceof Error ? reason.message : "Không tải được ảnh giao dịch.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className={`rounded-xl border p-4 text-sm ${rejected ? "border-red-200 bg-red-50" : "border-amber-200 bg-amber-50"}`}>
      <h3 className={`font-bold ${rejected ? "text-red-700" : "text-amber-800"}`}>
        {rejected ? "Khách sạn chưa xác nhận thanh toán" : "Chờ khách sạn xác nhận thanh toán"}
      </h3>
      {rejected ? (
        <p role="alert" className="mt-1 text-red-700">
          Lý do: {booking.paymentNote || "Chưa nhận được giao dịch."} Vui lòng tải lại ảnh giao dịch đúng để khách sạn xác nhận.
        </p>
      ) : (
        <p className="mt-1 text-slate-600">
          Khách sạn sẽ đối chiếu giao dịch rồi xác nhận đơn của bạn.
          {holdText && <> Phòng được giữ đến <b>{holdText}</b>; quá hạn mà chưa xác nhận, đơn sẽ tự hủy.</>}
        </p>
      )}
      {hasProof ? (
        <a href={booking.paymentProofUrl ?? undefined} target="_blank" rel="noreferrer" className="mt-3 block w-fit">
          <img src={booking.paymentProofUrl ?? ""} alt="Ảnh giao dịch đã gửi" className="max-h-40 rounded-lg border border-white object-cover shadow-sm" />
        </a>
      ) : (
        <p className="mt-2 text-xs text-slate-500">
          Bạn chưa tải ảnh giao dịch. Có thể thêm sau, nhưng ảnh chuyển khoản / biên lai giúp khách sạn xác nhận nhanh hơn.
        </p>
      )}
      <input ref={inputRef} type="file" accept="image/*" className="hidden" onChange={(event) => void handleFile(event)} />
      <Button
        size="small"
        variant="contained"
        disabled={busy}
        startIcon={<AddPhotoAlternateOutlined />}
        onClick={() => inputRef.current?.click()}
        sx={{ mt: 2, borderRadius: "8px", textTransform: "none", fontWeight: 700 }}
      >
        {busy ? "Đang tải ảnh…" : hasProof ? "Đổi ảnh giao dịch" : "Tải ảnh giao dịch"}
      </Button>
    </section>
  );
}
