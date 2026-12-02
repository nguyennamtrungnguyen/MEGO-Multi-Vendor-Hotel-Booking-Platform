import { useState, useMemo, useEffect } from "react";
import { useParams, Link, useSearchParams, useNavigate, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { useAppSelector } from "../../../stores/store";
import { ArrowLeft, ShieldAlert } from "../../../components/common/Icons";
import {
  HotelBreadcrumb,
  HotelHeaderInfo,
  HotelGallery,
  HotelOverview,
  HotelAmenities,
  RoomList,
  BookingSummaryCard,
  HotelReviews,
  HotelPolicies,
  HotelLocation,
} from "../components/detailhotel";
import { HotelsService } from "../../../services/hotels.service";
import { trackViewHotel } from "../../../services/trackingService";
import type { HotelItem, HotelRoom } from "../../../types/accommodation";
import { customerApiMethods } from "../../customer/services/customerApi";
import type { WishlistHotel } from "../../customer/types/customer.types";

export const HotelDetailPage = () => {
  const { id } = useParams<{ id: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { isAuthenticated } = useAppSelector((state) => state.auth);
  const [duplicateWarningModal, setDuplicateWarningModal] = useState<{
    message: string;
    onConfirm: () => void;
  } | null>(null);

  // 1. State for Dates & Guests
  const today = new Date();
  const formatIsoDate = (d: Date) => {
    const year = d.getFullYear();
    const month = String(d.getMonth() + 1).padStart(2, "0");
    const day = String(d.getDate()).padStart(2, "0");
    return `${year}-${month}-${day}`;
  };

  const defaultCheckInDate = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  const defaultCheckOutDate = new Date(today.getFullYear(), today.getMonth(), today.getDate() + 1);

  const checkIn = searchParams.get("checkIn") || formatIsoDate(defaultCheckInDate);
  const checkOut = searchParams.get("checkOut") || formatIsoDate(defaultCheckOutDate);
  const guests = parseInt(searchParams.get("guests") || "2", 10) || 2;

  // 2. Get Hotel Data
  const [hotel, setHotel] = useState<HotelItem | null>(null);
  const [isHotelLoading, setIsHotelLoading] = useState(true);
  const [hotelLoadError, setHotelLoadError] = useState("");

  useEffect(() => {
    if (!id) {
      setIsHotelLoading(false);
      return;
    }
    let isMounted = true;
    setIsHotelLoading(true);
    setHotelLoadError("");
    HotelsService.fetchHotelById(id, { checkIn, checkOut })
      .then((data) => {
        if (isMounted && data) {
          setHotel(data);
        }
      })
      .catch((err) => {
        console.warn("[HotelDetailPage] Fetch hotel error:", err);
        if (isMounted) {
          setHotel(null);
          setHotelLoadError("Không thể tải thông tin khách sạn. Vui lòng thử lại.");
        }
      })
      .finally(() => {
        if (isMounted) setIsHotelLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [id, checkIn, checkOut]);

  // Calculate nights
  const nightsCount = useMemo(() => {
    try {
      const start = new Date(checkIn);
      const end = new Date(checkOut);
      const diffTime = end.getTime() - start.getTime();
      const diffDays = Math.ceil(diffTime / (1000 * 60 * 60 * 24));
      return diffDays > 0 ? diffDays : 1;
    } catch {
      return 1;
    }
  }, [checkIn, checkOut]);

  // 3. User interaction state
  const [isFavorite, setIsFavorite] = useState(false);
  const [activeNavTab, setActiveNavTab] = useState<string>("overview");
  const [selectedRooms, setSelectedRooms] = useState<
    Array<{ room: HotelRoom; quantity: number }>
  >([]);
  const [activeRoomId, setActiveRoomId] = useState<string | null>(null);
  const selectedRoom =
    selectedRooms.find(({ room }) => room.id === activeRoomId)?.room ?? null;
  const selectedQuantity =
    selectedRooms.find(({ room }) => room.id === activeRoomId)?.quantity ?? 0;
  const selectedQuantities = Object.fromEntries(
    selectedRooms.map(({ room, quantity }) => [room.id, quantity]),
  );
  const rooms = selectedRooms.reduce((total, selection) => total + selection.quantity, 0);

  // Title & Scroll to top
  useEffect(() => {
    if (hotel) {
      document.title = `${hotel.name} - Đặt phòng giá tốt | MeGo`;
      window.scrollTo(0, 0);
      trackViewHotel(hotel.id, hotel.name, hotel.city);
    }
  }, [hotel]);

  useEffect(() => {
    if (!hotel) return;
    if (!isAuthenticated) {
      setIsFavorite(false);
      return;
    }

    void customerApiMethods
      .getWishlist()
      .then((wishlist) => {
        setIsFavorite(wishlist.some((item) => item.hotelId === hotel.id));
      })
      .catch(() => {
        setIsFavorite(false);
      });
  }, [hotel, isAuthenticated]);

  const handleToggleFavorite = async () => {
    if (!hotel) return;
    if (!isAuthenticated) {
      toast.info("Vui lòng đăng nhập để lưu khách sạn yêu thích.", {
        position: "top-right",
      });
      const redirectUrl = location.pathname + location.search;
      navigate(`/login?redirect=${encodeURIComponent(redirectUrl)}`);
      return;
    }

    const wishlist = await customerApiMethods.getWishlist();
    const existing = wishlist.find((item) => item.hotelId === hotel.id);
    if (existing) {
      await customerApiMethods.removeWishlist(existing.id);
      setIsFavorite(false);
      toast.info("Đã bỏ khách sạn khỏi danh sách yêu thích.");
      return;
    }
    const wishlistHotel: WishlistHotel = {
      id: hotel.id,
      hotelId: hotel.id,
      name: hotel.name,
      location: `${hotel.district}, ${hotel.city}`,
      stars: hotel.stars,
      rating: hotel.rating,
      priceFrom: hotel.pricePerNight,
      imageUrl: hotel.coverImage,
      addedAt: new Date().toISOString(),
    };
    await customerApiMethods.addWishlist(wishlistHotel);
    setIsFavorite(true);
    toast.success("Đã thêm khách sạn vào danh sách yêu thích.");
  };

  // Helper to update dates in URL
  const updateDates = (newCheckIn: string, newCheckOut: string) => {
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set("checkIn", newCheckIn);
    nextParams.set("checkOut", newCheckOut);
    setSearchParams(nextParams, { replace: true, preventScrollReset: true });
  };

  const handleCheckInChange = (newIn: string) => {
    if (newIn >= checkOut) {
      const nextDay = new Date(newIn);
      nextDay.setDate(nextDay.getDate() + 1);
      updateDates(newIn, formatIsoDate(nextDay));
    } else {
      updateDates(newIn, checkOut);
    }
  };

  const handleCheckOutChange = (newOut: string) => {
    if (newOut > checkIn) {
      updateDates(checkIn, newOut);
    }
  };

  const handleGuestsChange = (val: number) => {
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set("guests", val.toString());
    setSearchParams(nextParams, { replace: true, preventScrollReset: true });
  };

  const handleRoomsChange = (val: number) => {
    if (selectedRoom) {
      handleSelectRoom(selectedRoom, val);
      return;
    }

    const nextParams = new URLSearchParams(searchParams);
    nextParams.set("rooms", Math.max(0, val).toString());
    setSearchParams(nextParams, { replace: true, preventScrollReset: true });
  };

  // Scroll to section helpers
  const scrollToSection = (idStr: string) => {
    setActiveNavTab(idStr);
    const el = document.getElementById(idStr);
    if (el) {
      const yOffset = -180;
      const y = el.getBoundingClientRect().top + window.pageYOffset + yOffset;
      window.scrollTo({ top: y, behavior: "smooth" });
    }
  };

  const redirectToLogin = (message: string) => {
    toast.info(message, { position: "top-right" });
    const redirectUrl = location.pathname + location.search;
    navigate(`/login?redirect=${encodeURIComponent(redirectUrl)}`);
  };

  const handleChooseRoom = () => {
    if (!isAuthenticated) {
      redirectToLogin("Vui lòng đăng nhập để chọn phòng.");
      return;
    }

    scrollToSection("rooms-section");
  };

  // Chuyển thông tin khách sạn/phòng đã chọn sang form checkout.
  const handleSelectRoom = (room: HotelRoom, quantity: number) => {
    if (!isAuthenticated) {
      redirectToLogin("Vui lòng đăng nhập để chọn phòng.");
      return;
    }

    const maxRooms = Math.max(0, room.availableRooms);
    const nextQuantity = Math.min(maxRooms, Math.max(0, quantity));
    const remaining = selectedRooms.filter(
      (selection) => selection.room.id !== room.id,
    );
    const nextSelectedRooms =
      nextQuantity > 0 ? [...remaining, { room, quantity: nextQuantity }] : remaining;
    setSelectedRooms(nextSelectedRooms);
    setActiveRoomId((activeId) =>
      nextQuantity > 0
        ? room.id
        : activeId === room.id
          ? remaining[remaining.length - 1]?.room.id ?? null
          : activeId,
    );
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set(
      "rooms",
      nextSelectedRooms
        .reduce((total, selection) => total + selection.quantity, 0)
        .toString(),
    );
    setSearchParams(nextParams, { replace: true, preventScrollReset: true });
  };

  const handleOpenBooking = async (room: HotelRoom, quantity: number) => {
    if (!hotel) return;

    if (!isAuthenticated) {
      redirectToLogin("Vui lòng đăng nhập để tiếp tục đặt phòng.");
      return;
    }

    const maxPerRoom = Math.max(1, room.maxAdults ?? room.maxGuests ?? 2);
    const maxCapacity = maxPerRoom * quantity;
    if (guests > maxCapacity) {
      const minRoomsNeeded = Math.ceil(guests / maxPerRoom);
      toast.error(
        `Hạng phòng ${room.name} tối đa ${maxPerRoom} người lớn/phòng. Với ${guests} khách, vui lòng chọn tối thiểu ${minRoomsNeeded} phòng hoặc giảm số khách!`,
        { position: "top-right", autoClose: 4500 },
      );
      scrollToSection("rooms-section");
      return;
    }

    try {
      const holdRes = await customerApiMethods.holdRoomTemporarily({
        hotelId: hotel.id,
        roomTypeId: room.id,
        checkIn,
        checkOut,
        rooms: quantity,
        adults: guests,
      });

      const holdUntil =
        holdRes.holdUntil ??
        holdRes.redisHoldUntil ??
        new Date(Date.now() + 10 * 60 * 1000).toISOString();
      const proceed = (confirmDuplicateBooking = false) =>
        navigate("/customer/bookingform", {
          state: {
            hotelId: hotel.id,
            hotelName: hotel.name,
            hotelImageUrl: hotel.coverImage,
            roomTypeId: room.id,
            roomName: room.name,
            roomPricePerNight: room.pricePerNight,
            promotionCode: room.promotionCode ?? undefined,
            checkIn,
            checkOut,
            rooms: quantity,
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

  const handleBookSelectedRooms = async () => {
    if (!hotel || selectedRooms.length === 0) return;
    if (selectedRooms.length === 1) {
      await handleOpenBooking(selectedRooms[0].room, selectedRooms[0].quantity);
      return;
    }
    if (!isAuthenticated) {
      redirectToLogin("Vui lòng đăng nhập để tiếp tục đặt phòng.");
      return;
    }

    const totalCapacity = selectedRooms.reduce(
      (sum, item) =>
        sum +
        Math.max(1, item.room.maxAdults ?? item.room.maxGuests ?? 2) *
          item.quantity,
      0,
    );
    if (guests > totalCapacity) {
      toast.error(
        `Tổng sức chứa các phòng đã chọn là ${totalCapacity} người lớn, chưa đủ cho ${guests} người lớn.`,
        { position: "top-right", autoClose: 4500 },
      );
      scrollToSection("rooms-section");
      return;
    }

    let remainingAdults = guests;
    const allocations = selectedRooms.map((item) => {
      const cap =
        Math.max(1, item.room.maxAdults ?? item.room.maxGuests ?? 2) *
        item.quantity;
      const assigned = Math.max(1, Math.min(remainingAdults, cap));
      remainingAdults = Math.max(0, remainingAdults - assigned);
      return { ...item, adults: assigned };
    });

    try {
      const holdResults = await Promise.all(
        allocations.map((item) =>
          customerApiMethods.holdRoomTemporarily({
            hotelId: hotel.id,
            roomTypeId: item.room.id,
            checkIn,
            checkOut,
            rooms: item.quantity,
            adults: item.adults,
          }),
        ),
      );

      const holdUntil = new Date(Date.now() + 10 * 60 * 1000).toISOString();
      const [primary, ...rest] = allocations;
      const dupResult = holdResults.find((r) => r.duplicateBooking && r.duplicateMessage);
      const proceed = (confirmDuplicateBooking = false) =>
        navigate("/customer/bookingform", {
          state: {
            hotelId: hotel.id,
            hotelName: hotel.name,
            hotelImageUrl: hotel.coverImage,
            roomTypeId: primary.room.id,
            roomName: primary.room.name,
            roomPricePerNight: primary.room.pricePerNight,
            promotionCode: primary.room.promotionCode ?? undefined,
            checkIn,
            checkOut,
            rooms: primary.quantity,
            adults: primary.adults,
            guests: primary.adults,
            holdUntil,
            confirmDuplicateBooking,
            extraRooms: rest.map((item) => ({
              roomTypeId: item.room.id,
              roomName: item.room.name,
              roomPricePerNight: item.room.pricePerNight,
              rooms: item.quantity,
              adults: item.adults,
              promotionCode: item.room.promotionCode ?? undefined,
            })),
          },
        });

      if (dupResult?.duplicateMessage) {
        setDuplicateWarningModal({
          message: dupResult.duplicateMessage,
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
          : "Phòng vừa được khách hàng khác giữ chỗ. Vui lòng chọn phòng hoặc ngày khác!";
      toast.error(message, { position: "top-right", autoClose: 4500 });
    }
  };

  // 4. Hotel Not Found State
  if (!hotel && isHotelLoading) {
    return (
      <div className="min-h-screen bg-[#F8FAFC] flex items-center justify-center">
        <p className="text-sm text-slate-500">Đang tải thông tin khách sạn...</p>
      </div>
    );
  }

  if (!hotel) {
    return (
      <div className="min-h-screen bg-[#F8FAFC] flex flex-col items-center justify-center p-6 text-center">
        <div className="w-16 h-16 rounded-3xl bg-amber-50 text-amber-500 flex items-center justify-center mb-4 shadow-sm">
          <ShieldAlert className="w-8 h-8" />
        </div>
        <h1 className="text-2xl font-extrabold text-slate-900 mb-2">
          Không tìm thấy khách sạn
        </h1>
        <p className="text-slate-500 text-sm max-w-md mb-6 leading-relaxed">
          {hotelLoadError || "Khách sạn bạn đang tìm kiếm không tồn tại hoặc đã ngừng phục vụ trên hệ thống MeGo."}
        </p>
        <Link
          to="/hotels"
          className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-[#1677FF] text-white text-sm font-bold shadow-md shadow-blue-500/20 hover:bg-blue-600 transition-all active:scale-95"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Quay lại danh sách khách sạn</span>
        </Link>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#F8FAFC] font-sans pb-24 lg:pb-16">
      {/* ── 1. Top Breadcrumbs Bar with Action Buttons ── */}
      <HotelBreadcrumb
        hotelName={hotel.name}
        city={hotel.city}
        isFavorite={isFavorite}
        onToggleFavorite={() => void handleToggleFavorite()}
      />

      {/* ── 2. Main Page Container (Max 1440px) ── */}
      <main className="max-w-[1440px] mx-auto px-4 sm:px-6 lg:px-8 pt-5">
        {/* Hotel Header Info Title, Stars, Address & Review Rating */}
        <HotelHeaderInfo
          hotel={hotel}
          onScrollToLocation={() => scrollToSection("location-section")}
          onScrollToReviews={() => scrollToSection("reviews-section")}
        />

        {/* 5-Photo Gallery Grid + Fullscreen Lightbox */}
        <HotelGallery
          hotelName={hotel.name}
          coverImage={hotel.coverImage}
          images={hotel.images || []}
          discountPercent={hotel.discountPercent}
        />

        {/* Sticky Secondary Navigation Bar */}
        <div className="sticky top-[74px] z-20 bg-white/95 backdrop-blur-md rounded-2xl border border-slate-200/80 p-1 mb-6 shadow-xs flex items-center gap-1 overflow-x-auto whitespace-nowrap">
          <button
            type="button"
            onClick={() => scrollToSection("overview-section")}
            className={`px-4 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all ${
              activeNavTab === "overview-section"
                ? "bg-[#1677FF] text-white shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            Tổng quan
          </button>
          <button
            type="button"
            onClick={() => scrollToSection("amenities-section")}
            className={`px-4 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all ${
              activeNavTab === "amenities-section"
                ? "bg-[#1677FF] text-white shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            Tiện nghi
          </button>
          <button
            type="button"
            onClick={() => scrollToSection("rooms-section")}
            className={`px-4 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all ${
              activeNavTab === "rooms-section"
                ? "bg-[#1677FF] text-white shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            Chọn phòng ({hotel.rooms?.length || 0})
          </button>
          <button
            type="button"
            onClick={() => scrollToSection("policies-section")}
            className={`px-4 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all ${
              activeNavTab === "policies-section"
                ? "bg-[#1677FF] text-white shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            Chính sách
          </button>
          <button
            type="button"
            onClick={() => scrollToSection("reviews-section")}
            className={`px-4 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all ${
              activeNavTab === "reviews-section"
                ? "bg-[#1677FF] text-white shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            Đánh giá ({hotel.reviewCount})
          </button>
          <button
            type="button"
            onClick={() => scrollToSection("location-section")}
            className={`px-4 py-2 rounded-xl text-xs sm:text-sm font-bold transition-all ${
              activeNavTab === "location-section"
                ? "bg-[#1677FF] text-white shadow-xs"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            Vị trí
          </button>
        </div>

        {/* ── 3. Two-Column Main Content Layout ── */}
        <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,2fr)_minmax(320px,0.9fr)] gap-6 lg:gap-8 items-start">
          {/* ── Left Column (~68%): Detailed Sections ── */}
          <div className="space-y-8 min-w-0">
            {/* Overview Section */}
            <div id="overview-section">
              <HotelOverview
                description={hotel.description}
                hotelName={hotel.name}
                city={hotel.city}
              />
            </div>

            {/* Amenities Section */}
            <div id="amenities-section">
              <HotelAmenities amenities={hotel.amenities || []} />
            </div>

            {/* Room List & Room Selection */}
            <RoomList
              hotelId={hotel.id}
              rooms={hotel.rooms || []}
              nightsCount={nightsCount}
              checkInDate={checkIn}
              guests={guests}
              selectedRoomId={activeRoomId ?? undefined}
              selectedQuantities={selectedQuantities}
              onSelectRoom={handleSelectRoom}
            />

            {/* Hotel Policies Section */}
            <div id="policies-section">
              <HotelPolicies
                checkInTime={hotel.policies?.checkInTime || "14:00"}
                checkOutTime={hotel.policies?.checkOutTime || "12:00"}
                payAtHotel={Boolean(hotel.policies?.payAtHotel)}
                freeCancellation={Boolean(hotel.policies?.freeCancellation)}
              />
            </div>

            {/* Customer Reviews Section */}
            <HotelReviews hotelId={hotel.id} />

            {/* Location & Map Section */}
            <HotelLocation
              hotelName={hotel.name}
              address={hotel.address}
              city={hotel.city}
              district={hotel.district}
              location={hotel.location}
            />
          </div>

          {/* ── Right Column (~32%): Sticky Booking Summary Card ── */}
          <div className="hidden lg:block sticky top-[134px]">
            <BookingSummaryCard
              startingPrice={selectedRoom?.pricePerNight ?? hotel.pricePerNight}
              selectedRoom={selectedRoom}
              selectedRooms={selectedRooms}
              selectedQuantity={selectedQuantity}
              originalPrice={selectedRoom ? selectedRoom.originalPrice ?? undefined : hotel.originalPrice}
              discountPercent={
                selectedRoom?.originalPrice && selectedRoom.originalPrice > selectedRoom.pricePerNight
                  ? Math.round((1 - selectedRoom.pricePerNight / selectedRoom.originalPrice) * 100)
                  : selectedRoom
                    ? selectedRoom.discountPercent ?? undefined
                    : hotel.discountPercent
              }
              promotionCode={
                selectedRoom?.promotionCode ??
                selectedRooms[selectedRooms.length - 1]?.room.promotionCode
              }
              promotionType={
                selectedRoom?.promotionType ??
                selectedRooms[selectedRooms.length - 1]?.room.promotionType
              }
              promotionValue={
                selectedRoom?.promotionValue ??
                selectedRooms[selectedRooms.length - 1]?.room.promotionValue
              }
              checkIn={checkIn}
              checkOut={checkOut}
              guests={guests}
              rooms={rooms}
              nightsCount={nightsCount}
              onCheckInChange={handleCheckInChange}
              onCheckOutChange={handleCheckOutChange}
              onGuestsChange={handleGuestsChange}
              onRoomsChange={handleRoomsChange}
              onScrollToRooms={handleChooseRoom}
              onBookNow={handleOpenBooking}
              onBookSelectedRooms={handleBookSelectedRooms}
            />
          </div>
        </div>
      </main>

      {/* ── 4. Mobile Fixed Bottom Sticky Action Bar (< lg) ── */}
      <div className="lg:hidden fixed bottom-0 left-0 right-0 z-40 bg-white/95 backdrop-blur-md border-t border-slate-200 px-4 py-3 flex items-center justify-between shadow-2xl">
        <div>
          <span className="text-[11px] text-slate-400 block font-medium">Giá mỗi đêm từ</span>
          {selectedRoom || selectedRooms.length > 0 ? (
            (() => {
              const activeRoom = selectedRoom ?? selectedRooms[selectedRooms.length - 1]?.room;
              const activePrice = activeRoom?.pricePerNight ?? 0;
              const mobileDiscount = activeRoom?.promotionValue != null
                ? activeRoom.promotionType === "PERCENT"
                  ? Math.round((activePrice * activeRoom.promotionValue) / 100)
                  : Math.min(activeRoom.promotionValue, activePrice)
                : 0;
              const mobileFinalPrice = Math.max(0, activePrice - mobileDiscount);
              return (
                <>
                  <div className="flex items-baseline gap-1">
                    {mobileDiscount > 0 && (
                      <span className="text-xs text-slate-400 line-through mr-1">
                        {activePrice.toLocaleString("vi-VN")}₫
                      </span>
                    )}
                    <span className="text-xl font-extrabold text-[#1677FF]">
                      {mobileFinalPrice.toLocaleString("vi-VN")}₫
                    </span>
                    <span className="text-[11px] text-slate-500">/ đêm</span>
                  </div>
                  <span className="block max-w-48 truncate text-[10px] font-medium text-slate-500">
                    {selectedRoom
                      ? `${selectedRoom.name} · ${selectedQuantity} phòng`
                      : selectedRooms.length > 1
                        ? `${selectedRooms.length} loại phòng · ${selectedRooms.reduce((count, item) => count + item.quantity, 0)} phòng`
                        : `${selectedRooms[0]?.room.name ?? "Phòng"} · ${selectedRooms[0]?.quantity ?? 0} phòng`}
                  </span>
                </>
              );
            })()
          ) : (
            <div className="text-xs font-semibold text-slate-500">Chọn phòng để xem giá</div>
          )}
        </div>

        <button
          type="button"
          onClick={() =>
            selectedRoom
              ? handleOpenBooking(selectedRoom, selectedQuantity)
              : handleChooseRoom()
          }
          className="px-6 py-2.5 rounded-xl bg-[#1677FF] hover:bg-blue-600 active:scale-95 text-white font-bold text-xs sm:text-sm shadow-md shadow-blue-500/20 transition-all text-center"
        >
          {selectedRoom ? "Đặt ngay" : "Chọn phòng ngay"}
        </button>
      </div>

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

export default HotelDetailPage;
