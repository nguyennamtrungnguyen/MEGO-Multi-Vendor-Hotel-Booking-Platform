/**
 * Quy tắc phí hủy & hoàn tiền dựa trên chính sách khách sạn (hotel_policies).
 * Dùng chung cho màn duyệt hủy và mock service; backend nên áp cùng quy tắc:
 *  - refundable = false → giữ toàn bộ số đã thanh toán;
 *  - hủy trước giờ nhận phòng ≥ freeCancelBeforeHours → miễn phí;
 *  - hủy muộn hơn → phạt cancellationFeePercent% tiền đêm đầu (tất cả các phòng trong đơn);
 *  - số hoàn = đã thanh toán − phí phạt (không âm).
 */

import type { BookingDto, HotelPolicyDto } from "../types/backend.types";

export interface CancellationQuote {
  /** Số giờ từ lúc khách gửi yêu cầu tới giờ nhận phòng (âm nếu đã quá) */
  hoursBeforeCheckIn: number;
  freeCancellation: boolean;
  firstNightAmount: number;
  /** Phí phạt theo chính sách (chưa giới hạn bởi số đã thanh toán) */
  policyPenalty: number;
  /** Phí phạt thực thu = min(phí theo chính sách, đã thanh toán) */
  penalty: number;
  refund: number;
  /** Giải thích ngắn hiển thị cho đối tác */
  explanation: string;
}

const checkInMoment = (booking: Pick<BookingDto, "checkIn">, policy: HotelPolicyDto | null): Date =>
  new Date(`${booking.checkIn}T${(policy?.checkInFrom ?? "14:00").slice(0, 5)}:00`);

export const firstNightAmount = (booking: Pick<BookingDto, "roomAmount" | "nights">): number =>
  Math.round(booking.roomAmount / Math.max(1, booking.nights));

export const quoteCancellation = (
  booking: Pick<BookingDto, "checkIn" | "roomAmount" | "nights" | "paidAmount">,
  policy: HotelPolicyDto | null,
  requestedAt: string,
): CancellationQuote => {
  const hoursBeforeCheckIn = (checkInMoment(booking, policy).getTime() - new Date(requestedAt).getTime()) / 3_600_000;
  const firstNight = firstNightAmount(booking);
  const freeHours = policy?.freeCancelBeforeHours ?? 0;
  const feePercent = policy?.cancellationFeePercent ?? 100;

  if (policy && !policy.refundable) {
    return {
      hoursBeforeCheckIn, freeCancellation: false, firstNightAmount: firstNight,
      policyPenalty: booking.paidAmount, penalty: booking.paidAmount, refund: 0,
      explanation: "Giá không hoàn tiền: giữ toàn bộ số đã thanh toán.",
    };
  }
  if (hoursBeforeCheckIn >= freeHours) {
    return {
      hoursBeforeCheckIn, freeCancellation: true, firstNightAmount: firstNight,
      policyPenalty: 0, penalty: 0, refund: booking.paidAmount,
      explanation: `Hủy trước ${freeHours} giờ so với giờ nhận phòng: miễn phí, hoàn toàn bộ.`,
    };
  }
  const policyPenalty = Math.round((firstNight * feePercent) / 100);
  const penalty = Math.min(policyPenalty, booking.paidAmount);
  return {
    hoursBeforeCheckIn, freeCancellation: false, firstNightAmount: firstNight,
    policyPenalty, penalty, refund: Math.max(0, booking.paidAmount - penalty),
    explanation: `Hủy trong vòng ${freeHours} giờ trước nhận phòng: phạt ${feePercent}% tiền đêm đầu.`,
  };
};

/** Số khách đã trả; đơn chờ khách sạn xác nhận chưa ghi nhận tiền thì tính theo tổng đơn (giống backend). */
export const amountPaid = (booking: Pick<BookingDto, "paidAmount" | "paymentStatus" | "totalAmount">): number =>
  booking.paidAmount > 0 ? booking.paidAmount : booking.paymentStatus === "AWAITING_CONFIRMATION" ? booking.totalAmount : 0;

/** Số tiền hoàn do khách sạn nhập: số nguyên trong 0…số khách đã trả. */
export const refundError = (refund: number, paidAmount: number): string | null => {
  if (!Number.isFinite(refund) || !Number.isInteger(refund) || refund < 0) return "Số tiền hoàn phải là số nguyên ≥ 0.";
  if (refund > paidAmount) return `Số tiền hoàn không vượt quá số khách đã thanh toán (${paidAmount.toLocaleString("vi-VN")} ₫).`;
  return null;
};

/** Phí phạt do đối tác tự chỉnh phải nằm trong 0…đã thanh toán. */
export const penaltyError = (penalty: number, paidAmount: number): string | null => {
  if (!Number.isFinite(penalty) || !Number.isInteger(penalty) || penalty < 0) return "Phí phạt phải là số nguyên ≥ 0.";
  if (penalty > paidAmount) return `Phí phạt không vượt quá số khách đã thanh toán (${paidAmount.toLocaleString("vi-VN")} ₫).`;
  return null;
};

/** Đơn CONFIRMED đã quá giờ nhận phòng: ngày đến đã qua, hoặc là hôm nay và đã quá giờ khách báo / giờ nhận phòng muộn nhất. */
export const isOverdueArrival = (
  booking: Pick<BookingDto, "status" | "checkIn" | "expectedArrival">,
  policy: HotelPolicyDto | null,
  now: Date,
  today: string,
): boolean => {
  if (booking.status !== "CONFIRMED" || booking.checkIn > today) return false;
  if (booking.checkIn < today) return true;
  const deadline = (booking.expectedArrival ?? policy?.checkInUntil ?? "23:59").slice(0, 5);
  const [hours, minutes] = deadline.split(":").map(Number);
  return now.getHours() * 60 + now.getMinutes() > hours * 60 + minutes;
};
