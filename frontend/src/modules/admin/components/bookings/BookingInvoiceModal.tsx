import React from "react";
import type { BookingDetailItem } from "./BookingDetailDrawer";

interface BookingInvoiceModalProps {
  isOpen: boolean;
  onClose: () => void;
  booking: BookingDetailItem | null;
}

export const BookingInvoiceModal: React.FC<BookingInvoiceModalProps> = ({
  isOpen,
  onClose,
  booking,
}) => {
  if (!isOpen || !booking) return null;

  const formatVND = (num?: number) =>
    (num ?? 0).toLocaleString("vi-VN") + " ₫";

  const nights = booking.numberOfNights || 1;
  const rooms = booking.numberOfRooms || 1;
  const adults = booking.adults || 2;
  const children = booking.children || 0;
  const earnedPoints = Math.floor(booking.totalAmount / 10000);
  const checkinCode = `#MEGO-CHECKIN-${booking.bookingCode.replace(/[^a-zA-Z0-9]/g, "").slice(-6).toUpperCase()}`;

  const handlePrint = () => {
    window.print();
  };

  const getPaymentBadge = () => {
    const s = (booking.paymentStatus || "").toUpperCase();
    if (s === "PAID" || s === "SUCCESS") {
      return {
        label: "ĐÃ THANH TOÁN ĐỦ (PAID)",
        cls: "bg-emerald-50 text-emerald-800 border-emerald-300",
      };
    }
    if (s === "REFUNDED") {
      return {
        label: "ĐÃ HOÀN TIỀN (REFUNDED)",
        cls: "bg-purple-50 text-purple-800 border-purple-300",
      };
    }
    if (s === "PARTIALLY_REFUNDED") {
      return {
        label: "HOÀN TIỀN MỘT PHẦN",
        cls: "bg-indigo-50 text-indigo-800 border-indigo-300",
      };
    }
    return {
      label: "CHỜ THANH TOÁN (UNPAID)",
      cls: "bg-amber-50 text-amber-800 border-amber-300",
    };
  };

  const paymentBadge = getPaymentBadge();

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto bg-slate-900/70 backdrop-blur-xs flex items-center justify-center p-4 animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-4xl rounded-3xl shadow-2xl border border-slate-200 overflow-hidden flex flex-col my-8 animate-in zoom-in-95 duration-150">
        {/* Modal Top Actions (Hidden when printing) */}
        <div className="print:hidden p-4 px-6 bg-slate-50 border-b border-slate-200 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <span className="text-xs font-black text-slate-800">
              PHIẾU XÁC NHẬN ĐẶT PHÒNG &amp; HÓA ĐƠN ĐIỆN TỬ
            </span>
            <span className="text-[11px] font-mono text-blue-600 font-bold">
              ({booking.bookingCode})
            </span>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handlePrint}
              className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold transition-colors flex items-center gap-1.5 shadow-2xs cursor-pointer"
            >
              <span>🖨️</span>
              <span>In hóa đơn / Lưu PDF</span>
            </button>
            <button
              type="button"
              onClick={onClose}
              className="w-8 h-8 rounded-full bg-slate-200 hover:bg-slate-300 text-slate-700 flex items-center justify-center font-bold text-sm cursor-pointer"
              title="Đóng"
            >
              ✕
            </button>
          </div>
        </div>

        {/* Printable Document (MeGo Official E-Voucher & Invoice) */}
        <div className="p-8 sm:p-10 space-y-6 text-slate-900 bg-white" id="mego-printable-invoice">
          {/* Header Banner: MeGo Branding & Organization Details */}
          <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-6 border-b-2 border-slate-900/10 pb-6">
            <div className="flex items-center gap-3.5">
              <div className="w-14 h-14 rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white flex items-center justify-center font-black text-2xl shadow-md shrink-0">
                M
              </div>
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-xl font-black text-slate-900 tracking-tight">MeGo Hospitality</span>
                  <span className="text-[10px] font-bold px-2 py-0.5 rounded-md bg-blue-50 text-blue-700 border border-blue-200">
                    Official Voucher
                  </span>
                </div>
                <p className="text-xs font-semibold text-slate-700 mt-0.5">CÔNG TY CỔ PHẦN CÔNG NGHỆ &amp; DU LỊCH MEGO</p>
                <p className="text-[11px] text-slate-500 mt-0.5">
                  MST: 0317892108 • Hotline 24/7: 1900 1234 • Email: support@mego.vn
                </p>
                <p className="text-[11px] text-slate-400">Trụ sở: Tòa nhà MeGo Tower, Quận 1, TP. Hồ Chí Minh • https://mego.vn</p>
              </div>
            </div>

            <div className="text-left sm:text-right text-xs shrink-0">
              <div className="text-[10px] uppercase font-bold tracking-wider text-slate-400">MÃ ĐƠN HỆ THỐNG</div>
              <div className="font-mono font-black text-lg text-blue-700">{booking.bookingCode}</div>
              <div className="text-slate-500 text-[11px] mt-0.5">Ngày phát hành: {booking.createdAt}</div>
              <div className={`inline-block mt-2 px-3 py-1 rounded-full text-[10px] font-black tracking-wider uppercase border ${paymentBadge.cls}`}>
                {paymentBadge.label}
              </div>
            </div>
          </div>

          {/* Quick Check-in Block with QR Code (Consistent with Customer BookingDetailPage) */}
          <div className="p-4 sm:p-5 rounded-2xl border-2 border-dashed border-blue-200 bg-gradient-to-r from-blue-50/70 via-indigo-50/40 to-slate-50 flex flex-col sm:flex-row items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="text-[10px] font-bold uppercase tracking-wider text-blue-700 flex items-center gap-1.5">
                <span>⚡</span>
                <span>QUÉT MÃ TẠI QUẦY LỄ TÂN • MEGO FAST PRIORITY CHECK-IN</span>
              </div>
              <h2 className="text-base font-extrabold text-slate-900">
                Thẻ xác nhận quyền nhận phòng ưu tiên
              </h2>
              <p className="text-xs text-slate-600 max-w-lg">
                Xuất trình mã QR hoặc mã định danh này tại quầy lễ tân khách sạn để hoàn tất thủ tục nhận buồng phòng nhanh chóng.
              </p>
            </div>

            <div className="flex flex-col items-center justify-center p-2 rounded-xl bg-white border border-blue-200 shadow-2xs shrink-0">
              {/* QR Pattern visual matching Customer module */}
              <div className="grid grid-cols-5 gap-0.5 border-4 border-slate-900 bg-white p-1 rounded">
                {Array.from({ length: 25 }).map((_, i) => (
                  <span
                    key={i}
                    className={`h-2.5 w-2.5 ${
                      [0, 1, 3, 5, 7, 9, 12, 13, 16, 18, 19, 21, 23, 24].includes(i)
                        ? "bg-slate-900"
                        : "bg-white"
                    }`}
                  />
                ))}
              </div>
              <span className="font-mono text-[9px] font-black text-slate-800 mt-1">
                {checkinCode}
              </span>
            </div>
          </div>

          {/* Hotel & Customer Details (2 Columns) */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5 text-xs">
            {/* Hotel Section */}
            <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200/80 space-y-2">
              <span className="font-black text-slate-400 uppercase text-[10px] tracking-wider block">
                🏨 ĐƠN VỊ LƯU TRÚ (CƠ SỞ DU LỊCH)
              </span>
              <div className="font-black text-slate-900 text-sm">{booking.hotelName}</div>
              <p className="text-slate-600 text-xs leading-relaxed">
                📍 {booking.hotelAddress || "Việt Nam"}
              </p>
              <div className="pt-2 border-t border-slate-200/70 grid grid-cols-2 gap-2 text-[11px] text-slate-600">
                <div>
                  Hạng phòng: <strong className="text-slate-900">{booking.roomType}</strong>
                </div>
                <div>
                  Buồng phân bổ: <strong className="text-blue-700 font-mono">{booking.roomNumber || "Xếp khi Check-in"}</strong>
                </div>
                <div>
                  Hotline lễ tân: <strong className="text-slate-800 font-mono">1900 1234 · (+84) 236 3847 333</strong>
                </div>
                <div>
                  Số lượng: <strong className="text-slate-900">{rooms} phòng</strong>
                </div>
              </div>
            </div>

            {/* Guest Section */}
            <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200/80 space-y-2">
              <div className="flex items-center justify-between">
                <span className="font-black text-slate-400 uppercase text-[10px] tracking-wider block">
                  👤 KHÁCH HÀNG &amp; NGƯỜI LƯU TRÚ
                </span>
                {booking.memberTier && (
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-100 text-amber-800 border border-amber-300">
                    VIP {booking.memberTier}
                  </span>
                )}
              </div>
              <div className="font-black text-slate-900 text-sm">{booking.customerName}</div>
              <p className="text-slate-600">
                📞 {booking.customerPhone || "Chưa cung cấp SĐT"} • ✉️ {booking.customerEmail || "Chưa cung cấp Email"}
              </p>
              <div className="pt-2 border-t border-slate-200/70 grid grid-cols-2 gap-2 text-[11px] text-slate-600">
                <div>
                  Khách đại diện: <strong className="text-slate-900">{booking.guestName || booking.customerName}</strong>
                </div>
                <div>
                  Quy mô khách: <strong className="text-slate-900">{adults} Lớn {children ? `• ${children} Trẻ em` : ""}</strong>
                </div>
                <div className="col-span-2">
                  Tích lũy hội viên: <strong className="text-emerald-700 font-bold">+{earnedPoints.toLocaleString("vi-VN")} MeGo Points</strong>
                </div>
              </div>
            </div>
          </div>

          {/* Stay Dates Banner */}
          <div className="rounded-2xl border border-slate-200 overflow-hidden text-xs">
            <div className="grid grid-cols-3 bg-slate-100 p-3 font-bold text-slate-600 border-b border-slate-200 text-center">
              <div>Ngày nhận phòng (Check-in)</div>
              <div>Thời lượng lưu trú</div>
              <div>Ngày trả phòng (Check-out)</div>
            </div>
            <div className="grid grid-cols-3 p-4 font-bold text-slate-900 text-center items-center bg-white">
              <div>
                <div className="text-base font-black text-blue-700">{booking.checkIn}</div>
                <span className="text-[11px] text-slate-500 font-semibold">Từ 14:00 (Tiêu chuẩn)</span>
              </div>
              <div>
                <span className="px-3.5 py-1.5 rounded-full bg-blue-50 text-blue-800 font-black text-xs border border-blue-200">
                  {nights} Đêm • {rooms} Phòng • Nghỉ dưỡng
                </span>
              </div>
              <div>
                <div className="text-base font-black text-blue-700">{booking.checkOut}</div>
                <span className="text-[11px] text-slate-500 font-semibold">Trước 12:00 (Tiêu chuẩn)</span>
              </div>
            </div>
          </div>

          {/* Perks Included (Consistent with Customer Booking Details) */}
          <div className="p-3.5 rounded-xl bg-blue-50/60 border border-blue-100 text-xs">
            <span className="font-bold text-slate-800 block mb-1.5">
              🎁 Quyền lợi phòng &amp; Dịch vụ đã bao gồm:
            </span>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-[11px] text-slate-700">
              <span className="flex items-center gap-1">✓ Bữa sáng buffet tiêu chuẩn</span>
              <span className="flex items-center gap-1">✓ Wi-Fi tốc độ cao miễn phí</span>
              <span className="flex items-center gap-1">✓ Dọn phòng hàng ngày</span>
              <span className="flex items-center gap-1">✓ Nước suối, trà &amp; cà phê chào đón</span>
            </div>
            {booking.specialRequest && (
              <p className="mt-2 pt-2 border-t border-blue-200/60 text-[11px] text-slate-600">
                <strong>Yêu cầu đặc biệt:</strong> <span className="italic">{booking.specialRequest}</span>
              </p>
            )}
          </div>

          {/* Financial Breakdown Table */}
          <div className="rounded-2xl border border-slate-200 overflow-hidden text-xs">
            <table className="w-full text-left">
              <thead className="bg-slate-100 text-slate-700 font-bold border-b border-slate-200 text-[11px]">
                <tr>
                  <th className="p-3.5 px-4">Khoản mục chi phí</th>
                  <th className="p-3.5 text-center">Số lượng</th>
                  <th className="p-3.5 text-right">Đơn giá / đêm</th>
                  <th className="p-3.5 px-4 text-right">Thành tiền (VNĐ)</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 bg-white">
                <tr>
                  <td className="p-3.5 px-4 font-semibold text-slate-900">
                    Phòng nghỉ: {booking.roomType}
                  </td>
                  <td className="p-3.5 text-center text-slate-600">{nights} đêm × {rooms} phòng</td>
                  <td className="p-3.5 text-right font-medium text-slate-700">
                    {formatVND(booking.pricePerNight || booking.totalAmount / nights)}
                  </td>
                  <td className="p-3.5 px-4 text-right font-bold text-slate-900">
                    {formatVND((booking.pricePerNight || booking.totalAmount / nights) * nights * rooms)}
                  </td>
                </tr>

                {booking.taxes !== undefined && booking.taxes > 0 && (
                  <tr>
                    <td className="p-3 px-4 text-slate-600" colSpan={3}>
                      Thuế Giá trị gia tăng (VAT 8%) &amp; Phí quản trị sàn
                    </td>
                    <td className="p-3 px-4 text-right font-semibold text-slate-800">
                      {formatVND(booking.taxes)}
                    </td>
                  </tr>
                )}

                {booking.discount !== undefined && booking.discount > 0 && (
                  <tr>
                    <td className="p-3 px-4 text-emerald-700" colSpan={3}>
                      Voucher khuyến mãi / Ưu đãi MeGo Loyalty
                    </td>
                    <td className="p-3 px-4 text-right font-bold text-emerald-700">
                      -{formatVND(booking.discount)}
                    </td>
                  </tr>
                )}
              </tbody>
              <tfoot className="bg-slate-50 border-t-2 border-slate-300">
                <tr>
                  <td className="p-4 px-4 font-black text-sm text-slate-900" colSpan={3}>
                    TỔNG SỐ TIỀN ĐÃ THANH TOÁN:
                  </td>
                  <td className="p-4 px-4 text-right font-black text-blue-700 text-lg">
                    {formatVND(booking.totalAmount)}
                  </td>
                </tr>
              </tfoot>
            </table>
          </div>

          {/* Electronic Stamp & Certification Section */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-4 border-t border-slate-200 text-xs items-center">
            {/* Policy & Payment info */}
            <div className="space-y-1.5 text-slate-600 text-[11px]">
              <div>
                Cổng thanh toán: <strong className="text-slate-800">{booking.paymentMethod}</strong> • Mã giao dịch:{" "}
                <span className="font-mono font-bold text-blue-700">
                  {booking.transactionCode || `TXN-VNPAY-${booking.bookingCode}`}
                </span>
              </div>
              <div>
                Chính sách hủy:{" "}
                <strong className="text-slate-800">
                  {booking.cancellationPolicy || "Miễn phí hủy phòng trước 14:00 ngày check-in"}
                </strong>
              </div>
              <p className="text-slate-400 italic">
                Phiếu xác nhận điện tử có giá trị pháp lý tương đương hợp đồng cung cấp dịch vụ lưu trú.
              </p>
            </div>

            {/* Official Digital Red Stamp */}
            <div className="flex justify-start sm:justify-end">
              <div className="relative border-4 border-rose-600/80 rounded-2xl p-3 px-5 text-center transform -rotate-1 bg-rose-50/20 max-w-xs shadow-xs">
                <div className="text-[10px] font-black text-rose-700 uppercase tracking-widest">
                  CÔNG TY CP CÔNG NGHỆ &amp; DU LỊCH MEGO
                </div>
                <div className="my-0.5 text-xs font-black text-rose-800 tracking-wider">
                  ★ ĐÃ XÁC THỰC THANH TOÁN ★
                </div>
                <div className="font-mono text-[9px] font-bold text-rose-600">
                  VERIFIED BY MEGO ENGINE • PAID
                </div>
                <div className="text-[8px] text-rose-500 mt-0.5">
                  Ngày ký: {booking.createdAt}
                </div>
              </div>
            </div>
          </div>

          {/* 100% Peace of Mind Guarantee Banner */}
          <div className="p-3 rounded-xl bg-slate-50 border border-slate-200 flex items-center justify-between gap-3 text-[11px] text-slate-600">
            <div className="flex items-center gap-2">
              <span className="text-base">🛡️</span>
              <div>
                <strong className="text-slate-900">Cam kết bảo đảm an tâm 100% MeGo:</strong>{" "}
                <span>Nếu khách sạn không đúng cam kết, MeGo hỗ trợ đổi phòng hoặc hoàn tiền 100%.</span>
              </div>
            </div>
            <div className="font-bold text-blue-700 shrink-0">
              Hotline 1900 1234
            </div>
          </div>
        </div>

        {/* Modal Bottom Actions (Hidden when printing) */}
        <div className="print:hidden p-4 px-6 bg-slate-50 border-t border-slate-200 flex items-center justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 text-xs font-bold text-slate-600 hover:bg-slate-200/70 rounded-xl transition-colors cursor-pointer"
          >
            Đóng
          </button>
          <button
            type="button"
            onClick={handlePrint}
            className="px-5 py-2 text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 rounded-xl shadow-xs transition-colors flex items-center gap-1.5 cursor-pointer"
          >
            <span>🖨️</span>
            <span>In / Xuất PDF</span>
          </button>
        </div>
      </div>
    </div>
  );
};

export default BookingInvoiceModal;
