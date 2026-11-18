import React from "react";

export interface BookingDetailItem {
  id: string;
  bookingCode: string;
  customerName: string;
  customerPhone: string;
  customerEmail: string;
  guestName?: string;
  hotelName: string;
  hotelAddress?: string;
  hotelImageUrl?: string;
  roomType: string;
  roomNumber?: string;
  checkIn: string;
  checkOut: string;
  numberOfNights?: number;
  numberOfRooms?: number;
  numberOfGuests?: number;
  adults?: number;
  children?: number;
  pricePerNight?: number;
  taxes?: number;
  discount?: number;
  totalAmount: number;
  paidAmount?: number;
  refundAmount?: number | null;
  refundDate?: string | null;
  paymentMethod: string;
  paymentStatus: string;
  bookingStatus: string;
  channel?: string;
  memberTier?: string;
  specialRequest?: string;
  cancellationPolicy?: string;
  cancellationReason?: string;
  transactionCode?: string;
  createdAt: string;
  timeline?: Array<{
    id: string;
    timestamp: string;
    actor: string;
    action: string;
    message: string;
    type?: string;
  }>;
}

interface BookingDetailDrawerProps {
  isOpen: boolean;
  onClose: () => void;
  booking: BookingDetailItem | null;
  onOpenInvoice: (booking: BookingDetailItem) => void;
  onCancelBooking: (booking: BookingDetailItem) => void;
}

