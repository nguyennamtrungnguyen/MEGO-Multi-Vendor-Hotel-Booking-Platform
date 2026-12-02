import {
  Calendar,
  Users,
  Sparkles,
  ShieldCheck,
  Phone,
  ChevronRight,
} from "../../../../components/common/Icons";
import type { HotelRoom } from "../../../../types/accommodation";
import { BOOKING_TAX_RATE, roomStayAmount } from "./roomStayAmount";

interface SelectedRoom {
  room: HotelRoom;
  quantity: number;
}

interface BookingSummaryCardProps {
  startingPrice: number;
  selectedRoom: HotelRoom | null;
  selectedRooms: SelectedRoom[];
  selectedQuantity: number;
  originalPrice?: number;
  discountPercent?: number;
  promotionCode?: string | null;
  promotionType?: "PERCENT" | "FIXED_AMOUNT" | null;
  promotionValue?: number | null;
  checkIn: string;
  checkOut: string;
  guests: number;
  rooms: number;
  nightsCount: number;
  onCheckInChange: (val: string) => void;
  onCheckOutChange: (val: string) => void;
  onGuestsChange: (val: number) => void;
  onRoomsChange: (val: number) => void;
  onScrollToRooms: () => void;
  onBookNow: (room: HotelRoom, quantity: number) => void;
  onBookSelectedRooms?: () => void;
}

