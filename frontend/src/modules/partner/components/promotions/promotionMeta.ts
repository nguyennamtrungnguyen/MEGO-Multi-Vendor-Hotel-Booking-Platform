import type { PromotionDto, PromotionStatus, RoomTypeDto } from "../../types/backend.types";
import { formatVnd, WEEKDAY_LABELS } from "../../utils/formatters";

export const PROMOTION_STATUS_META: Record<PromotionStatus, { label: string; className: string }> = {
  RUNNING: { label: "Đang chạy", className: "bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300" },
  SCHEDULED: { label: "Sắp diễn ra", className: "bg-blue-50 text-[#004CCD] dark:bg-blue-500/20 dark:text-blue-300" },
  PAUSED: { label: "Tạm dừng", className: "bg-amber-50 text-amber-700 dark:bg-amber-400/15 dark:text-amber-300" },
  EXHAUSTED: { label: "Hết lượt", className: "bg-slate-100 text-slate-600 dark:bg-white/10" },
  EXPIRED: { label: "Đã kết thúc", className: "bg-slate-100 text-slate-500 dark:bg-white/10" },
};

export const discountLabel = (promotion: Pick<PromotionDto, "type" | "value" | "maxDiscount">) =>
  promotion.type === "PERCENT"
    ? `${promotion.value}%${promotion.maxDiscount ? `, tối đa ${formatVnd(promotion.maxDiscount)}` : ""}`
    : `${formatVnd(promotion.value)} / đơn`;

export const weekdaysLabel = (weekdays: number[]) =>
  weekdays.length === 7 ? "Mọi ngày" : weekdays.length === 2 && weekdays.includes(6) && weekdays.includes(7) ? "Cuối tuần" : weekdays.map((day) => WEEKDAY_LABELS[day - 1]).join(", ");

export const roomTypesLabel = (roomTypeIds: number[], roomTypes: RoomTypeDto[]) =>
  roomTypeIds.length === 0 ? "Mọi hạng phòng" : roomTypeIds.map((id) => roomTypes.find((item) => item.id === id)?.name ?? `#${id}`).join(", ");

export const conditionsLabel = (promotion: Pick<PromotionDto, "minNights" | "minOrderAmount" | "weekdays">) =>
  [
    promotion.minNights > 1 ? `Từ ${promotion.minNights} đêm` : null,
    promotion.minOrderAmount ? `Đơn từ ${formatVnd(promotion.minOrderAmount)}` : null,
    promotion.weekdays.length < 7 ? `Đêm ${weekdaysLabel(promotion.weekdays)}` : null,
  ].filter(Boolean).join(" · ") || "Không điều kiện";