export const BookingDetailDrawer: React.FC<BookingDetailDrawerProps> = ({
  isOpen,
  onClose,
  booking,
  onOpenInvoice,
  onCancelBooking,
}) => {
  if (!isOpen || !booking) return null;

  const formatVND = (num?: number) =>
    (num ?? 0).toLocaleString("vi-VN") + " ₫";

  // Booking Status Meta matching Customer & Partner modules
  const getBookingStatusBadge = (status: string) => {
    const s = status.toUpperCase();
    if (s === "CONFIRMED") {
      return {
        label: "Đã xác nhận",
        bg: "bg-blue-50 text-blue-700 border-blue-200",
        dot: "bg-blue-500",
      };
    }
    if (s === "CHECKED_IN") {
      return {
        label: "Đang lưu trú",
        bg: "bg-emerald-50 text-emerald-700 border-emerald-200",
        dot: "bg-emerald-500",
      };
    }
    if (s === "PENDING_PAYMENT" || s === "PENDING") {
      return {
        label: "Chờ thanh toán",
        bg: "bg-amber-50 text-amber-800 border-amber-200",
        dot: "bg-amber-500",
      };
    }
    if (s === "COMPLETED") {
      return {
        label: "Đã hoàn tất",
        bg: "bg-slate-100 text-slate-700 border-slate-300",
        dot: "bg-slate-500",
      };
    }
    if (s === "NO_SHOW") {
      return {
        label: "No-show (Vắng mặt)",
        bg: "bg-rose-100 text-rose-800 border-rose-300",
        dot: "bg-rose-500",
      };
    }
    return {
      label: "Đã hủy",
      bg: "bg-red-50 text-red-700 border-red-200",
      dot: "bg-red-500",
    };
  };

  // Payment Status Badge matching Backend domain
  const getPaymentStatusBadge = (status: string) => {
    const s = status.toUpperCase();
    if (s === "PAID" || s === "SUCCESS") {
      return {
        label: "Đã thanh toán đủ",
        bg: "bg-emerald-100/70 text-emerald-800 border-emerald-300",
      };
    }
    if (s === "UNPAID" || s === "PENDING_PAYMENT") {
      return {
        label: "Chưa thanh toán",
        bg: "bg-slate-100 text-slate-700 border-slate-300",
      };
    }
    if (s === "PROCESSING" || s === "PENDING") {
      return {
        label: "Đang xử lý cổng",
        bg: "bg-amber-100/70 text-amber-800 border-amber-300",
      };
    }
    if (s === "REFUNDED") {
      return {
        label: "Đã hoàn tiền",
        bg: "bg-purple-100/70 text-purple-800 border-purple-300",
      };
    }
    if (s === "PARTIALLY_REFUNDED") {
      return {
        label: "Hoàn một phần",
        bg: "bg-indigo-100/70 text-indigo-800 border-indigo-300",
      };
    }
    return {
      label: "Thất bại",
      bg: "bg-rose-100/70 text-rose-800 border-rose-300",
    };
  };

  // Channel Label matching Partner BOOKING_STATUS_META
  const getChannelLabel = (channel?: string) => {
    const c = (channel || "").toUpperCase();
    if (c === "MEGO_APP") return "MeGo App";
    if (c === "WALK_IN") return "Tại quầy (Walk-in)";
    return "MeGo Web";
  };

  // Member Tier Label
  const getMemberTierLabel = (tier?: string) => {
    const t = (tier || "SILVER").toUpperCase();
    if (t === "DIAMOND") return { label: "Hội viên Kim Cương", cls: "bg-violet-50 text-violet-700 border-violet-200" };
    if (t === "GOLD") return { label: "Hội viên Vàng", cls: "bg-amber-50 text-amber-700 border-amber-200" };
    if (t === "BRONZE") return { label: "Hội viên Đồng", cls: "bg-orange-50 text-orange-700 border-orange-200" };
    return { label: "Hội viên Bạc", cls: "bg-slate-100 text-slate-700 border-slate-200" };
  };

  const bookingBadge = getBookingStatusBadge(booking.bookingStatus);
  const paymentBadge = getPaymentStatusBadge(booking.paymentStatus);
  const memberTierMeta = getMemberTierLabel(booking.memberTier);
  const canCancel =
    booking.bookingStatus.toUpperCase() !== "CANCELLED" &&
    booking.bookingStatus.toUpperCase() !== "COMPLETED";

  const nights = booking.numberOfNights || 1;
  const rooms = booking.numberOfRooms || 1;
  const adults = booking.adults || 2;
  const children = booking.children || 0;
  const earnedPoints = Math.floor(booking.totalAmount / 10000);
  const checkinCode = `#MEGO-CHECKIN-${booking.bookingCode.replace(/[^a-zA-Z0-9]/g, "").slice(-6).toUpperCase()}`;

  return (
    <div className="fixed inset-0 z-50 overflow-hidden bg-slate-900/60 backdrop-blur-xs flex justify-end animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-3xl h-full shadow-2xl flex flex-col overflow-hidden animate-in slide-in-from-right duration-200 border-l border-slate-200">
        {/* Drawer Header */}
        <div className="p-5 sm:px-6 border-b border-slate-200/80 bg-slate-50/80 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3 truncate">
            <div className="w-10 h-10 rounded-2xl bg-blue-600 text-white flex items-center justify-center font-black text-sm shrink-0 shadow-xs">
              M
            </div>
            <div className="truncate">
              <div className="flex items-center gap-2 flex-wrap">
                <span className="font-mono font-black text-base text-slate-900 tracking-tight">
                  {booking.bookingCode}
                </span>
                <span
                  className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${bookingBadge.bg}`}
                >
                  <span className={`w-1.5 h-1.5 rounded-full ${bookingBadge.dot}`} />
                  {bookingBadge.label}
                </span>
                <span
                  className={`px-2 py-0.5 rounded-md text-[10px] font-bold border ${paymentBadge.bg}`}
                >
                  {paymentBadge.label}
                </span>
              </div>
              <p className="text-[11px] text-slate-500 mt-0.5">
                Ngày đặt: <span className="font-semibold text-slate-700">{booking.createdAt}</span> • Kênh: <span className="font-semibold text-blue-700">{getChannelLabel(booking.channel)}</span>
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => onOpenInvoice(booking)}
              className="px-3 py-1.5 rounded-xl border border-slate-200 hover:bg-white bg-slate-100 text-xs font-bold text-slate-700 transition-colors flex items-center gap-1.5 cursor-pointer shadow-2xs"
            >
              <span>🧾</span>
              <span className="hidden sm:inline">Hóa đơn</span>
            </button>
            <button
              type="button"
              onClick={onClose}
              className="w-8 h-8 rounded-full bg-slate-200/80 hover:bg-slate-300 text-slate-700 flex items-center justify-center font-bold text-sm transition-colors cursor-pointer"
              title="Đóng"
            >
              ✕
            </button>
          </div>
        </div>

        {/* Drawer Body - 5 Sections */}
        <div className="flex-1 overflow-y-auto p-5 sm:p-6 space-y-6">
          {/* Fast Priority Check-in Banner with QR visual */}
          <div className="p-4 rounded-2xl border border-blue-200 bg-gradient-to-r from-blue-50/70 to-indigo-50/40 flex items-center justify-between gap-4 text-xs">
            <div className="space-y-1">
              <span className="text-[10px] font-bold uppercase tracking-wider text-blue-700 block">
                ⚡ MEGO FAST PRIORITY CHECK-IN
              </span>
              <div className="font-bold text-slate-900 text-sm">
                Mã xác thực nhận buồng phòng nhanh
              </div>
              <p className="text-[11px] text-slate-600">
                Xuất trình tại lễ tân khách sạn để nhận phòng ngay không cần chờ thủ tục xác minh.
              </p>
            </div>
            <div className="p-2 rounded-xl bg-white border border-blue-200 shadow-2xs text-center shrink-0">
              <div className="grid grid-cols-5 gap-0.5 border-2 border-slate-900 bg-white p-0.5 rounded">
                {Array.from({ length: 25 }).map((_, i) => (
                  <span
                    key={i}
                    className={`h-1.5 w-1.5 ${
                      [0, 1, 3, 5, 7, 9, 12, 13, 16, 18, 19, 21, 23, 24].includes(i)
                        ? "bg-slate-900"
                        : "bg-white"
                    }`}
                  />
                ))}
              </div>
              <span className="font-mono text-[8px] font-black text-blue-700 block mt-0.5">
                {checkinCode}
              </span>
            </div>
          </div>

          {/* 1. THÔNG TIN ĐẶT PHÒNG */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-xs font-black uppercase text-blue-600 tracking-wider flex items-center gap-2">
                <span>🏨</span>
                <span>1. Thông tin Đặt phòng &amp; Cơ sở lưu trú</span>
              </h3>
              <span className="text-[11px] font-mono text-slate-400">ID #{booking.id}</span>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
              <div className="p-3.5 rounded-xl bg-slate-50/70 border border-slate-100 sm:col-span-2">
                <div className="text-slate-400 font-semibold mb-1">Khách sạn lưu trú</div>
                <div className="text-sm font-bold text-slate-900">{booking.hotelName}</div>
                {booking.hotelAddress && (
                  <div className="text-[11px] text-slate-500 mt-1 flex items-start gap-1">
                    <span>📍</span>
                    <span>{booking.hotelAddress}</span>
                  </div>
                )}
                <div className="text-[11px] text-slate-500 mt-1">
                  Hotline lễ tân (24/7): <strong className="text-slate-800">1900 1234 · (+84) 236 3847 333</strong>
                </div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
                <div className="text-slate-400 font-semibold mb-1">Hạng phòng đã đặt</div>
                <div className="font-bold text-slate-900">{booking.roomType}</div>
                <div className="text-[11px] text-slate-500 mt-0.5">
                  Số phòng: <strong className="text-slate-800">{rooms} phòng</strong>
                </div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
                <div className="text-slate-400 font-semibold mb-1">Số phòng phân bổ (Room No.)</div>
                <div className="font-mono font-bold text-blue-700">
                  {booking.roomNumber ? `Buồng ${booking.roomNumber}` : "Hệ thống tự động xếp khi Check-in"}
                </div>
                <div className="text-[11px] text-slate-500 mt-0.5">
                  Thời lượng: <strong className="text-slate-800">{nights} đêm lưu trú</strong>
                </div>
              </div>

              {/* Room perks */}
              <div className="sm:col-span-2 p-3 rounded-xl bg-blue-50/50 border border-blue-100 text-[11px] text-slate-700">
                <span className="font-bold text-blue-900 block mb-1">Quyền lợi phòng đã bao gồm:</span>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-1.5">
                  <span>✓ Bữa sáng buffet tiêu chuẩn</span>
                  <span>✓ Wi-Fi tốc độ cao miễn phí</span>
                  <span>✓ Dọn phòng hàng ngày</span>
                  <span>✓ Trà &amp; nước suối chào đón</span>
                </div>
              </div>
            </div>
          </div>

          {/* 2. THÔNG TIN KHÁCH HÀNG */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-xs font-black uppercase text-blue-600 tracking-wider flex items-center gap-2">
                <span>👤</span>
                <span>2. Thông tin Khách hàng &amp; Khách lưu trú</span>
              </h3>
              <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-bold border ${memberTierMeta.cls}`}>
                {memberTierMeta.label}
              </span>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
              <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
                <div className="text-slate-400 font-semibold mb-1">Người đặt phòng</div>
                <div className="text-sm font-bold text-slate-900">{booking.customerName}</div>
                <div className="text-[11px] text-slate-500 mt-0.5 font-mono">
                  📞 {booking.customerPhone || "Chưa cung cấp SĐT"}
                </div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
                <div className="text-slate-400 font-semibold mb-1">Email liên hệ</div>
                <div className="font-bold text-slate-900 truncate">
                  {booking.customerEmail || "Chưa cung cấp Email"}
                </div>
                <div className="text-[11px] text-slate-500 mt-0.5">
                  Khách đại diện: <strong>{booking.guestName || booking.customerName}</strong>
                </div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100 sm:col-span-2">
                <div className="flex items-center justify-between">
                  <div className="text-slate-400 font-semibold">Quy mô đoàn khách</div>
                  <span className="text-emerald-700 font-bold text-[11px]">
                    Tích lũy: +{earnedPoints.toLocaleString("vi-VN")} MeGo Points
                  </span>
                </div>
                <div className="font-bold text-slate-800 mt-0.5">
                  {adults} Người lớn {children > 0 ? `• ${children} Trẻ em` : ""}
                </div>

                {booking.specialRequest ? (
                  <div className="mt-2.5 pt-2 border-t border-slate-200/60 text-[11px] text-slate-600">
                    <span className="font-bold text-slate-800">Yêu cầu đặc biệt từ khách: </span>
                    <blockquote className="mt-1 italic p-2 rounded-lg bg-amber-50/70 border border-amber-200/60 text-amber-900">
                      “{booking.specialRequest}”
                    </blockquote>
                  </div>
                ) : (
                  <p className="mt-2 text-[11px] text-slate-400 italic">
                    Khách không có yêu cầu đặc biệt.
                  </p>
                )}
              </div>
            </div>
          </div>

          {/* 3. CHI TIẾT THANH TOÁN & HOÀN TIỀN */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-xs font-black uppercase text-blue-600 tracking-wider flex items-center gap-2">
                <span>💳</span>
                <span>3. Chi tiết Thanh toán &amp; Giao dịch</span>
              </h3>
              <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold border border-slate-200 bg-slate-50 text-slate-700">
                {booking.paymentMethod}
              </span>
            </div>

            {/* Price breakdown */}
            <div className="p-4 rounded-xl bg-slate-50/80 border border-slate-200/70 space-y-2 text-xs">
              <div className="flex items-center justify-between text-slate-600">
                <span>
                  Tiền phòng ({formatVND(booking.pricePerNight)} × {nights} đêm × {rooms} phòng):
                </span>
                <span className="font-semibold text-slate-900">
                  {formatVND((booking.pricePerNight || booking.totalAmount / nights) * nights * rooms)}
                </span>
              </div>

              {booking.taxes !== undefined && booking.taxes > 0 && (
                <div className="flex items-center justify-between text-slate-600">
                  <span>Thuế VAT (8%) &amp; Phí dịch vụ:</span>
                  <span className="font-semibold text-slate-900">{formatVND(booking.taxes)}</span>
                </div>
              )}

              {booking.discount !== undefined && booking.discount > 0 && (
                <div className="flex items-center justify-between text-emerald-700">
                  <span>Voucher giảm giá / Ưu đãi MeGo:</span>
                  <span className="font-bold">-{formatVND(booking.discount)}</span>
                </div>
              )}

              <div className="pt-2 border-t border-slate-200 flex items-center justify-between text-sm">
                <span className="font-black text-slate-900">Tổng thanh toán thực tế:</span>
                <span className="font-black text-blue-700 text-base">
                  {formatVND(booking.totalAmount)}
                </span>
              </div>
            </div>

            {/* Payment & Refund Details */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <div className="p-3 rounded-xl border border-slate-100 bg-white">
                <div className="text-slate-400 font-semibold mb-1">Mã tham chiếu giao dịch</div>
                <div className="font-mono font-bold text-slate-800">
                  {booking.transactionCode || `TXN-VNPAY-${booking.bookingCode}`}
                </div>
                <div className="text-[11px] text-slate-500 mt-0.5">
                  Đã thanh toán: <strong className="text-emerald-700">{formatVND(booking.paidAmount || booking.totalAmount)}</strong>
                </div>
              </div>

              <div className="p-3 rounded-xl border border-slate-100 bg-white">
                <div className="text-slate-400 font-semibold mb-1">Tình trạng hoàn tiền (Refund)</div>
                {booking.refundAmount ? (
                  <div>
                    <span className="font-bold text-purple-700">
                      Đã hoàn {formatVND(booking.refundAmount)}
                    </span>
                    <div className="text-[11px] text-slate-500 mt-0.5">
                      Ngày hoàn: {booking.refundDate || "Theo lịch cổng thanh toán"}
                    </div>
                  </div>
                ) : (
                  <div className="text-slate-500">
                    Không có phát sinh hoàn tiền cho đơn này.
                  </div>
                )}
              </div>
            </div>
          </div>

          {/* 4. THÔNG TIN LƯU TRÚ & CHÍNH SÁCH */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-xs font-black uppercase text-blue-600 tracking-wider flex items-center gap-2">
                <span>📅</span>
                <span>4. Thông tin Lưu trú &amp; Chính sách Hủy phòng</span>
              </h3>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
              <div className="p-3 rounded-xl bg-blue-50/40 border border-blue-100">
                <div className="text-blue-600 font-bold mb-1">Nhận phòng (Check-in)</div>
                <div className="text-sm font-black text-slate-900">{booking.checkIn}</div>
                <div className="text-[11px] text-slate-500 mt-0.5">Từ 14:00 (Tiêu chuẩn)</div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                <div className="text-slate-500 font-bold mb-1">Thời gian lưu trú</div>
                <div className="text-sm font-black text-slate-900">{nights} Đêm</div>
                <div className="text-[11px] text-slate-500 mt-0.5">{rooms} Phòng nghỉ</div>
              </div>

              <div className="p-3 rounded-xl bg-amber-50/40 border border-amber-100">
                <div className="text-amber-800 font-bold mb-1">Trả phòng (Check-out)</div>
                <div className="text-sm font-black text-slate-900">{booking.checkOut}</div>
                <div className="text-[11px] text-slate-500 mt-0.5">Trước 12:00 (Tiêu chuẩn)</div>
              </div>
            </div>

            <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 text-xs">
              <span className="font-bold text-slate-700 block mb-1">Chính sách hủy phòng:</span>
              <p className="text-slate-600 leading-relaxed">
                {booking.cancellationPolicy ||
                  "Hủy miễn phí trước 14:00 ngày check-in. Hủy sau thời gian này hoặc không đến nhận phòng sẽ tính phí theo quy định của khách sạn."}
              </p>
              {booking.cancellationReason && (
                <div className="mt-2.5 pt-2 border-t border-slate-200/70 text-rose-700">
                  <span className="font-bold">Lý do hủy đơn: </span>
                  <span>{booking.cancellationReason}</span>
                </div>
              )}
            </div>
          </div>

          {/* 5. LỊCH SỬ HOẠT ĐỘNG (TIMELINE / AUDIT TRAIL) */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-xs font-black uppercase text-blue-600 tracking-wider flex items-center gap-2">
                <span>🕒</span>
                <span>5. Lịch sử Hoạt động &amp; Nhật ký Trạng thái (Audit Trail)</span>
              </h3>
              <span className="text-[11px] text-slate-400">
                {booking.timeline?.length || 0} mốc thời gian
              </span>
            </div>

            <div className="relative pl-6 border-l-2 border-slate-200 space-y-4 my-2 text-xs">
              {(booking.timeline && booking.timeline.length > 0
                ? booking.timeline
                : [
                    {
                      id: "1",
                      timestamp: booking.createdAt,
                      actor: "Khách hàng",
                      action: "Tạo đơn đặt phòng",
                      message: `Khách hàng ${booking.customerName} đã tạo đơn giữ chỗ trên hệ thống qua ${getChannelLabel(booking.channel)}.`,
                      type: "CREATE",
                    },
                    {
                      id: "2",
                      timestamp: booking.createdAt,
                      actor: `Cổng thanh toán ${booking.paymentMethod}`,
                      action: "Giao dịch thanh toán",
                      message: `Thanh toán thành công số tiền ${formatVND(booking.totalAmount)}.`,
                      type: "PAYMENT",
                    },
                    {
                      id: "3",
                      timestamp: booking.createdAt,
                      actor: "Hệ thống MeGo",
                      action: "Xác nhận đặt phòng",
                      message: "Đơn đặt phòng hợp lệ và đã được gửi tới khách sạn để chuẩn bị buồng phòng.",
                      type: "CONFIRM",
                    },
                  ]
              ).map((ev) => (
                <div key={ev.id} className="relative">
                  <span
                    className={`absolute -left-[31px] top-1 w-4 h-4 rounded-full border-2 border-white shadow-2xs ${
                      ev.type === "CREATE"
                        ? "bg-blue-500"
                        : ev.type === "PAYMENT"
                        ? "bg-emerald-500"
                        : ev.type === "CANCEL"
                        ? "bg-rose-500"
                        : "bg-purple-500"
                    }`}
                  />
                  <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100 space-y-1">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-bold text-slate-900">{ev.action}</span>
                      <span className="font-mono text-[10px] text-slate-400 font-semibold">
                        {ev.timestamp}
                      </span>
                    </div>
                    <p className="text-slate-600 text-[11px]">{ev.message}</p>
                    <div className="text-[10px] text-slate-400">
                      Tác nhân: <strong className="text-slate-600">{ev.actor}</strong>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* Drawer Footer Actions */}
        <div className="p-4 px-6 border-t border-slate-200 bg-slate-50 flex items-center justify-between gap-3">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-bold text-slate-700 hover:bg-slate-200/80 transition-colors cursor-pointer"
          >
            Đóng xem chi tiết
          </button>

          <div className="flex items-center gap-2">
            {canCancel && (
              <button
                type="button"
                onClick={() => onCancelBooking(booking)}
                className="px-4 py-2 rounded-xl text-xs font-bold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 transition-colors cursor-pointer"
              >
                ✕ Hủy đơn này
              </button>
            )}
            <button
              type="button"
              onClick={() => onOpenInvoice(booking)}
              className="px-5 py-2 text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 shadow-xs transition-colors flex items-center gap-1.5 cursor-pointer"
            >
              <span>🖨️</span>
              <span>Xem &amp; In hóa đơn</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export default BookingDetailDrawer;
