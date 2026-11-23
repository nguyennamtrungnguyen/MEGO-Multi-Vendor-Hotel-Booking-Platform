import { Link, useSearchParams } from "react-router-dom";
import {
  BedDouble,
  Users,
  Maximize2,
  Coffee,
  CheckCircle2,
  ChevronRight,
} from "../../../../components/common/Icons";
import type { HotelRoom } from "../../../../types/accommodation";

interface RoomCardProps {
  hotelId?: string;
  room: HotelRoom;
  nightsCount: number;
  guests?: number;
  selectedRoomId?: string;
  selectedQuantities: Record<string, number>;
  hasEnoughTotalCapacity?: boolean;
  onSelectRoom: (room: HotelRoom, quantity: number) => void;
}

export const RoomCard = ({
  hotelId,
  room,
  nightsCount,
  guests = 2,
  selectedRoomId,
  selectedQuantities,
  hasEnoughTotalCapacity = false,
  onSelectRoom,
}: RoomCardProps) => {
  const [searchParams] = useSearchParams();
  const isSelected = selectedQuantities[room.id] !== undefined;
  const quantity = selectedQuantities[room.id] ?? 0;
  const quantityLabel = isSelected ? String(quantity) : "—";
  const maxAvailable = Math.max(0, room.availableRooms);
  const isSoldOut = maxAvailable <= 0;
  const maxPerRoom = Math.max(1, room.maxAdults ?? room.maxGuests ?? 2);
  const minRoomsForGuests = Math.ceil(guests / maxPerRoom);
  const isOverCapacity = !hasEnoughTotalCapacity && quantity > 0 && guests > maxPerRoom * quantity;

  const roomDetailLink = hotelId
    ? `/hotels/${hotelId}/rooms/${room.id}${
        searchParams.toString() ? `?${searchParams.toString()}` : ""
      }`
    : "#";

  const roomImage = room.imageUrl ? (
    <img
      src={room.imageUrl}
      alt={room.name}
      className="h-full w-full object-cover group-hover:scale-105 transition-transform duration-500"
    />
  ) : (
    <div className="flex h-full w-full items-center justify-center text-xs text-slate-400">
      Chưa có ảnh phòng
    </div>
  );

  // Tính tiền giảm giá mỗi đêm
  const discountPerNight =
    room.promotionValue != null
      ? room.promotionType === "PERCENT"
        ? Math.round((room.pricePerNight * room.promotionValue) / 100)
        : Math.min(room.promotionValue, room.pricePerNight)
      : 0;

  const hasPromoDiscount = (!room.originalPrice || room.originalPrice <= room.pricePerNight) && discountPerNight > 0;
  const displayOriginalPrice = room.originalPrice && room.originalPrice > room.pricePerNight ? room.originalPrice : hasPromoDiscount ? room.pricePerNight : null;
  const effectivePricePerNight = hasPromoDiscount
    ? Math.max(0, room.pricePerNight - discountPerNight)
    : room.pricePerNight;

  const rawTotalPrice = room.pricePerNight * nightsCount * quantity;
  const totalDiscount = discountPerNight * nightsCount * quantity;
  const effectiveTotalPrice = Math.max(0, rawTotalPrice - totalDiscount);
  const promotionDiscount =
    room.promotionValue != null
      ? room.promotionType === "PERCENT"
        ? `${room.promotionValue}%`
        : `${new Intl.NumberFormat("vi-VN").format(room.promotionValue)}₫`
      : null;
  const changeQuantity = (nextQuantity: number) => {
    onSelectRoom(room, nextQuantity);
  };

  return (
    <div className={`bg-white rounded-3xl border p-5 sm:p-6 transition-all duration-300 shadow-xs flex flex-col md:flex-row gap-5 group ${
      selectedRoomId === room.id
        ? "border-[#1677FF] ring-2 ring-blue-100"
        : isSelected
          ? "border-blue-200"
          : "border-slate-200/90 hover:border-blue-400"
    }`}>
      {/* ── 1. Room Image & Status ── */}
      <div className="w-full md:w-64 lg:w-72 shrink-0 rounded-2xl overflow-hidden aspect-[16/11] md:aspect-auto h-52 bg-slate-100 relative">
        {hotelId ? (
          <Link to={roomDetailLink} className="block h-full w-full">{roomImage}</Link>
        ) : (
          roomImage
        )}
        {/* Availability Badge */}
        <div className="absolute top-2.5 left-2.5 pointer-events-none">
          {isSoldOut ? (
            <span className="px-2.5 py-1 rounded-lg bg-red-600 text-white text-[11px] font-bold shadow-xs">
              Hết phòng
            </span>
          ) : maxAvailable <= 3 ? (
            <span className="px-2.5 py-1 rounded-lg bg-amber-500 text-white text-[11px] font-bold shadow-xs">
              Chỉ còn {maxAvailable} phòng trống!
            </span>
          ) : (
            <span className="px-2.5 py-1 rounded-lg bg-slate-900/70 backdrop-blur-xs text-white text-[11px] font-medium">
              Còn {maxAvailable} phòng
            </span>
          )}
        </div>
      </div>

      {/* ── 2. Room Details & Specs ── */}
      <div className="flex-1 flex flex-col justify-between">
        <div>
          <div className="flex items-center justify-between gap-2 mb-1.5">
            <h3 className="text-lg sm:text-xl font-bold text-slate-900 group-hover:text-[#1677FF] transition-colors">
              {hotelId ? (
                <Link to={roomDetailLink} className="hover:underline">
                  {room.name}
                </Link>
              ) : (
                room.name
              )}
            </h3>
            {hotelId && (
              <Link
                to={roomDetailLink}
                className="text-xs font-bold text-[#1677FF] hover:underline shrink-0 hidden sm:inline-flex items-center gap-1"
              >
                <span>Chi tiết phòng</span>
                <ChevronRight className="w-3.5 h-3.5" />
              </Link>
            )}
          </div>

          {/* Specifications Pills */}
          <div className="flex flex-wrap items-center gap-3 sm:gap-4 text-xs text-slate-500 mb-3.5">
            <span className="inline-flex items-center gap-1.5 font-medium text-slate-700">
              <BedDouble className="w-4 h-4 text-slate-400" />
              {room.bedType || "Chưa cập nhật"}
            </span>
            <span className={`inline-flex items-center gap-1.5 font-medium ${
              !(hasEnoughTotalCapacity && quantity > 0) && guests > maxPerRoom ? "text-amber-600 font-semibold" : "text-slate-700"
            }`}>
              <Users className="w-4 h-4 text-slate-400" />
              {room.maxAdults != null
                ? room.maxChildren
                  ? `Tối đa ${room.maxAdults} người lớn, ${room.maxChildren} trẻ em/phòng`
                  : `Tối đa ${room.maxAdults} người lớn/phòng`
                : `Tối đa ${room.maxGuests} khách/phòng`}
              {!(hasEnoughTotalCapacity && quantity > 0) && guests > maxPerRoom && ` (cần ≥ ${minRoomsForGuests} phòng cho ${guests} người lớn)`}
            </span>
            <span className="inline-flex items-center gap-1.5 font-medium text-slate-700">
              <Maximize2 className="w-4 h-4 text-slate-400" />
              {room.areaM2 != null ? `${room.areaM2} m²` : "Chưa cập nhật"}
            </span>
            {room.view && (
              <span className="inline-flex items-center gap-1.5 text-blue-600 font-medium">
                {room.view}
              </span>
            )}
          </div>

          {/* Included Policies Checklist */}
          {(room.breakfastIncluded || room.freeCancellation) && (
            <div className="space-y-1.5 text-xs mb-3">
              {room.breakfastIncluded && (
                <div className="flex items-center gap-2 text-blue-600 font-semibold">
                  <Coffee className="w-3.5 h-3.5 shrink-0" />
                  <span>Bao gồm bữa sáng buffet miễn phí mỗi ngày</span>
                </div>
              )}
              {room.freeCancellation && (
                <div className="flex items-center gap-2 text-emerald-600 font-semibold">
                  <CheckCircle2 className="w-3.5 h-3.5 shrink-0" />
                  <span>Hủy phòng miễn phí trước 24h</span>
                </div>
              )}
            </div>
          )}

          {/* Room Amenities Chips */}
          <div className="flex flex-wrap gap-1.5">
            {room.amenities.map((item, idx) => (
              <span
                key={idx}
                className="px-2 py-0.5 rounded-md bg-slate-100 text-slate-600 text-[11px] font-medium"
              >
                {item}
              </span>
            ))}
          </div>
        </div>

        {/* ── 3. Bottom Price & Room Quantity Selector ── */}
        <div className="pt-4 mt-3 border-t border-slate-100 flex flex-col sm:flex-row items-start sm:items-end justify-between gap-4">
          {/* Price Calculation */}
          <div>
            <span className="text-[11px] text-slate-400 block font-medium">
              Giá 1 đêm / 1 phòng
            </span>
            <div className="flex items-baseline gap-2">
              {displayOriginalPrice && (
                <span className="text-xs text-slate-400 line-through">
                  {displayOriginalPrice.toLocaleString("vi-VN")}₫
                </span>
              )}
              <span className="text-xl sm:text-2xl font-extrabold text-[#1677FF]">
                {effectivePricePerNight.toLocaleString("vi-VN")}₫
              </span>
            </div>
            {nightsCount > 1 && quantity > 0 && (
              <span className="text-xs text-slate-500 block font-medium mt-0.5">
                Tạm tính cho {nightsCount} đêm (x{quantity} phòng):{" "}
                {totalDiscount > 0 ? (
                  <>
                    <span className="line-through text-slate-400 mr-1">
                      {rawTotalPrice.toLocaleString("vi-VN")}₫
                    </span>
                    <span className="font-bold text-slate-900">
                      {effectiveTotalPrice.toLocaleString("vi-VN")}₫
                    </span>
                  </>
                ) : (
                  <span className="font-bold text-slate-900">
                    {rawTotalPrice.toLocaleString("vi-VN")}₫
                  </span>
                )}
              </span>
            )}
            <span className="text-[10px] text-slate-400 block">
              Đã bao gồm thuế GTGT & phí dịch vụ
            </span>
            {promotionDiscount && room.promotionCode && (
              <span className="text-xs text-emerald-700 block mt-1 font-semibold">
                Giảm {promotionDiscount}
                {discountPerNight > 0 ? ` (tiết kiệm ${discountPerNight.toLocaleString("vi-VN")}₫/đêm)` : ""} · Mã {room.promotionCode}
              </span>
            )}
          </div>

          {/* Quantity Selector */}
          <div className="flex flex-col items-end gap-1.5 w-full sm:w-auto">
            {!isSoldOut && (
              <div className="flex items-center border border-slate-200 rounded-xl overflow-hidden bg-slate-50">
                <button
                  type="button"
                  onClick={() => changeQuantity(Math.max(0, quantity - 1))}
                  disabled={quantity <= 0}
                  className="px-2.5 py-1 text-slate-600 hover:bg-slate-200 disabled:opacity-40 text-sm font-bold"
                >
                  -
                </button>
                <span className="px-3 py-1 text-xs font-bold text-slate-800 min-w-[2ch] text-center">
                  {quantityLabel}
                </span>
                <button
                  type="button"
                  onClick={() => changeQuantity(Math.min(maxAvailable, quantity + 1))}
                  disabled={quantity >= maxAvailable}
                  className="px-2.5 py-1 text-slate-600 hover:bg-slate-200 disabled:opacity-40 text-sm font-bold"
                >
                  +
                </button>
              </div>
            )}
            {isOverCapacity && (
              <span className="text-[11px] font-semibold text-red-600 text-right">
                Hạng phòng này tối đa {maxPerRoom} khách/phòng (cần ≥ {minRoomsForGuests} phòng cho {guests} khách)
              </span>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