export const BookingSummaryCard = ({
  startingPrice: _startingPrice,
  selectedRoom,
  selectedRooms,
  selectedQuantity,
  originalPrice,
  discountPercent,
  promotionCode,
  promotionType,
  promotionValue,
  checkIn,
  checkOut,
  guests,
  rooms: _rooms,
  nightsCount,
  onCheckInChange,
  onCheckOutChange,
  onGuestsChange,
  onScrollToRooms,
  onBookNow,
  onBookSelectedRooms,
}: BookingSummaryCardProps) => {
  const selectedRoomCount = selectedRooms.reduce(
    (total, selection) => total + selection.quantity,
    0,
  );
  const totalSelectedCapacity = selectedRooms.reduce(
    (total, selection) =>
      total +
      Math.max(1, selection.room.maxAdults ?? selection.room.maxGuests ?? 2) *
        selection.quantity,
    0,
  );
  const isMultiRoomSelection = selectedRooms.length > 1;
  const isTotalUnderCapacity =
    selectedRoomCount > 0 && guests > totalSelectedCapacity;
  const primarySelectedRoom = selectedRoom ?? selectedRooms[selectedRooms.length - 1]?.room ?? null;
  const primarySelectedQuantity =
    selectedRoom ? selectedQuantity : selectedRooms[selectedRooms.length - 1]?.quantity ?? 0;
  const displayPrice = primarySelectedRoom?.pricePerNight ?? 0;
  const roomCount = selectedRoomCount;
  const estimatedTotal = selectedRoomCount > 0
    ? selectedRooms.reduce(
        (total, selection) =>
          total + roomStayAmount(selection.room, nightsCount) * selection.quantity,
        0,
      )
    : primarySelectedRoom && primarySelectedQuantity > 0
      ? roomStayAmount(primarySelectedRoom, nightsCount) * primarySelectedQuantity
      : 0;
  const hasValidPrice = primarySelectedRoom !== null && displayPrice > 0;
  const promotionDiscount =
    promotionValue != null
      ? promotionType === "PERCENT"
        ? `${promotionValue}%`
        : `${promotionValue.toLocaleString("vi-VN")}₫`
      : null;

  // Tính số tiền giảm giá mỗi đêm cho khối đầu trang
  const discountPerNight =
    displayPrice > 0 && promotionValue != null
      ? promotionType === "PERCENT"
        ? Math.round((displayPrice * promotionValue) / 100)
        : Math.min(promotionValue, displayPrice)
      : 0;
  const hasPromoPricePerNight = (!originalPrice || originalPrice <= displayPrice) && discountPerNight > 0;
  const topOriginalPrice = originalPrice && originalPrice > displayPrice ? originalPrice : hasPromoPricePerNight ? displayPrice : null;
  const topSalePrice = hasPromoPricePerNight ? Math.max(0, displayPrice - discountPerNight) : displayPrice;

  // Tính số tiền giảm thực tế (theo đơn vị VND) cho toàn bộ các phòng đã chọn
  const calculatedDiscountAmount = selectedRoomCount > 0
    ? selectedRooms.reduce((sum, selection) => {
        const itemTotal = roomStayAmount(selection.room, nightsCount) * selection.quantity;
        const itemDiscount =
          selection.room.promotionValue != null
            ? selection.room.promotionType === "PERCENT"
              ? Math.round((itemTotal * selection.room.promotionValue) / 100)
              : Math.min(selection.room.promotionValue, itemTotal)
            : 0;
        return sum + itemDiscount;
      }, 0)
    : primarySelectedRoom && primarySelectedQuantity > 0 && promotionValue != null
      ? promotionType === "PERCENT"
        ? Math.round((estimatedTotal * promotionValue) / 100)
        : Math.min(promotionValue, estimatedTotal)
      : 0;

  const discountAmount = calculatedDiscountAmount;
  // Giống bước đặt phòng: thuế 10% tính trên tiền phòng trước giảm, tổng = tiền phòng + thuế − giảm giá
  const estimatedTax = Math.round(estimatedTotal * BOOKING_TAX_RATE);
  const estimatedGrandTotal = Math.max(0, estimatedTotal + estimatedTax - discountAmount);
  return (
    <aside className="bg-white rounded-3xl border border-slate-200/90 shadow-sm p-5 space-y-3.5 max-h-[calc(100vh-148px)] overflow-y-auto">
      {/* ── 1. Top Price Block ── */}
      <div className="pb-3 border-b border-slate-100">
        <div className="flex items-center justify-between mb-1">
          <span className="text-xs text-slate-400 font-medium">Giá mỗi đêm từ</span>
          {hasValidPrice && discountPercent && discountPercent > 0 && (
            <span className="px-2 py-0.5 rounded-md bg-red-50 text-red-600 text-[11px] font-bold border border-red-200">
              Ưu đãi đến {discountPercent}%
            </span>
          )}
        </div>

        {hasValidPrice ? (
          <>
            <div className="flex items-baseline gap-2">
              {topOriginalPrice && hasValidPrice && (
                <span className="text-sm text-slate-400 line-through">
                  {topOriginalPrice.toLocaleString("vi-VN")}₫
                </span>
              )}
              <span className="text-2xl sm:text-3xl font-extrabold text-[#1677FF]">
                {topSalePrice.toLocaleString("vi-VN")}₫
              </span>
              <span className="text-xs text-slate-500">/ đêm</span>
            </div>
            {primarySelectedRoom && primarySelectedQuantity > 0 && (
              <p className="mt-1 text-xs font-semibold text-slate-600">
                Đang đặt: {primarySelectedRoom.name} ({primarySelectedQuantity} phòng)
              </p>
            )}
            {promotionDiscount && promotionCode && (
              <p className="mt-1 text-xs font-semibold text-emerald-700">
                Mã {promotionCode} · giảm {promotionDiscount}
                {discountPerNight > 0 ? ` (tiết kiệm ${discountPerNight.toLocaleString("vi-VN")}₫/đêm)` : ""}
              </p>
            )}
          </>
        ) : (
          <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 px-3 py-3 text-center text-[11px] font-semibold text-slate-500">
            Chọn phòng để xem giá
          </div>
        )}
      </div>

      {/* ── 2. Dates Selection Box ── */}
      <div className="p-3.5 rounded-2xl bg-slate-50 border border-slate-200/80 space-y-3">
        <div className="grid grid-cols-2 gap-2">
          <div>
            <label className="block text-[10px] uppercase font-bold text-slate-500 mb-1 flex items-center gap-1">
              <Calendar className="w-3 h-3 text-[#1677FF]" />
              Nhận phòng
            </label>
            <input
              type="date"
              value={checkIn}
              onChange={(e) => onCheckInChange(e.target.value)}
              className="w-full text-xs font-bold text-slate-900 bg-white border border-slate-200 rounded-xl p-2 focus:outline-none focus:ring-2 focus:ring-[#1677FF]/20"
            />
          </div>

          <div>
            <label className="block text-[10px] uppercase font-bold text-slate-500 mb-1 flex items-center gap-1">
              <Calendar className="w-3 h-3 text-[#1677FF]" />
              Trả phòng
            </label>
            <input
              type="date"
              min={checkIn}
              value={checkOut}
              onChange={(e) => onCheckOutChange(e.target.value)}
              className="w-full text-xs font-bold text-slate-900 bg-white border border-slate-200 rounded-xl p-2 focus:outline-none focus:ring-2 focus:ring-[#1677FF]/20"
            />
          </div>
        </div>
        
  {/* Guests & Rooms Selector */}
<div className="pt-3 border-t border-slate-200/60 space-y-3">
  {/* Người lớn */}
  <div className="flex items-center justify-between gap-3 text-xs">
    <span className="text-slate-500 flex items-center gap-1">
      <Users className="w-3.5 h-3.5 text-slate-400" />
      Người lớn
    </span>

    <div className="flex items-center gap-3">
      <button
        type="button"
        onClick={() => onGuestsChange(Math.max(1, guests - 1))}
        disabled={guests <= 1}
        className="w-7 h-7 rounded-lg border border-slate-200 flex items-center justify-center font-bold disabled:opacity-30 hover:bg-slate-100"
      >
        -
      </button>

      <span className="w-4 text-center font-bold text-slate-800">
        {guests}
      </span>

      <button
        type="button"
        onClick={() => onGuestsChange(guests + 1)}
        className="w-7 h-7 rounded-lg border border-slate-200 flex items-center justify-center font-bold hover:bg-slate-100"
      >
        +
      </button>
    </div>
  </div>
</div>
      </div>

      {/* ── 3. Total Calculation Preview ── */}
      <div className="space-y-2 text-xs">
        <div className="flex justify-between text-slate-600">
          <span>Thời gian lưu trú:</span>
          <span className="font-semibold text-slate-900">{nightsCount} đêm</span>
        </div>
        <div className="flex justify-between text-slate-600">
          <span>Tổng số phòng đã chọn:</span>
          <span className="font-semibold text-slate-900">{roomCount}</span>
        </div>
        {estimatedTotal > 0 && (
          <>
            <div className="flex justify-between text-slate-500">
              <span>Tạm tính (chưa giảm):</span>
              <span className={`font-semibold ${discountAmount > 0 ? "line-through text-slate-400" : "text-[#1677FF] text-sm"}`}>
                {estimatedTotal.toLocaleString("vi-VN")}₫
              </span>
            </div>
            {discountAmount > 0 && (
              <div className="flex justify-between text-emerald-700">
                <span className="flex items-center gap-1">
                  <span className="inline-block w-3 h-3 rounded-full bg-emerald-100 text-emerald-600 text-[8px] font-bold flex items-center justify-center">%</span>
                  Giảm giá ({promotionDiscount}):
                </span>
                <span className="font-bold">-{discountAmount.toLocaleString("vi-VN")}₫</span>
              </div>
            )}
            <div className="flex justify-between text-slate-500">
              <span>Thuế &amp; phí (10%):</span>
              <span className="font-semibold">+{estimatedTax.toLocaleString("vi-VN")}₫</span>
            </div>
            <div className="flex justify-between pt-1 border-t border-slate-100">
              <span className="font-semibold text-slate-700">Tổng dự kiến (gồm thuế):</span>
              <span className="font-bold text-[#1677FF] text-sm">
                {estimatedGrandTotal.toLocaleString("vi-VN")}₫
              </span>
            </div>
          </>
        )}
        {estimatedTotal === 0 && (
          <div className="flex justify-between text-slate-600">
            <span>Tạm tính ước lượng:</span>
            <span className="font-bold text-[#1677FF] text-sm">0₫</span>
          </div>
        )}
      </div>

      {selectedRooms.length > 0 && (
        <div className="space-y-2 border-t border-slate-100 pt-3">
          <p className="text-xs font-bold text-slate-700">Các phòng đã chọn</p>
          {selectedRooms.map(({ room, quantity }) => {
            const roomOriginalTotal = roomStayAmount(room, nightsCount) * quantity;
            const roomDiscountAmount =
              room.promotionValue != null
                ? room.promotionType === "PERCENT"
                  ? Math.round((roomOriginalTotal * room.promotionValue) / 100)
                  : Math.min(room.promotionValue, roomOriginalTotal)
                : 0;
            const roomFinalTotal = Math.max(0, roomOriginalTotal - roomDiscountAmount);
            const maxPerRoom = Math.max(1, room.maxAdults ?? room.maxGuests ?? 2);
            const overCap = !isMultiRoomSelection && guests > maxPerRoom * quantity;
            const minNeeded = Math.ceil(guests / maxPerRoom);
            return (
              <div
                key={room.id}
                className={`rounded-xl p-2.5 space-y-1.5 ${
                  overCap ? "bg-red-50 border border-red-200" : "bg-slate-50"
                }`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <p className="truncate text-xs font-semibold text-slate-800">
                      {room.name} × {quantity}
                    </p>
                  <div className="flex items-center gap-1.5 text-[11px]">
                    {roomDiscountAmount > 0 ? (
                      <>
                        <span className="line-through text-slate-400">
                          {roomOriginalTotal.toLocaleString("vi-VN")}₫
                        </span>
                        <span className="font-bold text-[#1677FF]">
                          {roomFinalTotal.toLocaleString("vi-VN")}₫
                        </span>
                        <span className="text-[10px] font-semibold text-emerald-600">
                          (-{room.promotionType === "PERCENT" ? `${room.promotionValue}%` : `${room.promotionValue?.toLocaleString("vi-VN")}₫`})
                        </span>
                      </>
                    ) : (
                      <span className="text-slate-500 font-medium">
                        {roomOriginalTotal.toLocaleString("vi-VN")}₫
                      </span>
                    )}
                  </div>
                    <p className="text-[11px] text-slate-500">
                      {(roomStayAmount(room, nightsCount) * quantity).toLocaleString("vi-VN")}₫ · Tối đa {maxPerRoom * quantity} người lớn{room.maxChildren ? `, ${room.maxChildren * quantity} trẻ em` : ""}
                    </p>
                  </div>
                </div>
                {overCap && (
                  <p className="text-[11px] font-semibold text-red-600 leading-snug">
                    Hạng phòng {room.name} tối đa {maxPerRoom} người lớn/phòng. Với {guests} khách, vui lòng chọn tối thiểu {minNeeded} phòng hoặc giảm số khách.
                  </p>
                )}
              </div>
            );
          })}
          {isMultiRoomSelection && isTotalUnderCapacity && (
            <div className="rounded-xl bg-red-50 border border-red-200 p-2.5 text-[11px] font-semibold text-red-600 leading-snug">
              Tổng sức chứa {selectedRoomCount} phòng đã chọn là {totalSelectedCapacity} người lớn, chưa đủ cho {guests} người lớn. Vui lòng chọn thêm phòng hoặc giảm số khách.
            </div>
          )}
          <p className="text-[10px] leading-relaxed text-slate-500">
            Mỗi loại phòng được đặt và thanh toán thành đơn riêng.
          </p>
        </div>
      )}

      {/* ── 4. Primary CTA Button ── */}
      <button
        type="button"
        disabled={Boolean(
          selectedRoomCount > 0
            ? isTotalUnderCapacity
            : selectedRoom &&
                guests > Math.max(1, selectedRoom.maxAdults ?? selectedRoom.maxGuests ?? 2) * selectedQuantity,
        )}
        onClick={() =>
          isMultiRoomSelection && onBookSelectedRooms
            ? onBookSelectedRooms()
            : selectedRoom
              ? onBookNow(selectedRoom, selectedQuantity)
              : onScrollToRooms()
        }
        className="w-full py-3 px-4 rounded-xl bg-[#1677FF] hover:bg-blue-600 active:scale-95 disabled:bg-slate-300 disabled:shadow-none disabled:cursor-not-allowed text-white font-bold text-sm shadow-md shadow-blue-500/20 transition-all text-center flex items-center justify-center gap-2 cursor-pointer"
      >
        <span>
          {isMultiRoomSelection
            ? `Đặt ${selectedRoomCount} phòng đã chọn`
            : selectedRoom
              ? "Đặt ngay loại đang chọn"
              : "Chọn phòng trống"}
        </span>
        <ChevronRight className="w-4 h-4" />
      </button>

      {/* ── 5. MeGo Price Guarantee & Trust ── */}
      <div className="p-3 rounded-2xl bg-blue-50/70 border border-blue-100 text-xs text-blue-900 space-y-1">
        <p className="font-bold flex items-center gap-1.5">
          <Sparkles className="w-3.5 h-3.5 text-[#1677FF]" />
          Cam kết đảm bảo giá MeGo
        </p>
        <p className="text-slate-600 leading-relaxed text-[11px]">
          Giá minh bạch, không phí ẩn. Hoàn trả chênh lệch nếu tìm thấy giá thấp hơn.
        </p>
      </div>

      {/* ── 6. Hotline Support ── */}
      <div className="pt-2 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
        <span className="flex items-center gap-1.5 font-medium">
          <ShieldCheck className="w-4 h-4 text-emerald-500" />
          Hỗ trợ đặt phòng 24/7
        </span>
        <a
          href="tel:19001234"
          className="font-bold text-blue-600 hover:underline flex items-center gap-1"
        >
          <Phone className="w-3.5 h-3.5" />
          1900 1234
        </a>
      </div>
    </aside>
  );
};
