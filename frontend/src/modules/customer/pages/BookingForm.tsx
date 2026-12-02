import { useEffect, useMemo, useState, type ReactNode } from "react";
import {  Link, useLocation, useNavigate, useSearchParams,} from "react-router-dom";
import { useTranslation } from "react-i18next";
import { CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, TextField } from "@mui/material";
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
  confirmDuplicateBooking?: boolean;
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
  const { t, i18n } = useTranslation();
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
  const [serviceFeeRate, setServiceFeeRate] = useState(0.05);
  const [taxRate, setTaxRate] = useState(0.08);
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
  const [detailPromo, setDetailPromo] = useState<PromoCode | null>(null);
  const [duplicateWarning, setDuplicateWarning] = useState("");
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
        setServiceFeeRate(pricing.serviceFeeRate);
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
        const extraRoomInputs = (state.extraRooms ?? []).map((extra) => ({
          roomTypeId: extra.roomTypeId,
          rooms: extra.rooms,
          adults: extra.adults,
        }));
        try {
          const initialQuote = await customerApiMethods.quoteBooking({
            ...selection,
            promoCode: roomPromotionCode || "",
            useMeGoPoints: false,
            extraRooms: extraRoomInputs.length ? extraRoomInputs : undefined,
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
  const extraRoomsList = useMemo(
    () =>
      (state.extraRooms ?? []).map((extra) => ({
        roomTypeId: extra.roomTypeId,
        rooms: extra.rooms,
        adults: extra.adults,
      })),
    [state.extraRooms],
  );
  const totalRoomsCount =
    selection.rooms +
    (state.extraRooms ?? []).reduce((sum, extra) => sum + extra.rooms, 0);
  const totalAdultsCount =
    selection.adults +
    (state.extraRooms ?? []).reduce((sum, extra) => sum + extra.adults, 0);
  const subtotal = quote?.giaPhong ?? quote?.subtotal ?? 0;
  const discount = quote?.promotionDiscount ?? 0;
  const pointsDiscount = quote?.pointsDiscount ?? 0;
  const totalDiscount = quote?.tienGiam ?? quote?.discount ?? discount + pointsDiscount;
  const discountedSubtotal = quote?.giaSauGiam ?? quote?.discountedSubtotal ?? 0;
  const serviceFee = quote?.phiDichVu ?? quote?.serviceFee ?? 0;
  const taxes = quote?.thueVAT ?? quote?.taxes ?? 0;
  const total = quote?.tongThanhToan ?? quote?.total ?? 0;
  const effectiveServiceFeeRate = quote?.serviceFeeRate ?? serviceFeeRate;
  const effectiveTaxRate = quote?.taxRate ?? taxRate;
  const date = (value: string) =>
    new Intl.DateTimeFormat(i18n.language === "en" ? "en-US" : "vi-VN", {
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
    }).format(new Date(`${value}T00:00:00`));
  const requestQuote = (promoCode: string, useMeGoPoints: boolean) =>
    customerApiMethods.quoteBooking({
      ...selection,
      promoCode,
      useMeGoPoints,
      extraRooms: extraRoomsList.length ? extraRoomsList : undefined,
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
  const submit = async (confirmDuplicateBooking = false) => {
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
      setFormError(t("booking.errors.phoneInvalid"));
      return;
    }
    if (!cccdRegex.test(cleanBookerCccd)) {
      setFormError(t("booking.errors.cccdInvalid"));
      return;
    }
    if (guestType === "other") {
      const cleanGuestPhone = accompanyingPhone.replace(/[\s.-]/g, "");
      const cleanGuestCccd = accompanyingCitizenId.replace(/\s/g, "");
      if (!accompanyingGuest.trim()) {
        setFormError(t("booking.errors.guestNameRequired"));
        return;
      }
      if (!vnPhoneRegex.test(cleanGuestPhone)) {
        setFormError(t("booking.errors.guestPhoneInvalid"));
        return;
      }
      if (!cccdRegex.test(cleanGuestCccd)) {
        setFormError(t("booking.errors.guestCccdInvalid"));
        return;
      }
      if (cleanGuestCccd === cleanBookerCccd) {
        setFormError("Số CCCD của khách được đặt hộ không được trùng với số CCCD của người đặt.");
        return;
      }
    }
    if (!agreed) {
      setFormError(t("booking.errors.agreeRequired"));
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
        bookingForOther: guestType === "other",
        confirmDuplicateBooking: confirmDuplicateBooking || Boolean(state.confirmDuplicateBooking),
        extraRooms: extraRoomsList.length ? extraRoomsList : undefined,
        subtotal,
        taxes,
        discount: totalDiscount,
        total,
      });
      navigate(`/customer/payment/${booking.id}`, {
        state: { bookingId: booking.id },
      });
    } catch (reason) {
      const msg =
        reason instanceof Error ? reason.message : t("booking.createFailed");
      if (!confirmDuplicateBooking && msg.includes("Bạn đã có đơn đặt phòng")) {
        setDuplicateWarning(msg);
      } else {
        if (msg.includes("vừa thay đổi")) {
          void requestQuote(appliedPromoCode, clubMember)
            .then((freshQuote) => setQuote(freshQuote))
            .catch(() => undefined);
        }
        setFormError(msg);
      }
    } finally {
      setSaving(false);
    }
  };
  if (invalidSelection || error || (!loading && !room))
    return (
      <main className="mx-auto max-w-3xl px-4 py-16 text-center">
        <section className="rounded-2xl bg-white p-8 shadow-sm">
          <h1 className="text-2xl font-bold text-slate-900">
            {t("booking.cannotProceed")}
          </h1>
          <p className="my-4 text-slate-600">
            {error || t("booking.invalidSelection")}
          </p>
          <Link
            className="font-semibold text-blue-700"
            to={state.hotelId ? `/hotels/${state.hotelId}` : "/hotels"}
          >
            {t("booking.backToHotel")}
          </Link>
        </section>
      </main>
    );
  if (loading)
    return (
      <main className="mx-auto flex min-h-96 max-w-6xl items-center justify-center">
        <CircularProgress aria-label={t("booking.loadingAria")} />
      </main>
    );
  if (!room || !profile) return null;
  const requests = [
    t("booking.reqQuietHighFloor"),
    t("booking.reqKingBed"),
    t("booking.reqNonSmoking"),
    t("booking.reqLateCheckIn"),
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
            {t("booking.step1")}
          </span>
          <span>›</span>
          <span>{t("booking.step2")}</span>
          <span>›</span>
          <span>{t("booking.step3")}</span>
        </div>
        <BookingHoldTimer holdUntil={holdUntil} variant="booking-form" />
        {state.extraRooms && state.extraRooms.length > 0 && (
          <div className="mb-4 rounded-xl border border-blue-200 bg-blue-50 px-4 py-3 text-xs text-blue-900">
            <p className="font-bold">
              {t("booking.multiRoomTitle", { count: 1 + state.extraRooms.length, hotel: room?.hotelName || "hotel" })}
            </p>
            <ul className="mt-1 list-disc pl-5 space-y-0.5 text-[11px]">
              <li>
                {t("booking.multiRoomLine", { roomName: room?.roomName, rooms: selection.rooms, adults: selection.adults })}
              </li>
              {state.extraRooms.map((extra) => (
                <li key={extra.roomTypeId}>
                  {t("booking.multiRoomLine", { roomName: extra.roomName, rooms: extra.rooms, adults: extra.adults })}
                </li>
              ))}
            </ul>
            <p className="mt-1 text-[11px] text-blue-700">
              {t("booking.multiRoomNote", "Hệ thống sẽ gộp tất cả các phòng đã chọn vào chung 1 đơn đặt phòng.")}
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
                  ⏰ <strong>{t("booking.holdExpiredBold")}</strong> {t("booking.holdExpiredRest")}
                </>
              ) : (
                <>
                  ⚠️ <strong>{formError}</strong> {t("booking.roomErrorSuffix")}
                </>
              )}
            </span>
            <Link
              to={selection.hotelId ? `/hotels/${selection.hotelId}` : "/hotels"}
              className="shrink-0 rounded-lg bg-[#1677ff] px-3.5 py-2 text-center font-bold text-white hover:bg-blue-600 transition-colors"
            >
              {t("booking.backToChooseRoom")}
            </Link>
          </div>
        )}
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_365px]">
          <div className="space-y-5">
            <BookingSection
              number="1"
              title={t("booking.section1Title")}
              hint={t("booking.hintRequired")}
            >
              <div className="mb-4 rounded-lg border border-[#8adfd0] bg-[#e9fbf7] px-3 py-3 text-xs">
                <p className="font-semibold text-[#176b61]">
                  {t("booking.accountLinked")}
                </p>
                <p className="mt-1 text-[10px] text-[#43847d]">
                  {email || t("booking.noEmailYet")}
                </p>
              </div>
              <TextField
                size="small"
                label={t("booking.fullNameLabel")}
                value={name}
                onChange={(event) => setName(event.target.value)}
                required
                fullWidth
              />
              <div className="mt-3 grid gap-3 sm:grid-cols-2">
                <TextField
                  size="small"
                  label={t("booking.emailLabel")}
                  type="email"
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                  required
                  fullWidth
                />
                <TextField
                  size="small"
                  label={t("booking.phoneLabel")}
                  value={phone}
                  onChange={(event) => setPhone(event.target.value)}
                  required
                  fullWidth
                />
                <TextField
                  size="small"
                  label={t("booking.cccdLabel")}
                  value={citizenId}
                  onChange={(event) => setCitizenId(event.target.value)}
                  slotProps={{ htmlInput: { inputMode: "numeric" } }}
                  placeholder={t("booking.cccdPlaceholder")}
                  required
                  fullWidth
                />
              </div>
            </BookingSection>
            <BookingSection
              number="2"
              title={t("booking.section2Title")}
              hint={t("booking.hintRequired")}
            >
              <div className="grid gap-3 sm:grid-cols-2">
                <ChoiceCard
                  active={guestType === "myself"}
                  onClick={() => setGuestType("myself")}
                  title={t("booking.forMyselfTitle")}
                  description={t("booking.forMyselfDesc")}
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
                  title={t("booking.forOtherTitle")}
                  description={t("booking.forOtherDesc")}
                />
              </div>
              {guestType === "other" && (
                <div className="mt-3 rounded-lg border border-[#d8e3f8] bg-[#f7f9ff] p-3">
                  <p className="mb-3 text-xs font-bold text-[#263b68]">
                    {t("booking.guestInfoTitle")}
                  </p>
                  <div className="grid gap-3 sm:grid-cols-2">
                    <TextField
                      size="small"
                      label={t("booking.guestNameLabel")}
                      value={accompanyingGuest}
                      onChange={(event) =>
                        setAccompanyingGuest(event.target.value)
                      }
                      required
                      fullWidth
                    />
                    <TextField
                      size="small"
                      label={t("booking.guestPhoneLabel")}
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
                      label={t("booking.guestCccdLabel")}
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
              title={t("booking.section3Title")}
              hint={t("booking.hintOptional")}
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
                onClick={() => toggleRequest(t("booking.reqEarlyCheckInValue"))}
                className={`mt-2 w-full rounded-lg px-3 py-2.5 text-left text-xs ${selectedRequests.includes(t("booking.reqEarlyCheckInValue")) ? "bg-[#eaf2ff] text-[#1677ff]" : "bg-[#eef2fc] text-[#56627c]"}`}
              >
                <span className="mr-2 inline-block h-3.5 w-3.5 rounded-sm border border-[#b8c2d9] align-middle" />
                {t("booking.reqEarlyCheckIn")}
              </button>
              <TextField
                sx={{ mt: "10px" }}
                size="small"
                label={t("booking.specialNoteLabel")}
                value={specialRequest}
                onChange={(event) => setSpecialRequest(event.target.value)}
                multiline
                minRows={2}
                fullWidth
              />
            </BookingSection>
            <BookingSection
              number="4"
              title={t("booking.section4Title")}
              hint={t("booking.hintSavings")}
            >
              <label className="mb-1 mt-4 block text-xs font-semibold text-[#56627c]">
                {t("booking.promoLabel")}
              </label>
              <p className="mb-2 text-[10px] text-slate-500">
                {t("booking.promoHelper")}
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
                  placeholder={t("booking.promoPlaceholder")}
                  className="min-w-0 flex-1 bg-transparent px-1 text-xs outline-none"
                />
                <button
                  type="button"
                  onClick={() => void applyPromo()}
                  className="rounded-md bg-[#1677ff] px-4 text-xs font-semibold text-white"
                >
                  {t("booking.apply")}
                </button>
              </div>
              {discount > 0 && (
                <div className="mt-2 flex items-center justify-between gap-3 rounded-lg bg-[#dce9ff] px-3 py-2 text-[11px] text-[#5070ad]">
                  <span>
                    {t("booking.promoApplied", { code: appliedPromoCode, amount: formatVnd(discount) })}
                  </span>
                  <button
                    type="button"
                    onClick={() => void removePromo()}
                    aria-label={t("booking.promoRemoveAria")}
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
                        {t("booking.availablePromosTitle")}
                      </p>
                      <span className="text-[10px] text-slate-400">
                        {t("booking.chooseOne")}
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
                              {item.discountType === "PERCENT"
                                ? `-${item.discount}%`
                                : `-${formatVnd(item.discount)}`}
                            </span>
                            <span
                              role="button"
                              tabIndex={0}
                              onClick={(event) => {
                                event.stopPropagation();
                                setDetailPromo(item);
                              }}
                              onKeyDown={(event) => {
                                if (event.key === "Enter" || event.key === " ") {
                                  event.preventDefault();
                                  event.stopPropagation();
                                  setDetailPromo(item);
                                }
                              }}
                              className="mt-1 inline-block text-[9px] font-semibold text-[#1677ff] underline hover:text-blue-800"
                            >
                              Chi tiết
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
                    {t("booking.megoClubTitle")}{" "}
                    {clubMember && (
                      <small className="rounded bg-white px-1 text-[9px] text-[#00a389]">
                        {t("booking.usingBadge")}
                      </small>
                    )}
                  </strong>
                  <small className="text-[10px] text-[#527a7b]">
                    {t("booking.megoClubDescPrefix")}{" "}
                    <b className="text-[#00a389]">{formatVnd(50000)}</b>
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
                            : t("booking.recalcFailed"),
                        );
                      });
                  }}
                  disabled={availablePoints < 500}
                  slotProps={{
                    input: { "aria-label": t("booking.megoClubAria") },
                  }}
                  color="success"
                />
              </div>
              {availablePoints < 500 && (
                <p className="mt-1 text-[11px] text-slate-500">
                  {t("booking.megoClubMinNote")}
                </p>
              )}
            </BookingSection>
          </div>
          <BookingSummary
            room={
              state.extraRooms?.length
                ? {
                    ...room,
                    roomName: [
                      `${room.roomName} × ${selection.rooms}`,
                      ...state.extraRooms.map((e) => `${e.roomName} × ${e.rooms}`),
                    ].join(", "),
                  }
                : room
            }
            checkIn={date(selection.checkIn)}
            checkOut={date(selection.checkOut)}
            numberOfNights={nights}
            numberOfRooms={totalRoomsCount}
            numberOfGuests={totalAdultsCount + selection.children}
            roomTotal={subtotal}
            discountedSubtotal={discountedSubtotal}
            serviceFee={serviceFee}
            serviceFeeRate={effectiveServiceFeeRate}
            taxRate={effectiveTaxRate}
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
      <Dialog
        open={Boolean(detailPromo)}
        onClose={() => setDetailPromo(null)}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle className="text-base font-bold">
          Chi tiết mã ưu đãi {detailPromo?.code}
        </DialogTitle>
        <DialogContent dividers className="space-y-2.5 text-xs text-slate-700">
          {detailPromo && (
            <>
              <p>
                <strong>Tên ưu đãi:</strong> {detailPromo.description}
              </p>
              <p>
                <strong>Mức giảm:</strong>{" "}
                {detailPromo.discountType === "PERCENT"
                  ? `${detailPromo.discount}%`
                  : formatVnd(detailPromo.discount)}
              </p>
              {typeof detailPromo.maxDiscountAmount === "number" &&
                detailPromo.maxDiscountAmount > 0 && (
                  <p>
                    <strong>Giảm tối đa:</strong>{" "}
                    {formatVnd(detailPromo.maxDiscountAmount)}
                  </p>
                )}
              <p>
                <strong>Đơn tối thiểu:</strong>{" "}
                {detailPromo.minOrderAmount && detailPromo.minOrderAmount > 0
                  ? formatVnd(detailPromo.minOrderAmount)
                  : "Không yêu cầu"}
              </p>
              <p>
                <strong>Hạn sử dụng:</strong> {date(detailPromo.expiresAt)}
              </p>
              <p>
                <strong>Lượt dùng còn lại:</strong> {detailPromo.usesLeft}
              </p>
            </>
          )}
        </DialogContent>
        <DialogActions>
          <button
            type="button"
            onClick={() => setDetailPromo(null)}
            className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Đóng
          </button>
          {detailPromo && (
            <button
              type="button"
              onClick={() => {
                const code = detailPromo.code;
                setDetailPromo(null);
                selectPromo(code);
              }}
              className="rounded-lg bg-[#1677ff] px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
            >
              Áp dụng mã này
            </button>
          )}
        </DialogActions>
      </Dialog>
      <Dialog
        open={Boolean(duplicateWarning)}
        onClose={() => setDuplicateWarning("")}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle className="text-base font-bold text-amber-700">
          Cảnh báo trùng đơn đặt phòng
        </DialogTitle>
        <DialogContent dividers className="text-xs leading-relaxed text-slate-700">
          {duplicateWarning}
        </DialogContent>
        <DialogActions>
          <button
            type="button"
            onClick={() => setDuplicateWarning("")}
            className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Hủy
          </button>
          <button
            type="button"
            onClick={() => {
              setDuplicateWarning("");
              void submit(true);
            }}
            className="rounded-lg bg-[#1677ff] px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700"
          >
            Xác nhận
          </button>
        </DialogActions>
      </Dialog>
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
  const upper = hint.toUpperCase();
  const lower = hint.toLowerCase();
  const isRequired = upper === "BẮT BUỘC" || upper === "REQUIRED";
  const isOptional = lower.includes("không bắt buộc") || lower.includes("optional");
  const isSavings = lower.includes("tiết kiệm hơn") || lower.includes("save more");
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
