import React, { useState, useEffect } from "react";
import { useParams, useSearchParams, Link, useNavigate, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { useAppSelector } from "../../../stores/store";
import {
  RoomDetailHeader,
  RoomGallery,
  RoomQualityGuarantee,
  RoomSpecifications,
  RoomAmenities,
  RoomPolicies,
  RoomBookingBar,
} from "../components/roomdetail";
import { HotelsService } from "../../../services/hotels.service";
import { trackViewRoom } from "../../../services/trackingService";
import { ShieldAlert, ArrowLeft } from "../../../components/common/Icons";
import { customerApiMethods } from "../../customer/services/customerApi";

export const RoomDetailPage: React.FC = () => {
  const { hotelId, roomId } = useParams<{ hotelId: string; roomId: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { isAuthenticated } = useAppSelector((state) => state.auth);
  const [duplicateWarningModal, setDuplicateWarningModal] = useState<{
    message: string;
    onConfirm: () => void;
  } | null>(null);

  // Search parameters for dates and occupancy
  const today = new Date();
  const formatIsoDate = (d: Date) => d.toISOString().split("T")[0];
  const todayStr = formatIsoDate(today);

  const defaultCheckInDate = new Date();
  defaultCheckInDate.setDate(today.getDate() + 2);
  const defaultCheckOutDate = new Date();
  defaultCheckOutDate.setDate(defaultCheckInDate.getDate() + 1);

  const checkIn = searchParams.get("checkIn") || formatIsoDate(defaultCheckInDate);
  const checkOut = searchParams.get("checkOut") || formatIsoDate(defaultCheckOutDate);
  const guests = Math.max(1, parseInt(searchParams.get("guests") || searchParams.get("adults") || "2", 10) || 2);
  const childrenCount = Math.max(0, parseInt(searchParams.get("children") || "0", 10) || 0);
  const initialRooms = Math.max(1, parseInt(searchParams.get("rooms") || "1", 10) || 1);

  const nightsCount = Math.max(
    1,
    Math.floor((Date.parse(checkOut) - Date.parse(checkIn)) / 86400000) || 1,
  );

  const updateRoomParams = (updates: Record<string, string>) => {
    const next = new URLSearchParams(searchParams);
    Object.entries(updates).forEach(([k, v]) => next.set(k, v));
    setSearchParams(next, { replace: true, preventScrollReset: true });
  };

  const handleCheckInChange = (nextIn: string) => {
    if (!nextIn || nextIn < todayStr) return;
    if (nextIn >= checkOut) {
      const nextOutDate = new Date(`${nextIn}T00:00:00`);
      nextOutDate.setDate(nextOutDate.getDate() + 1);
      updateRoomParams({ checkIn: nextIn, checkOut: formatIsoDate(nextOutDate) });
    } else {
      updateRoomParams({ checkIn: nextIn });
    }
  };

  const handleCheckOutChange = (nextOut: string) => {
    if (!nextOut || nextOut <= checkIn) return;
    updateRoomParams({ checkOut: nextOut });
  };

  // Load hotel and room data
  const [data, setData] = useState<Awaited<ReturnType<typeof HotelsService.fetchRoomById>>>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState("");

  useEffect(() => {
    if (!hotelId || !roomId) {
      setIsLoading(false);
      return;
    }
    let isMounted = true;
    setIsLoading(true);
    setLoadError("");
    HotelsService.fetchRoomById(hotelId, roomId, { checkIn, checkOut })
      .then((res) => {
        if (isMounted && res) {
          setData(res);
        }
      })
      .catch((err) => {
        console.warn("[RoomDetailPage] Fetch room error:", err);
        if (isMounted) {
          setData(null);
          setLoadError("Không thể tải thông tin phòng. Vui lòng thử lại.");
        }
      })
      .finally(() => {
        if (isMounted) setIsLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [hotelId, roomId, checkIn, checkOut]);

  // Booking quantity
  const [quantity, setQuantity] = useState<number>(initialRooms);

  // Mandatory Authentication check before booking
  const handleBookingClick = async () => {
    if (!isAuthenticated) {
      toast.info("Vui lòng đăng nhập để tiếp tục đặt phòng.", {
        position: "top-right",
      });
      const redirectUrl = location.pathname + location.search;
      navigate(`/login?redirect=${encodeURIComponent(redirectUrl)}`);
      return;
    }
    if (!data?.hotel || !data?.room) return;

    if (checkIn < todayStr || checkOut <= checkIn) {
      toast.error("Ngày nhận/trả phòng không hợp lệ.", { position: "top-right" });
      return;
    }
    if (data.room.availableRooms <= 0) {
      toast.error("Hạng phòng này đã hết phòng trong khoảng ngày bạn chọn.", { position: "top-right" });
      return;
    }
    if (quantity > data.room.availableRooms) {
      toast.error(`Chỉ còn ${data.room.availableRooms} phòng trống trong khoảng ngày này.`, { position: "top-right" });
      return;
    }

    const maxPerRoom = Math.max(1, data.room.maxAdults ?? data.room.maxGuests ?? 2);
    const maxCapacity = maxPerRoom * quantity;
    if (guests > maxCapacity) {
      const minRoomsNeeded = Math.ceil(guests / maxPerRoom);
      toast.error(
        `Hạng phòng ${data.room.name} tối đa ${maxPerRoom} người lớn/phòng. Với ${guests} khách, vui lòng chọn tối thiểu ${minRoomsNeeded} phòng!`,
        { position: "top-right", autoClose: 4500 },
      );
      return;
    }
    const maxChildrenPerRoom = Math.max(0, data.room.maxChildren ?? 0);
    if (childrenCount > maxChildrenPerRoom * quantity) {
      toast.error(
        `Hạng phòng ${data.room.name} tối đa ${maxChildrenPerRoom} trẻ em/phòng.`,
        { position: "top-right", autoClose: 4500 },
      );
      return;
    }

    try {
      const holdRes = await customerApiMethods.holdRoomTemporarily({
        hotelId: data.hotel.id,
        roomTypeId: data.room.id,
        checkIn,
        checkOut,
        rooms: quantity,
        adults: guests,
      });

      const holdUntil =
        holdRes.holdUntil ??
        holdRes.redisHoldUntil ??
        new Date(Date.now() + 10 * 60 * 1000).toISOString();
      const params = new URLSearchParams({
        hotelId: data.hotel.id,
        roomTypeId: data.room.id,
        checkIn,
        checkOut,
        rooms: String(quantity),
        guests: String(guests),
        adults: String(guests),
        children: String(childrenCount),
      });

      const proceed = (confirmDuplicateBooking = false) =>
        navigate(`/customer/bookingform?${params.toString()}`, {
          state: {
            hotelId: data.hotel.id,
            hotelName: data.hotel.name,
            hotelImageUrl: data.hotel.coverImage,
            roomTypeId: data.room.id,
            roomName: data.room.name,
            roomPricePerNight: data.room.pricePerNight,
            promotionCode: data.room.promotionCode ?? undefined,
            checkIn,
            checkOut,
            rooms: quantity,
            adults: guests,
            children: childrenCount,
            guests,
            holdUntil,
            confirmDuplicateBooking,
          },
        });

      if (holdRes.duplicateBooking && holdRes.duplicateMessage) {
        setDuplicateWarningModal({
          message: holdRes.duplicateMessage,
          onConfirm: () => {
            setDuplicateWarningModal(null);
            proceed(true);
          },
        });
        return;
      }

      proceed(false);
    } catch (err) {
      const message =
        err instanceof Error
          ? err.message
          : "Phòng này vừa được khách hàng khác giữ chỗ. Vui lòng chọn phòng hoặc ngày khác!";
      toast.error(message, { position: "top-right", autoClose: 4500 });
    }
  };

  // Set page document title
  useEffect(() => {
    if (data?.room && data?.hotel) {
      document.title = `${data.room.name} - ${data.hotel.name} | MeGo`;
      window.scrollTo(0, 0);
      trackViewRoom(
        data.hotel.id,
        data.room.id,
        data.room.name,
        data.room.pricePerNight
      );
    }
  }, [data]);

  // Room not found state
  if (isLoading) {
    return (
      <div className="min-h-screen bg-[#F6F8FC] flex items-center justify-center">
        <p className="text-sm text-slate-500">Đang tải thông tin phòng...</p>
      </div>
    );
  }

  if (!data || !data.room) {
    return (
      <div className="min-h-screen bg-[#F6F8FC] flex flex-col items-center justify-center p-6 text-center">
        <div className="w-16 h-16 rounded-3xl bg-amber-50 text-amber-500 flex items-center justify-center mb-4 shadow-sm">
          <ShieldAlert className="w-8 h-8" />
        </div>
        <h1 className="text-2xl font-extrabold text-slate-900 mb-2">
          Không tìm thấy phòng này
        </h1>
        <p className="text-slate-500 text-sm max-w-md mb-6 leading-relaxed">
          {loadError || "Hạng phòng bạn đang tìm kiếm không tồn tại hoặc đã hết phòng trong thời gian đã chọn."}
        </p>
        <Link
          to={`/hotels/${hotelId || ""}`}
          className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-[#1677FF] text-white text-sm font-bold shadow-md shadow-blue-500/20 hover:bg-blue-600 transition-all active:scale-95"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Quay lại trang khách sạn</span>
        </Link>
      </div>
    );
  }

  const { hotel, room } = data;

  return (
    <div className="min-h-screen bg-[#F6F8FC] font-sans pb-28 sm:pb-24">
      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-5 sm:py-6 space-y-6">
        {/* ── 1. Top Header Bar ── */}
        <RoomDetailHeader
          hotelId={hotel.id}
          hotelName={hotel.name}
          roomName={room.name}
          badge={room.badge ?? undefined}
          stars={hotel.stars}
          rating={room.rating || hotel.rating}
          searchQuery={searchParams.toString()}
        />

        {/* ── 2. Two-Column Main Content (58% Left / 42% Right on Desktop) ── */}
        <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)] gap-6 lg:gap-8 items-start">
          {/* ── Cột trái: Thư viện ảnh + Cam kết chất lượng ── */}
          <div className="space-y-4 sm:space-y-5 min-w-0">
            {/* Gallery with 360 badge, counter, thumbs, and lightbox */}
            <RoomGallery
              roomName={room.name}
              imageUrl={room.imageUrl}
              images={room.images || []}
            />

            {/* Quality Guarantee Card */}
            <RoomQualityGuarantee signatureBadge={room.badge ?? undefined} />
          </div>

          {/* ── Cột phải: Chọn ngày/khách + Thông số + Tiện nghi + Chính sách ── */}
          <div className="space-y-4 sm:space-y-5 min-w-0">
            {/* Interactive Date & Occupancy Selector */}
            <div className="bg-white rounded-2xl border border-slate-200/90 p-4 shadow-2xs space-y-3">
              <div className="flex items-center justify-between">
                <h3 className="text-sm font-bold text-slate-900">Chọn ngày &amp; số khách</h3>
                <span className="text-xs font-semibold text-[#1677FF] bg-blue-50 px-2.5 py-0.5 rounded-full">
                  {nightsCount} đêm · Còn {room.availableRooms} phòng
                </span>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-[11px] font-semibold text-slate-500 mb-1">Nhận phòng</label>
                  <input
                    type="date"
                    min={todayStr}
                    value={checkIn}
                    onChange={(e) => handleCheckInChange(e.target.value)}
                    className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-800 focus:border-[#1677FF] focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-slate-500 mb-1">Trả phòng</label>
                  <input
                    type="date"
                    min={checkIn}
                    value={checkOut}
                    onChange={(e) => handleCheckOutChange(e.target.value)}
                    className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-800 focus:border-[#1677FF] focus:outline-none"
                  />
                </div>
              </div>
              <div className="grid grid-cols-3 gap-2 pt-1">
                <div className="rounded-xl border border-slate-200 px-2.5 py-2">
                  <span className="block text-[10px] font-semibold text-slate-500">Người lớn</span>
                  <div className="mt-1 flex items-center justify-between">
                    <button
                      type="button"
                      onClick={() => updateRoomParams({ guests: String(Math.max(1, guests - 1)), adults: String(Math.max(1, guests - 1)) })}
                      disabled={guests <= 1}
                      className="w-6 h-6 rounded-md bg-slate-100 text-slate-700 font-bold text-xs disabled:opacity-40"
                    >
                      -
                    </button>
                    <span className="text-xs font-bold text-slate-900">{guests}</span>
                    <button
                      type="button"
                      onClick={() => updateRoomParams({ guests: String(guests + 1), adults: String(guests + 1) })}
                      className="w-6 h-6 rounded-md bg-slate-100 text-slate-700 font-bold text-xs"
                    >
                      +
                    </button>
                  </div>
                </div>
                <div className="rounded-xl border border-slate-200 px-2.5 py-2">
                  <span className="block text-[10px] font-semibold text-slate-500">Trẻ em</span>
                  <div className="mt-1 flex items-center justify-between">
                    <button
                      type="button"
                      onClick={() => updateRoomParams({ children: String(Math.max(0, childrenCount - 1)) })}
                      disabled={childrenCount <= 0}
                      className="w-6 h-6 rounded-md bg-slate-100 text-slate-700 font-bold text-xs disabled:opacity-40"
                    >
                      -
                    </button>
                    <span className="text-xs font-bold text-slate-900">{childrenCount}</span>
                    <button
                      type="button"
                      onClick={() => updateRoomParams({ children: String(childrenCount + 1) })}
                      className="w-6 h-6 rounded-md bg-slate-100 text-slate-700 font-bold text-xs"
                    >
                      +
                    </button>
                  </div>
                </div>
                <div className="rounded-xl border border-slate-200 px-2.5 py-2">
                  <span className="block text-[10px] font-semibold text-slate-500">Số phòng</span>
                  <div className="mt-1 flex items-center justify-between">
                    <button
                      type="button"
                      onClick={() => {
                        const nextQ = Math.max(1, quantity - 1);
                        setQuantity(nextQ);
                        updateRoomParams({ rooms: String(nextQ) });
                      }}
                      disabled={quantity <= 1}
                      className="w-6 h-6 rounded-md bg-slate-100 text-slate-700 font-bold text-xs disabled:opacity-40"
                    >
                      -
                    </button>
                    <span className="text-xs font-bold text-slate-900">{quantity}</span>
                    <button
                      type="button"
                      onClick={() => {
                        const nextQ = Math.min(Math.max(1, room.availableRooms), quantity + 1);
                        setQuantity(nextQ);
                        updateRoomParams({ rooms: String(nextQ) });
                      }}
                      disabled={quantity >= room.availableRooms}
                      className="w-6 h-6 rounded-md bg-slate-100 text-slate-700 font-bold text-xs disabled:opacity-40"
                    >
                      +
                    </button>
                  </div>
                </div>
              </div>
              {room.availableRooms <= 0 && (
                <p className="text-xs font-semibold text-red-600 bg-red-50 border border-red-200 rounded-xl px-3 py-2">
                  Hết phòng trống trong khoảng ngày bạn chọn. Vui lòng đổi ngày nhận/trả phòng.
                </p>
              )}
              {room.availableRooms > 0 && guests > Math.max(1, room.maxAdults ?? room.maxGuests ?? 2) * quantity && (
                <p className="text-xs font-semibold text-red-600 bg-red-50 border border-red-200 rounded-xl px-3 py-2">
                  Vượt sức chứa tối đa ({Math.max(1, room.maxAdults ?? room.maxGuests ?? 2)} người lớn/phòng). Cần tối thiểu {Math.ceil(guests / Math.max(1, room.maxAdults ?? room.maxGuests ?? 2))} phòng cho {guests} người lớn.
                </p>
              )}
              {room.availableRooms > 0 && childrenCount > Math.max(0, room.maxChildren ?? 0) * quantity && (
                <p className="text-xs font-semibold text-red-600 bg-red-50 border border-red-200 rounded-xl px-3 py-2">
                  Vượt sức chứa trẻ em ({Math.max(0, room.maxChildren ?? 0)} trẻ em/phòng).
                </p>
              )}
            </div>

            {/* 4 Room Specifications (2x2 Grid) */}
            <RoomSpecifications
              areaM2={room.areaM2}
              view={room.view}
              bedType={room.bedType}
              maxGuests={room.maxAdults ?? room.maxGuests}
              maxChildren={room.maxChildren}
            />

            {/* Luxury Amenities by Sub-groups */}
            {room.amenityGroups?.length ? (
              <RoomAmenities groups={room.amenityGroups} />
            ) : null}

            {/* Policies and Exclusive Perks */}
            <RoomPolicies
              perks={room.perks || []}
              breakfastIncluded={room.breakfastIncluded}
              freeCancellation={room.freeCancellation}
            />
          </div>
        </div>
      </main>

      {/* ── 3. Fixed Bottom Booking Bar ── */}
      <RoomBookingBar
        originalPrice={room.originalPrice}
        pricePerNight={room.pricePerNight}
        promotionCode={room.promotionCode}
        promotionType={room.promotionType}
        promotionValue={room.promotionValue}
        availableRooms={room.availableRooms}
        maxGuests={room.maxAdults ?? room.maxGuests}
        guests={guests}
        nightsCount={nightsCount}
        quantity={quantity}
        onQuantityChange={setQuantity}
        onBookNow={handleBookingClick}
      />

      {duplicateWarningModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          onClick={() => setDuplicateWarningModal(null)}
        >
          <div
            className="w-full max-w-md rounded-2xl bg-white p-6 shadow-2xl space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-base font-bold text-amber-700">
              Cảnh báo trùng đơn đặt phòng
            </h3>
            <p className="text-xs leading-relaxed text-slate-700">
              {duplicateWarningModal.message}
            </p>
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setDuplicateWarningModal(null)}
                className="rounded-lg border border-slate-200 px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Hủy
              </button>
              <button
                type="button"
                onClick={duplicateWarningModal.onConfirm}
                className="rounded-lg bg-[#1677FF] px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
              >
                Xác nhận
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default RoomDetailPage;