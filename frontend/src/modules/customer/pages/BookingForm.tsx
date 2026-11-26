import { useEffect, useMemo, useState, type ReactNode } from "react";
import {  Link, useLocation, useNavigate, useSearchParams,} from "react-router-dom";
import { CircularProgress, TextField } from "@mui/material";
import CheckIcon from "@mui/icons-material/Check";
import LocalOfferOutlinedIcon from "@mui/icons-material/LocalOfferOutlined";
import Switch from "@mui/material/Switch";
import { customerApiMethods, getPricingConfig, getRoomSelection, saveBookingSelection,} from "../services/customerApi";
import { createBankTransferBooking, validatePromo } from "../services/paymentFlowApi";
import type { BookingQuote, BookingSelection, CustomerProfile, PromoCode, RoomSelection,} from "../types/customer.types";
import { formatVnd } from "../utils/formatters";
import BookingSummary from "../components/BookingSummary";
import BookingHoldTimer from "../components/BookingHoldTimer";
import { useBookingHold } from "../components/useBookingHold";

type LocationState = Partial<BookingSelection> & {
  roomId?: string;
  guests?: number;
  hotelName?: string;
  hotelAddress?: string;
  hotelImageUrl?: string;
  roomName?: string;
  roomPricePerNight?: number;
  promotionCode?: string;
  extraRooms?: Array<{
    roomTypeId: string;
    roomName: string;
    roomPricePerNight: number;
    rooms: number;
    adults: number;
    promotionCode?: string;
  }>;
};
const today = new Date().toISOString().slice(0, 10);
const EMPTY_LOCATION_STATE: LocationState = {};

