import type {
  BookingChannel,
  BookingStatus,
  BookingSummaryDto,
  MemberTierCode,
  PaymentMethod,
  SurchargeType,
} from "../../types/backend.types";

export const BOOKING_STATUS_META: Record<BookingStatus, { label: string; className: string }> = {
  PENDING_PAYMENT: { label: "Chờ thanh toán", className: "bg-amber-50 text-amber-700 dark:bg-amber-400/15 dark:text-amber-300" },
  CONFIRMED: { label: "Đã xác nhận", className: "bg-blue-50 text-[#004CCD] dark:bg-blue-500/20 dark:text-blue-300" },
  CHECKED_IN: { label: "Đang lưu trú", className: "bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300" },
  COMPLETED: { label: "Hoàn tất", className: "bg-slate-100 text-slate-600 dark:bg-white/10" },
  CANCELLED: { label: "Đã hủy", className: "bg-red-50 text-red-600 dark:bg-red-500/15 dark:text-red-300" },
  NO_SHOW: { label: "No-show", className: "bg-rose-100 text-rose-700 dark:bg-rose-500/20 dark:text-rose-300" },
};

export const BOOKING_STATUS_ORDER: BookingStatus[] = ["PENDING_PAYMENT", "CONFIRMED", "CHECKED_IN", "COMPLETED", "CANCELLED", "NO_SHOW"];

export const CHANNEL_LABELS: Record<BookingChannel, string> = {
  MEGO_APP: "MeGo App",
  MEGO_WEB: "MeGo Web",
  WALK_IN: "Tại quầy",
};

export const PAYMENT_METHOD_LABELS: Record<PaymentMethod, string> = {
  VNPAY: "VNPAY",
  BANK_TRANSFER: "Chuyển khoản",
  PAY_AT_HOTEL: "Trả tại khách sạn",
};

export const MEMBER_TIER_META: Record<MemberTierCode, { label: string; className: string }> = {
  BRONZE: { label: "Đồng", className: "bg-orange-50 text-orange-700 dark:bg-orange-400/15 dark:text-orange-300" },
  SILVER: { label: "Bạc", className: "bg-slate-100 text-slate-600 dark:bg-white/10" },
  GOLD: { label: "Vàng", className: "bg-amber-50 text-amber-700 dark:bg-amber-400/15 dark:text-amber-300" },
  DIAMOND: { label: "Kim cương", className: "bg-violet-50 text-violet-700 dark:bg-violet-500/20 dark:text-violet-300" },
};

export const SURCHARGE_LABELS: Record<SurchargeType, string> = {
  MINIBAR: "Minibar / đồ uống",
  LAUNDRY: "Giặt là",
  LATE_CHECKOUT: "Trả phòng muộn",
  EXTRA_BED: "Giường phụ",
  OTHER: "Khác",
};

/** Mô tả tình trạng thanh toán ngắn gọn cho bảng & thẻ */
export const paymentSummary = (booking: Pick<BookingSummaryDto, "status" | "paymentMethod" | "paymentStatus" | "totalAmount" | "paidAmount">): { label: string; className: string } => {
  if (booking.paymentStatus === "REFUNDING") return { label: "MeGo đang hoàn tiền", className: "text-amber-600" };
  if (booking.paymentStatus === "REFUNDED") return { label: "Đã hoàn tiền", className: "text-slate-500" };
  if (booking.paymentStatus === "PARTIALLY_REFUNDED") return { label: "Đã hoàn một phần", className: "text-slate-500" };
  if (booking.status === "PENDING_PAYMENT") return { label: "Chờ khách thanh toán", className: "text-amber-600" };
  if ((booking.status === "CANCELLED" || booking.status === "NO_SHOW") && booking.paidAmount === 0) {
    return { label: "Không phát sinh thanh toán", className: "text-slate-500" };
  }
  if (booking.paidAmount >= booking.totalAmount && booking.totalAmount > 0) {
    return { label: `Đã thanh toán đủ · ${PAYMENT_METHOD_LABELS[booking.paymentMethod]}`, className: "text-emerald-600" };
  }
  if (booking.paymentMethod === "PAY_AT_HOTEL") return { label: "Thu tại khách sạn", className: "text-amber-600" };
  return { label: `Đã trả ${Math.round((booking.paidAmount / Math.max(1, booking.totalAmount)) * 100)}%`, className: "text-amber-600" };
};
