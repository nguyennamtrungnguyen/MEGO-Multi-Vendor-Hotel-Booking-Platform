import { useState, useMemo } from "react";
import { RoomCard } from "./RoomCard";
import { BedDouble, Check } from "../../../../components/common/Icons";
import type { HotelRoom } from "../../../../types/accommodation";

interface RoomListProps {
  hotelId?: string;
  rooms?: HotelRoom[];
  nightsCount: number;
  checkInDate: string;
  guests?: number;
  selectedRoomId?: string;
  selectedQuantities: Record<string, number>;
  onSelectRoom: (room: HotelRoom, quantity: number) => void;
}

type RoomFilterTab = "all" | "standard" | "king" | "cancellation";

const isKingRoom = (room: HotelRoom) =>
  `${room.name} ${room.bedType ?? ""} ${room.subTitle ?? ""}`
    .toLowerCase()
    .includes("king");

export const RoomList = ({
  hotelId,
  rooms = [],
  nightsCount,
  checkInDate,
  guests = 2,
  selectedRoomId,
  selectedQuantities,
  onSelectRoom,
}: RoomListProps) => {
  const [activeTab, setActiveTab] = useState<RoomFilterTab>("all");

  const filteredRooms = useMemo(() => {
    return rooms.filter((room) => {
      if (activeTab === "standard") return !isKingRoom(room);
      if (activeTab === "king") return isKingRoom(room);
      if (activeTab === "cancellation") return room.freeCancellation;
      return true;
    });
  }, [rooms, activeTab]);

  const totalSelectedCapacity = useMemo(
    () =>
      rooms.reduce((sum, r) => {
        const qty = selectedQuantities[r.id] ?? 0;
        if (qty <= 0) return sum;
        return sum + Math.max(1, r.maxAdults ?? r.maxGuests ?? 2) * qty;
      }, 0),
    [rooms, selectedQuantities],
  );
  const hasEnoughTotalCapacity = totalSelectedCapacity >= guests;

  return (
    <section id="rooms-section" className="space-y-5">
      {/* ── Section Header ── */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900 tracking-tight">
            Chọn phòng còn trống
          </h2>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Ngày nhận phòng: <span className="font-semibold text-slate-800">{checkInDate}</span> ({nightsCount} đêm)
          </p>
        </div>

        {/* Room Filter Pills */}
        <div className="flex flex-wrap items-center gap-1.5 bg-slate-100 p-1 rounded-2xl">
          <button
            type="button"
            onClick={() => setActiveTab("all")}
            className={`px-3 py-1.5 rounded-xl text-xs font-semibold transition-all ${
              activeTab === "all"
                ? "bg-white text-[#1677FF] shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            Tất cả ({rooms.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("standard")}
            className={`px-3 py-1.5 rounded-xl text-xs font-semibold transition-all flex items-center gap-1 ${
              activeTab === "standard"
                ? "bg-white text-[#1677FF] shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            {activeTab === "standard" && <Check className="w-3 h-3 text-[#1677FF]" />}
            Phòng tiêu chuẩn ({rooms.filter((room) => !isKingRoom(room)).length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("king")}
            className={`px-3 py-1.5 rounded-xl text-xs font-semibold transition-all flex items-center gap-1 ${
              activeTab === "king"
                ? "bg-white text-[#1677FF] shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            {activeTab === "king" && <Check className="w-3 h-3 text-[#1677FF]" />}
            Phòng King size ({rooms.filter(isKingRoom).length})
          </button>
         
        </div>
      </div>

      {/* ── Rooms Stack ── */}
      {filteredRooms.length > 0 ? (
        <div className="space-y-4">
          {filteredRooms.map((room) => (
            <RoomCard
              key={room.id}
              hotelId={hotelId}
              room={room}
              nightsCount={nightsCount}
              guests={guests}
              selectedRoomId={selectedRoomId}
              selectedQuantities={selectedQuantities}
              hasEnoughTotalCapacity={hasEnoughTotalCapacity}
              onSelectRoom={onSelectRoom}
            />
          ))}
        </div>
      ) : (
        <div className="bg-white rounded-3xl border border-slate-200/90 p-8 text-center text-slate-500 space-y-3">
          <div className="w-12 h-12 rounded-2xl bg-slate-100 flex items-center justify-center mx-auto text-slate-400">
            <BedDouble className="w-6 h-6" />
          </div>
          <p className="text-sm font-semibold text-slate-800">
            Không có phòng nào phù hợp với bộ lọc đã chọn
          </p>
          <button
            type="button"
            onClick={() => setActiveTab("all")}
            className="text-xs text-[#1677FF] font-bold hover:underline"
          >
            Xem lại tất cả các phòng
          </button>
        </div>
      )}
    </section>
  );
};
