import React, { useState } from "react";
import type { BookingDetailItem } from "./BookingDetailDrawer";

interface CancelBookingModalProps {
  isOpen: boolean;
  onClose: () => void;
  booking: BookingDetailItem | null;
  onConfirm: (bookingCode: string, reason: string, refund: boolean) => Promise<void> | void;
  submitting?: boolean;
}

export const CancelBookingModal: React.FC<CancelBookingModalProps> = ({
  isOpen,
  onClose,
  booking,
  onConfirm,
  submitting = false,
}) => {
  const [reason, setReason] = useState("");
  const [selectedPreset, setSelectedPreset] = useState("Khách hàng yêu cầu hủy đơn");
  const [autoRefund, setAutoRefund] = useState(true);

  if (!isOpen || !booking) return null;

  const isPaid = booking.paymentStatus === "PAID";

  const PRESETS = [
    "Khách hàng yêu cầu hủy đơn",
    "Khách sạn quá tải / Trùng lịch phòng (Overbooking)",
    "Sự cố bất khả kháng tại cơ sở lưu trú (Thời tiết, sửa chữa)",
    "Nghi ngờ giao dịch gian lận hoặc thẻ không hợp lệ",
    "Khác (Nhập lý do chi tiết bên dưới)",
  ];

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const finalReason =
      selectedPreset === "Khác (Nhập lý do chi tiết bên dưới)"
        ? reason.trim()
        : `${selectedPreset}${reason.trim() ? ` - ${reason.trim()}` : ""}`;
    if (!finalReason) return;
    onConfirm(booking.bookingCode, finalReason, autoRefund && isPaid);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-lg rounded-3xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="p-6 pb-4 border-b border-slate-100 flex items-start gap-4">
          <div className="w-12 h-12 rounded-2xl bg-rose-100 text-rose-600 flex items-center justify-center shrink-0">
            <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
            </svg>
          </div>
          <div>
            <h3 className="text-lg font-bold text-slate-900">Xác nhận Hủy Đơn Đặt Phòng</h3>
            <p className="text-xs text-slate-500 mt-1">
              Đơn hàng: <strong className="font-mono text-slate-900">{booking.bookingCode}</strong> •{" "}
              Khách sạn: <strong className="text-slate-900">{booking.hotelName}</strong>
            </p>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
          {/* Policy alert */}
          <div className="p-3.5 rounded-2xl bg-rose-50/70 border border-rose-100 text-rose-800 space-y-1">
            <div className="font-bold flex items-center gap-1.5">
              <span>⚠️ Điều kiện &amp; Quy định hủy phòng:</span>
            </div>
            <p className="text-rose-700 leading-relaxed text-[11px]">
              {booking.cancellationPolicy ||
                "Hủy phòng sẽ giải phóng phòng trong kho lưu trú về trạng thái khả dụng cho khách khác."}
            </p>
          </div>

          {/* Reason presets */}
          <div>
            <label className="block font-bold text-slate-700 mb-1.5">
              Lý do hủy đơn đặt phòng: <span className="text-rose-500">*</span>
            </label>
            <div className="space-y-1.5">
              {PRESETS.map((p) => (
                <label
                  key={p}
                  className="flex items-center gap-2 p-2 rounded-xl border border-slate-200/80 bg-slate-50/50 hover:bg-slate-100/70 cursor-pointer"
                >
                  <input
                    type="radio"
                    name="cancelPreset"
                    value={p}
                    checked={selectedPreset === p}
                    onChange={(e) => setSelectedPreset(e.target.value)}
                    className="text-rose-600 focus:ring-rose-500"
                  />
                  <span className="font-semibold text-slate-800 text-[11px]">{p}</span>
                </label>
              ))}
            </div>
          </div>

          {/* Additional note */}
          <div>
            <label className="block font-bold text-slate-700 mb-1">
              Ghi chú thêm cho khách hàng / đối tác (Tùy chọn):
            </label>
            <textarea
              rows={2}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Nhập thông tin chi tiết hoặc lưu ý biên bản hủy..."
              className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 focus:outline-none focus:ring-2 focus:ring-rose-500/20 resize-none text-xs"
            />
          </div>

          {/* Refund checkbox */}
          {isPaid && (
            <div className="p-3 rounded-xl bg-purple-50/60 border border-purple-200 flex items-start gap-2.5">
              <input
                type="checkbox"
                id="autoRefund"
                checked={autoRefund}
                onChange={(e) => setAutoRefund(e.target.checked)}
                className="mt-0.5 rounded text-purple-600 focus:ring-purple-500"
              />
              <label htmlFor="autoRefund" className="cursor-pointer text-[11px] text-purple-900 leading-snug">
                <strong>Thực hiện hoàn tiền qua cổng thanh toán {booking.paymentMethod}</strong>
                <span className="block text-purple-700 mt-0.5">
                  Số tiền hoàn: {booking.totalAmount.toLocaleString("vi-VN")} ₫. Trạng thái thanh toán sẽ đổi sang REFUNDED.
                </span>
              </label>
            </div>
          )}

          {/* Modal Actions */}
          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-4 py-2 font-bold text-slate-600 hover:bg-slate-100 rounded-xl transition-colors cursor-pointer"
            >
              Hủy bỏ
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-5 py-2 font-bold text-white bg-rose-600 hover:bg-rose-700 rounded-xl shadow-xs transition-colors flex items-center gap-2 cursor-pointer disabled:opacity-50"
            >
              {submitting && (
                <span className="w-3.5 h-3.5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
              )}
              <span>Xác nhận Hủy Đơn</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default CancelBookingModal;
