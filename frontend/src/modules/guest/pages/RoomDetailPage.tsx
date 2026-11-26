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
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { isAuthenticated } = useAppSelector((state) => state.auth);

  // Search parameters for dates and occupancy
  const today = new Date();
  const formatIsoDate = (d: Date) => d.toISOString().split("T")[0];

  const defaultCheckInDate = new Date();
  defaultCheckInDate.setDate(today.getDate() + 2);
  const defaultCheckOutDate = new Date();
  defaultCheckOutDate.setDate(defaultCheckInDate.getDate() + 1);

  const checkIn = searchParams.get("checkIn") || formatIsoDate(defaultCheckInDate);
  const checkOut = searchParams.get("checkOut") || formatIsoDate(defaultCheckOutDate);
  const guests = parseInt(searchParams.get("guests") || "2", 10) || 2;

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
  const [quantity, setQuantity] = useState<number>(1);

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

    try {
      await customerApiMethods.holdRoomTemporarily({
        hotelId: data.hotel.id,
        roomTypeId: data.room.id,
        checkIn,
        checkOut,
        rooms: quantity,
        adults: guests,
      });

      const holdUntil = new Date(Date.now() + 10 * 60 * 1000).toISOString();
      const params = new URLSearchParams({
        hotelId: data.hotel.id,
        roomTypeId: data.room.id,
        checkIn,
        checkOut,
        rooms: String(quantity),
        guests: String(guests),
      });

      navigate(`/customer/bookingform?${params.toString()}`, {
        state: {
          hotelId: data.hotel.id,
          hotelName: data.hotel.name,
          hotelImageUrl: data.hotel.coverImage,
          roomTypeId: data.room.id,
          roomName: data.room.name,
          roomPricePerNight: data.room.pricePerNight,
          checkIn,
          checkOut,
          rooms: quantity,
          guests,
          holdUntil,
        },
      });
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

          {/* ── Cột phải: Thông số + Tiện nghi + Chính sách ── */}
          <div className="space-y-4 sm:space-y-5 min-w-0">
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
        quantity={quantity}
        onQuantityChange={setQuantity}
        onBookNow={handleBookingClick}
      />
    </div>
  );
};

export default RoomDetailPage;