export default function BookingForm() {
  const location = useLocation();
  const navigate = useNavigate();
  const [query] = useSearchParams();
  const state = (location.state ?? EMPTY_LOCATION_STATE) as LocationState;
  const routeSelection = useMemo<BookingSelection>(
    () => ({
      hotelId: String(state.hotelId ?? query.get("hotelId") ?? ""),
      roomTypeId: String(
        state.roomTypeId ??
          state.roomId ??
          query.get("roomTypeId") ??
          query.get("roomId") ??
          "",
      ),
      checkIn: String(state.checkIn ?? query.get("checkIn") ?? ""),
      checkOut: String(state.checkOut ?? query.get("checkOut") ?? ""),
      rooms: Number(state.rooms ?? query.get("rooms") ?? 1),
      adults: Number(
        state.adults ??
          state.guests ??
          query.get("adults") ??
          query.get("guests") ??
          2,
      ),
      children: Number(state.children ?? query.get("children") ?? 0),
    }),
    [state, query],
  );
  const [storedDraft, setStoredDraft] = useState<BookingSelection | null>(null);
  const routeHasSelection = Boolean(
    routeSelection.hotelId &&
    routeSelection.roomTypeId &&
    routeSelection.checkIn &&
    routeSelection.checkOut,
  );
  useEffect(() => {
    if (routeHasSelection) return;
    let active = true;
    void customerApiMethods
      .getData()
      .then((data) => {
        const draft = data.bookingDraft;
        if (
          active &&
          draft?.hotelId &&
          draft.roomTypeId &&
          draft.checkIn &&
          draft.checkOut
        )
          setStoredDraft(draft);
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, [
    routeHasSelection,
    routeSelection.hotelId,
    routeSelection.roomTypeId,
    routeSelection.checkIn,
    routeSelection.checkOut,
  ]);
  const selection = useMemo(
    () =>
      routeHasSelection ? routeSelection : (storedDraft ?? routeSelection),
    [routeHasSelection, routeSelection, storedDraft],
  );
  const [room, setRoom] = useState<RoomSelection | null>(null);
  const [profile, setProfile] = useState<CustomerProfile | null>(null);
  const [taxRate, setTaxRate] = useState(0.1);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [formError, setFormError] = useState("");
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [citizenId, setCitizenId] = useState("");
  const [accompanyingGuest, setAccompanyingGuest] = useState("");
  const [accompanyingPhone, setAccompanyingPhone] = useState("");
  const [accompanyingCitizenId, setAccompanyingCitizenId] = useState("");
  const [specialRequest, setSpecialRequest] = useState("");
  const [promo, setPromo] = useState("");
  const [quote, setQuote] = useState<BookingQuote | null>(null);
  const [appliedPromoCode, setAppliedPromoCode] = useState("");
  const [agreed, setAgreed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [guestType, setGuestType] = useState<"myself" | "other">("myself");
  const [clubMember, setClubMember] = useState(false);
  const [availablePoints, setAvailablePoints] = useState(0);
  const [availablePromos, setAvailablePromos] = useState<PromoCode[]>([]);
  const [selectedRequests, setSelectedRequests] = useState<string[]>([]);
  const [holdUntil, setHoldUntil] = useState<string | null>(null);
  const { remainingSeconds } = useBookingHold(holdUntil);
  const invalidSelection =
    !selection.hotelId ||
    !selection.roomTypeId ||
    !selection.checkIn ||
    !selection.checkOut ||
    !Number.isFinite(Date.parse(selection.checkIn)) ||
    !Number.isFinite(Date.parse(selection.checkOut)) ||
    Date.parse(selection.checkIn) < Date.parse(today) ||
    Date.parse(selection.checkIn) >= Date.parse(selection.checkOut) ||
    selection.rooms < 1 ||
    selection.adults < 1;
  useEffect(() => {
    let active = true;
    if (invalidSelection)
      return () => {
        active = false;
      };
    void Promise.all([
      getRoomSelection(selection),
      customerApiMethods.getProfile(),
      getPricingConfig(),
    ])
      .then(async ([selected, customer, pricing]) => {
        if (!active) return;
        if (!selected) {
          setError("Không tìm thấy loại phòng bạn đã chọn.");
          return;
        }
        setRoom(selected);
        const defaultPromo = selected.promotionCode?.trim().toUpperCase() || (state.promotionCode ? String(state.promotionCode).trim().toUpperCase() : "");
        setPromo(defaultPromo);
        setQuote(null);
        setAppliedPromoCode("");
        setProfile(customer);
        setName(customer.fullName);
        setEmail(customer.email);
        setPhone(customer.phone);
        setTaxRate(pricing.taxRate);
        const customerData = await customerApiMethods.getData().catch(() => null);
        let nextHoldUntil = selection.holdUntil ?? null;
        if (!nextHoldUntil || !Number.isFinite(Date.parse(nextHoldUntil)) || Date.parse(nextHoldUntil) <= Date.now()) {
          const holdRes = await customerApiMethods.holdRoomTemporarily({
            hotelId: selected.hotelId,
            roomTypeId: selected.roomTypeId,
            checkIn: selection.checkIn,
            checkOut: selection.checkOut,
            rooms: selection.rooms,
            adults: selection.adults,
          });
          nextHoldUntil = holdRes.holdUntil ?? holdRes.redisHoldUntil ?? null;
        }
        setHoldUntil(nextHoldUntil);
        setAvailablePoints(customerData?.loyalty?.points ?? 0);
        setAvailablePromos(
          (customerData?.promoCodes ?? []).filter(
            (item) =>
              item.usesLeft > 0 && Date.parse(item.expiresAt) >= Date.now(),
          ),
        );
        if (nextHoldUntil) {
          await saveBookingSelection({ ...selection, holdUntil: nextHoldUntil ?? undefined });
        }
        const roomPromotionCode = defaultPromo;
        try {
          const initialQuote = await customerApiMethods.quoteBooking({
            ...selection,
            promoCode: roomPromotionCode || "",
            useMeGoPoints: false,
          });
          if (!active) return;
          setQuote(initialQuote);
          if (roomPromotionCode) {
            setAppliedPromoCode(roomPromotionCode);
          }
        } catch (reason) {
          if (!active) return;
          if (roomPromotionCode) {
            setFormError(
              reason instanceof Error
                ? reason.message
                : "Không thể áp dụng ưu đãi của hạng phòng.",
            );
          }
        }
        await saveBookingSelection({ ...selection, holdUntil: nextHoldUntil ?? undefined });
      })
      .catch(() => {
        if (active)
          setError("Không thể tải thông tin đặt phòng. Vui lòng thử lại.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [selection, invalidSelection]);
  const nights = Math.max(
    0,
    Math.floor(
      (Date.parse(selection.checkOut) - Date.parse(selection.checkIn)) /
        86400000,
    ),
  );
  const estimatedSubtotal = (room?.pricePerNight ?? 0) * nights * selection.rooms;
  const subtotal = quote?.subtotal ?? estimatedSubtotal;
  const taxes = quote?.taxes ?? Math.round(estimatedSubtotal * taxRate);
  const discount = quote?.promotionDiscount ?? 0;
  const pointsDiscount = quote?.pointsDiscount ?? (clubMember ? 50000 : 0);
  const total = quote?.total ?? Math.max(0, estimatedSubtotal + taxes - discount - pointsDiscount);
  const date = (value: string) =>
    new Intl.DateTimeFormat("vi-VN", {
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
    }).format(new Date(`${value}T00:00:00`));
  const requestQuote = (promoCode: string, useMeGoPoints: boolean) =>
    customerApiMethods.quoteBooking({
      ...selection,
      promoCode,
      useMeGoPoints,
    });
  const applyPromo = async (codeOverride?: string) => {
    const targetCode = (codeOverride ?? promo).trim();
    if (!room || !targetCode) return;
    try {
      const res = await validatePromo({
        code: targetCode,
        hotelId: room.hotelId,
        roomTypeId: room.roomTypeId,
        checkIn: selection.checkIn,
        checkOut: selection.checkOut,
        rooms: selection.rooms,
      });
      if (!res.valid) {
        throw new Error(res.message || "Mã khuyến mãi không hợp lệ.");
      }
      const code = targetCode.toUpperCase();
      if (!code) throw new Error("Vui lòng nhập mã khuyến mãi.");
      const result = await requestQuote(code, clubMember);
      setQuote(result);
      setAppliedPromoCode(code);
      setPromo(code);
      setFormError("");
    } catch (reason) {
      setAppliedPromoCode("");
      try {
        const baseQuote = await requestQuote("", clubMember);
        setQuote(baseQuote);
      } catch {
        setQuote(null);
      }
      setFormError(
        reason instanceof Error ? reason.message : "Không áp dụng được mã.",
      );
    }
  };
  const removePromo = async () => {
    setPromo("");
    setAppliedPromoCode("");
    setFormError("");
    try {
      const baseQuote = await requestQuote("", clubMember);
      setQuote(baseQuote);
    } catch {
      setQuote(null);
    }
  };
  const selectPromo = (code: string) => {
    setPromo(code);
    void applyPromo(code);
  };
  const submit = async () => {
    if (!room || !profile) return;
    const vnPhoneRegex = /^(0|\+84)(3|5|7|8|9)\d{8}$/;
    const cccdRegex = /^\d{12}$/;
    const cleanBookerPhone = phone.replace(/[\s.-]/g, "");
    const cleanBookerCccd = citizenId.replace(/\s/g, "");
    if (!name.trim() || !email.includes("@")) {
      setFormError("Vui lòng nhập đầy đủ họ tên và email hợp lệ của người đặt.");
      return;
    }
    if (!vnPhoneRegex.test(cleanBookerPhone)) {
      setFormError("Số điện thoại người đặt không đúng định dạng Việt Nam (10 số, bắt đầu bằng 03/05/07/08/09 hoặc +84).");
      return;
    }
    if (!cccdRegex.test(cleanBookerCccd)) {
      setFormError("Số CCCD người đặt phải gồm đúng 12 chữ số.");
      return;
    }
    if (guestType === "other") {
      const cleanGuestPhone = accompanyingPhone.replace(/[\s.-]/g, "");
      const cleanGuestCccd = accompanyingCitizenId.replace(/\s/g, "");
      if (!accompanyingGuest.trim()) {
        setFormError("Vui lòng nhập họ tên người lưu trú.");
        return;
      }
      if (!vnPhoneRegex.test(cleanGuestPhone)) {
        setFormError("Số điện thoại người lưu trú không đúng định dạng Việt Nam (10 số, bắt đầu bằng 03/05/07/08/09 hoặc +84).");
        return;
      }
      if (!cccdRegex.test(cleanGuestCccd)) {
        setFormError("Số CCCD người lưu trú phải gồm đúng 12 chữ số.");
        return;
      }
    }
    if (!agreed) {
      setFormError("Vui lòng đồng ý với chính sách đặt và hủy phòng.");
      return;
    }
    setSaving(true);
    setFormError("");
    try {
      const guestFullName =
        guestType === "other" ? accompanyingGuest.trim() : name.trim();
      const guestPhoneValue =
        guestType === "other" ? accompanyingPhone.trim() : phone.trim();
      const guestCccdValue =
        guestType === "other"
          ? accompanyingCitizenId.replace(/\s/g, "")
          : cleanBookerCccd;
      const booking = await createBankTransferBooking({
        hotelId: room.hotelId,
        roomTypeId: room.roomTypeId,
        checkIn: selection.checkIn,
        checkOut: selection.checkOut,
        rooms: selection.rooms,
        adults: selection.adults,
        children: selection.children,
        bookerName: name.trim(),
        bookerPhone: phone.trim(),
        bookerCitizenId: cleanBookerCccd,
        guestName: guestFullName,
        guestPhone: guestPhoneValue,
        guestCitizenId: guestCccdValue,
        guestEmail: email.trim(),
        specialRequest: [...selectedRequests, specialRequest]
          .filter(Boolean)
          .join(", "),
        promoCode: appliedPromoCode || undefined,
        useMeGoPoints: clubMember,
        subtotal,
        taxes,
        discount: discount + pointsDiscount,
        total,
      });
      if (state.extraRooms?.length) {
        const guestEmailValue = email.trim();
        const specialRequestValue = [...selectedRequests, specialRequest]
          .filter(Boolean)
          .join(", ");
        for (const extra of state.extraRooms) {
          const extraSub = extra.roomPricePerNight * nights * extra.rooms;
          const extraTax = Math.round(extraSub * taxRate);
          await createBankTransferBooking({
            hotelId: room.hotelId,
            roomTypeId: extra.roomTypeId,
            checkIn: selection.checkIn,
            checkOut: selection.checkOut,
            rooms: extra.rooms,
            adults: extra.adults,
            children: 0,
            bookerName: name.trim(),
            bookerPhone: phone.trim(),
            bookerCitizenId: cleanBookerCccd,
            guestName: guestFullName,
            guestPhone: guestPhoneValue,
            guestCitizenId: guestCccdValue,
            guestEmail: guestEmailValue,
            specialRequest: specialRequestValue,
            promoCode: extra.promotionCode || undefined,
            subtotal: extraSub,
            taxes: extraTax,
            discount: 0,
            total: extraSub + extraTax,
          });
        }
      }
      navigate(`/customer/payment/${booking.id}`, {
        state: { bookingId: booking.id },
      });
    } catch (reason) {
      setFormError(
        reason instanceof Error
          ? reason.message
          : "Không thể tạo đơn. Vui lòng thử lại.",
      );
    } finally {
      setSaving(false);
    }
  };
  if (invalidSelection || error || (!loading && !room))
    return (
      <main className="mx-auto max-w-3xl px-4 py-16 text-center">
        <section className="rounded-2xl bg-white p-8 shadow-sm">
          <h1 className="text-2xl font-bold text-slate-900">
            Chưa thể tiếp tục đặt phòng
          </h1>
          <p className="my-4 text-slate-600">
            {error ||
              "Thông tin phòng hoặc ngày lưu trú chưa hợp lệ. Vui lòng chọn lại phòng."}
          </p>
          <Link
            className="font-semibold text-blue-700"
            to={state.hotelId ? `/hotels/${state.hotelId}` : "/hotels"}
          >
            Quay lại chọn khách sạn
          </Link>
        </section>
      </main>
    );
  if (loading)
    return (
      <main className="mx-auto flex min-h-96 max-w-6xl items-center justify-center">
        <CircularProgress aria-label="Đang tải thông tin đặt phòng" />
      </main>
    );
  if (!room || !profile) return null;
  const requests = [
    "Phòng tầng cao yên tĩnh",
    "1 giường đôi lớn (King Bed)",
    "Phòng không hút thuốc",
    "Check-in muộn (sau 18:00)",
  ];
  const toggleRequest = (request: string) =>
    setSelectedRequests((current) =>
      current.includes(request)
        ? current.filter((item) => item !== request)
        : [...current, request],
    );
  return (
    <div className="min-h-screen bg-[#f7f8fd] text-[#17233c]">
      <main className="mx-auto w-full max-w-7xl px-3 py-4 sm:px-6 lg:px-8">
        <div className="mb-4 flex flex-wrap items-center gap-2 text-[11px] text-slate-500">
          <span className="rounded-full bg-[#1677ff] px-3 py-1 font-semibold text-white">
            1. Thông tin đặt phòng
          </span>
          <span>›</span>
          <span>2. Thanh toán bảo mật</span>
          <span>›</span>
          <span>3. Kết quả và vé điện tử</span>
        </div>
        <BookingHoldTimer holdUntil={holdUntil} variant="booking-form" />
        {state.extraRooms && state.extraRooms.length > 0 && (
          <div className="mb-4 rounded-xl border border-blue-200 bg-blue-50 px-4 py-3 text-xs text-blue-900">
            <p className="font-bold">
              Bạn đang đặt {1 + state.extraRooms.length} loại phòng cùng lúc tại {room?.hotelName || "khách sạn"}:
            </p>
            <ul className="mt-1 list-disc pl-5 space-y-0.5 text-[11px]">
              <li>
                {room?.roomName} × {selection.rooms} ({selection.adults} người lớn)
              </li>
              {state.extraRooms.map((extra) => (
                <li key={extra.roomTypeId}>
                  {extra.roomName} × {extra.rooms} ({extra.adults} người lớn)
                </li>
              ))}
            </ul>
            <p className="mt-1 text-[11px] text-blue-700">
              Hệ thống sẽ tạo đơn riêng cho từng loại phòng và tự động xác nhận chuyển khoản sau 15 giây.
            </p>
          </div>
        )}
        {(remainingSeconds === 0 ||
          formError.toLowerCase().includes("phòng") ||
          formError.toLowerCase().includes("giữ chỗ")) && (
          <div className="mb-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-xs text-red-700 shadow-xs">
            <span>
              {remainingSeconds === 0 ? (
                <>
                  ⏰ <strong>Thời gian giữ phòng (10 phút) đã hết!</strong> Phiên giữ chỗ của bạn đã được giải phóng để nhường cho khách hàng khác.
                </>
              ) : (
                <>
                  ⚠️ <strong>{formError}</strong> Vui lòng quay lại trang khách sạn để chọn hạng phòng hoặc ngày lưu trú khác.
                </>
              )}
            </span>
            <Link
              to={selection.hotelId ? `/hotels/${selection.hotelId}` : "/hotels"}
              className="shrink-0 rounded-lg bg-[#1677ff] px-3.5 py-2 text-center font-bold text-white hover:bg-blue-600 transition-colors"
            >
              Quay lại chọn phòng khác
            </Link>
          </div>
        )}
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_365px]">
          <div className="space-y-5">
            <BookingSection
              number="1"
              title="Thông tin người đặt & liên hệ"
              hint="BẮT BUỘC"
            >
              <div className="mb-4 rounded-lg border border-[#8adfd0] bg-[#e9fbf7] px-3 py-3 text-xs">
                <p className="font-semibold text-[#176b61]">
                  Đã liên kết tài khoản
                </p>
                <p className="mt-1 text-[10px] text-[#43847d]">
                  {email || "chưa cập nhật email"}
                </p>
              </div>
              <TextField
                size="small"
                label="Họ và tên đầy đủ"
                value={name}
                onChange={(event) => setName(event.target.value)}
                required
                fullWidth
              />
              <div className="mt-3 grid gap-3 sm:grid-cols-2">
                <TextField
                  size="small"
                  label="Email xác nhận"
                  type="email"
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                  required
                  fullWidth
                />
                <TextField
                  size="small"
                  label="Số điện thoại liên hệ"
                  value={phone}
                  onChange={(event) => setPhone(event.target.value)}
                  required
                  fullWidth
                />
                <TextField
                  size="small"
                  label="Số CCCD/Hộ chiếu"
                  value={citizenId}
                  onChange={(event) => setCitizenId(event.target.value)}
                  slotProps={{ htmlInput: { inputMode: "numeric" } }}
                  placeholder="Nhập 9 hoặc 12 chữ số"
                  required
                  fullWidth
                />
              </div>
            </BookingSection>
            <BookingSection
              number="2"
              title="Thông tin khách lưu trú"
              hint="BẮT BUỘC"
            >
              <div className="grid gap-3 sm:grid-cols-2">
                <ChoiceCard
                  active={guestType === "myself"}
                  onClick={() => setGuestType("myself")}
                  title="Tôi là người lưu trú chính"
                  description="Thông tin phòng sẽ gửi đến email của bạn"
                />
                <ChoiceCard
                  active={guestType === "other"}
                  onClick={() => {
                    if (guestType !== "other") {
                      setAccompanyingGuest("");
                      setAccompanyingPhone("");
                      setAccompanyingCitizenId("");
                    }
                    setGuestType("other");
                  }}
                  title="Đặt phòng hộ người khác"
                  description="Cần điền thêm thông tin khách"
                />
              </div>
              {guestType === "other" && (
                <div className="mt-3 rounded-lg border border-[#d8e3f8] bg-[#f7f9ff] p-3">
                  <p className="mb-3 text-xs font-bold text-[#263b68]">
                    Thông tin người lưu trú
                  </p>
                  <div className="grid gap-3 sm:grid-cols-2">
                    <TextField
                      size="small"
                      label="Họ và tên"
                      value={accompanyingGuest}
                      onChange={(event) =>
                        setAccompanyingGuest(event.target.value)
                      }
                      required
                      fullWidth
                    />
                    <TextField
                      size="small"
                      label="Số điện thoại"
                      value={accompanyingPhone}
                      onChange={(event) =>
                        setAccompanyingPhone(event.target.value)
                      }
                      required
                      fullWidth
                    />
                    <TextField
                      className="sm:col-span-2"
                      size="small"
                      label="Số CCCD/Hộ chiếu"
                      value={accompanyingCitizenId}
                      onChange={(event) =>
                        setAccompanyingCitizenId(event.target.value)
                      }
                      slotProps={{ htmlInput: { inputMode: "numeric" } }}
                      required
                      fullWidth
                    />
                  </div>
                </div>
              )}
            </BookingSection>
            <BookingSection
              number="3"
              title="Yêu cầu đặc biệt cho chỗ nghỉ"
              hint="Không bắt buộc"
            >
              <div className="mt-4 grid gap-2 sm:grid-cols-2">
                {requests.map((request) => (
                  <button
                    type="button"
                    key={request}
                    onClick={() => toggleRequest(request)}
                    className={`flex items-center gap-2 rounded-lg border px-3 py-2.5 text-left text-xs transition ${selectedRequests.includes(request) ? "border-[#1677ff] bg-[#eaf2ff] text-[#1677ff]" : "border-transparent bg-[#eef2fc] text-[#56627c]"}`}
                  >
                    <span
                      className={`flex h-3.5 w-3.5 items-center justify-center rounded-sm border ${selectedRequests.includes(request) ? "border-[#1677ff] bg-[#1677ff]" : "border-[#b8c2d9]"}`}
                    >
                      {selectedRequests.includes(request) && (
                        <CheckIcon
                          className="text-white"
                          sx={{ fontSize: 12 }}
                        />
                      )}
                    </span>
                    {request}
                  </button>
                ))}
              </div>
              <button
                type="button"
                onClick={() => toggleRequest("Nhận phòng sớm")}
                className={`mt-2 w-full rounded-lg px-3 py-2.5 text-left text-xs ${selectedRequests.includes("Nhận phòng sớm") ? "bg-[#eaf2ff] text-[#1677ff]" : "bg-[#eef2fc] text-[#56627c]"}`}
              >
                <span className="mr-2 inline-block h-3.5 w-3.5 rounded-sm border border-[#b8c2d9] align-middle" />
                Nhận phòng sớm (nếu khách sạn có phòng trống sẵn)
              </button>
              <TextField
                sx={{ mt: "10px" }}
                size="small"
                label="Ghi chú hoặc lời nhắn đặc biệt cho quản gia"
                value={specialRequest}
                onChange={(event) => setSpecialRequest(event.target.value)}
                multiline
                minRows={2}
                fullWidth
              />
            </BookingSection>
            <BookingSection
              number="4"
              title="Mã giảm giá & Điểm thưởng MeGo Points"
              hint="Tiết kiệm hơn"
            >
              <label className="mb-1 mt-4 block text-xs font-semibold text-[#56627c]">
                Mã ưu đãi đặc quyền
              </label>
              <p className="mb-2 text-[10px] text-slate-500">
                Mã giảm giá phòng sẽ được kiểm tra theo ngày lưu trú và tính vào tổng thanh toán.
              </p>
              <div className="flex rounded-lg bg-[#eef2fc] p-1">
                <LocalOfferOutlinedIcon
                  className="m-2 text-[#7381a2]"
                  sx={{ fontSize: 15 }}
                />
                <input
                  value={promo}
                  onChange={(event) => {
                    setPromo(event.target.value);
                    setQuote(null);
                    setAppliedPromoCode("");
                    setFormError("");
                  }}
                  placeholder="Nhập mã ưu đãi khách sạn/phòng"
                  className="min-w-0 flex-1 bg-transparent px-1 text-xs outline-none"
                />
                <button
                  type="button"
                  onClick={() => void applyPromo()}
                  className="rounded-md bg-[#1677ff] px-4 text-xs font-semibold text-white"
                >
                  Áp dụng
                </button>
              </div>
              {discount > 0 && (
                <div className="mt-2 flex items-center justify-between gap-3 rounded-lg bg-[#dce9ff] px-3 py-2 text-[11px] text-[#5070ad]">
                  <span>
                    Mã {appliedPromoCode} đã áp dụng - {formatVnd(discount)}
                  </span>
                  <button
                    type="button"
                    onClick={() => void removePromo()}
                    aria-label="Hủy áp dụng mã khuyến mãi"
                    className="shrink-0 text-lg font-bold leading-none text-[#ed4d65] hover:text-[#c93650]"
                  >
                    ×
                  </button>
                </div>
              )}
              {availablePromos.length > 0 && (
                  <div className="mt-3 rounded-lg border border-[#e5eaf5] bg-[#fafbff] p-2.5">
                    <div className="mb-2 flex items-center justify-between">
                      <p className="text-[11px] font-semibold text-[#56627c]">
                        Ưu đãi bạn đang có
                      </p>
                      <span className="text-[10px] text-slate-400">
                        Chọn 1 mã
                      </span>
                    </div>
                    <div className="flex gap-2 overflow-x-auto pb-0.5">
                      {availablePromos.slice(0, 4).map((item) => {
                        const isSelected = appliedPromoCode === item.code;
                        const hasSelectedPromo = Boolean(appliedPromoCode);
                        return (
                          <button
                            key={item.code}
                            type="button"
                            disabled={hasSelectedPromo && !isSelected}
                            onClick={() => selectPromo(item.code)}
                            className={`min-w-[132px] rounded-md border px-2.5 py-2 text-left transition ${
                              isSelected
                                ? "border-[#1677ff] bg-[#eaf2ff] text-[#1769ed]"
                                : hasSelectedPromo
                                  ? "cursor-not-allowed border-transparent bg-slate-100 text-slate-400 opacity-60"
                                  : "border-transparent bg-[#f3f5fb] text-slate-600 hover:border-[#b8d1ff] hover:bg-white"
                            }`}
                          >
                            <span className="block truncate text-[10px] font-bold">
                              {item.code}
                            </span>
                            <span className="mt-1 block truncate text-[9px]">
                              {item.description}
                            </span>
                            <span className="mt-1 block text-[10px] font-semibold text-[#ed4d65]">
                              -{formatVnd(item.discount)}
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  </div>
              )}
              <div className="mt-3 flex items-center justify-between rounded-lg bg-[#e0f7f4] px-3 py-3">
                <span>
                  <strong className="block text-xs text-[#3f596d]">
                    MeGo Club Points{" "}
                    {clubMember && (
                      <small className="rounded bg-white px-1 text-[9px] text-[#00a389]">
                        Đang dùng
                      </small>
                    )}
                  </strong>
                  <small className="text-[10px] text-[#527a7b]">
                    Dùng 500 điểm để giảm trực tiếp{" "}
                    <b className="text-[#00a389]">50.000 VND</b>
                  </small>
                </span>
                <Switch
                  checked={clubMember}
                  onChange={(event) => {
                    const checked = event.target.checked;
                    setClubMember(checked);
                    void requestQuote(appliedPromoCode, checked)
                      .then((result) => {
                        setQuote(result);
                        setFormError("");
                      })
                      .catch((reason: unknown) => {
                        setClubMember(!checked);
                        setFormError(
                          reason instanceof Error
                            ? reason.message
                            : "Không thể tính lại giá đặt phòng.",
                        );
                      });
                  }}
                  disabled={availablePoints < 500}
                  slotProps={{
                    input: { "aria-label": "Sử dụng 500 MeGo Club Points" },
                  }}
                  color="success"
                />
              </div>
              {availablePoints < 500 && (
                <p className="mt-1 text-[11px] text-slate-500">
                  Bạn cần ít nhất 500 điểm để áp dụng.
                </p>
              )}
            </BookingSection>
          </div>
          <BookingSummary
            room={room}
            checkIn={date(selection.checkIn)}
            checkOut={date(selection.checkOut)}
            numberOfNights={nights}
            numberOfRooms={selection.rooms}
            numberOfGuests={selection.adults + selection.children}
            roomTotal={subtotal}
            vat={taxes}
            promotionDiscount={discount}
            pointsDiscount={pointsDiscount}
            total={total}
            agreed={agreed}
            onAgreeChange={setAgreed}
            formError={formError}
            isSaving={saving}
            isExpired={remainingSeconds === 0}
            onContinue={() => void submit()}
          />
        </div>
      </main>
    </div>
  );
}
function BookingSection({
  number,
  title,
  hint,
  children,
}: {
  number: string;
  title: string;
  hint: string;
  children: ReactNode;
}) {
  const isRequired = hint.toUpperCase() === "BẮT BUỘC";
  const isOptional = hint.toLowerCase().includes("không bắt buộc");
  const isSavings = hint.toLowerCase().includes("tiết kiệm hơn");
  const hintClassName = isRequired
    ? "bg-red-100 text-red-700"
    : isOptional
      ? "bg-gray-100 text-gray-600"
      : isSavings
        ? "bg-[#dff8f5] text-[#007d70]"
      : "bg-[#eaf2ff] text-[#31527f]";

  return (
    <section className="rounded-xl bg-white p-4 shadow-sm sm:p-5">
      <div className="mb-4 flex items-start gap-3">
        <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-[#1769ed] text-xs font-bold text-white">
          {number}
        </span>
        <div>
          <h2 className="text-sm font-bold">
            {title}{" "}
            <span
              className={`ml-1 rounded px-1.5 py-0.5 text-[9px] font-medium ${hintClassName}`}
            >
              {hint}
            </span>
          </h2>
        </div>
      </div>
      {children}
    </section>
  );
}
function ChoiceCard({
  title,
  description,
  active = false,
  onClick,
}: {
  title: string;
  description?: string;
  active?: boolean;
  onClick?: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`w-full rounded-lg border px-3 py-2 text-left text-xs ${active ? "border-[#1769ed] bg-[#edf3ff]" : "border-transparent bg-[#f0f4ff]"}`}
    >
      <span
        className={`mr-2 inline-block h-3 w-3 rounded-full border-2 align-[-1px] ${active ? "border-[#1769ed] bg-[#1769ed]" : "border-slate-400"}`}
      />
      {title}
      {description && (
        <p className="mt-1 pl-5 text-[10px] text-slate-500">{description}</p>
      )}
    </button>
  );
}
