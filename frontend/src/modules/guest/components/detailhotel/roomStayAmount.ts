/** Thuế & phí cộng ở bước đặt phòng (CustomerService.TAX_RATE): 10% tiền phòng trước giảm giá. */
export const BOOKING_TAX_RATE = 0.1;

type StayPricedRoom = {
  pricePerNight: number;
  originalPrice?: number | null;
  stayTotal?: number | null;
  stayNights?: number | null;
};

/**
 * Tiền 1 phòng cho cả kỳ ở. Ưu tiên stayTotal của backend (cộng giá riêng từng đêm, giống bước đặt phòng),
 * vì giá cuối tuần / ngày lễ khác giá gốc nên pricePerNight × số đêm sẽ lệch.
 * Khi backend đã áp sẵn giá khuyến mãi (có originalPrice) thì giữ cách tính cũ theo pricePerNight.
 */
export function roomStayAmount(room: StayPricedRoom, nightsCount: number): number {
  if (!room.originalPrice && room.stayTotal && room.stayTotal > 0 && room.stayNights === nightsCount) {
    return room.stayTotal;
  }
  return room.pricePerNight * nightsCount;
}
