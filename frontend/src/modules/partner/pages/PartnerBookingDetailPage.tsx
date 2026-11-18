import { useEffect, useState } from "react";
import { Link, useLocation, useParams } from "react-router-dom";
import { toast } from "react-toastify";
import ArrowBackOutlined from "@mui/icons-material/ArrowBackOutlined";
import CampaignOutlined from "@mui/icons-material/CampaignOutlined";
import EmailOutlined from "@mui/icons-material/EmailOutlined";
import EventAvailableOutlined from "@mui/icons-material/EventAvailableOutlined";
import HistoryOutlined from "@mui/icons-material/HistoryOutlined";
import PersonOutlineOutlined from "@mui/icons-material/PersonOutlineOutlined";
import PhoneOutlined from "@mui/icons-material/PhoneOutlined";
import ReportProblemOutlined from "@mui/icons-material/ReportProblemOutlined";
import { BOOKING_STATUS_META, CHANNEL_LABELS, MEMBER_TIER_META } from "../components/bookings/bookingMeta";
import { CheckInPanel, FinancePanel, SurchargePanel } from "../components/bookings/BookingPanels";
import { PaymentConfirmationCard } from "../components/bookings/PaymentConfirmationCard";
import LoadError from "../components/shared/LoadError";
import partnerBookingApi from "../services/partnerBookingApi";
import partnerHotelApi from "../services/partnerHotelApi";
import partnerRoomApi from "../services/partnerRoomApi";
import type { BookingDto, HotelPolicyDto, RoomTypeDto } from "../types/backend.types";
import { formatDate, formatTime, formatVnd, formatWeekday, nameInitials, todayIso } from "../utils/formatters";

interface LoadState {
  key: string;
  booking: BookingDto | null;
  error: string | null;
}

const cardClass = "rounded-3xl border border-slate-200/80 bg-white p-5";

const SpecialRequestCard = ({ booking, onChange }: { booking: BookingDto; onChange: (booking: BookingDto) => void }) => {
  const [reply, setReply] = useState(booking.requestReply ?? "");
  const [saving, setSaving] = useState(false);
  const dirty = reply.trim() !== (booking.requestReply ?? "");

  const save = async () => {
    setSaving(true);
    try {
      const updated = await partnerBookingApi.replyRequest(booking.id, reply);
      onChange(updated);
      setReply(updated.requestReply ?? "");
      toast.success("Đã lưu ghi chú xử lý yêu cầu.");
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không lưu được.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className={`${cardClass} space-y-3`}>
      <h2 className="flex items-center gap-2 text-base font-bold text-slate-900"><CampaignOutlined className="text-[#1677FF]" /> Yêu cầu đặc biệt từ khách</h2>
      {booking.specialRequest ? (
        <>
          {booking.requestTags.length > 0 && (
            <div className="flex flex-wrap gap-1.5">
              {booking.requestTags.map((tag) => <span key={tag} className="rounded-lg bg-blue-50 px-2 py-1 text-xs font-semibold text-[#004CCD] dark:bg-blue-500/15">{tag}</span>)}
            </div>
          )}
          <blockquote className="rounded-2xl bg-slate-50 p-4 text-sm italic leading-relaxed text-slate-700 dark:bg-white/5">“{booking.specialRequest}”</blockquote>
        </>
      ) : (
        <p className="text-sm text-slate-500">Khách không có yêu cầu đặc biệt.</p>
      )}
      <label className="block text-sm font-semibold text-slate-700">
        Ghi chú xử lý (nội bộ)
        <textarea value={reply} onChange={(event) => setReply(event.target.value)} maxLength={500} rows={2} placeholder="VD: Đã chuẩn bị nôi em bé tại buồng 504" className="mt-1.5 w-full resize-y rounded-xl border border-slate-200 bg-slate-50/60 px-3 py-2 text-sm font-normal outline-none focus:border-[#1677FF] focus:bg-white" />
      </label>
      <div className="flex justify-end">
        <button type="button" disabled={!dirty || saving} onClick={() => { void save(); }} className="rounded-xl bg-[#004CCD] px-4 py-2 text-sm font-semibold text-white hover:bg-[#003db3] disabled:opacity-40">
          {saving ? "Đang lưu..." : "Lưu ghi chú"}
        </button>
      </div>
    </section>
  );
};

const BookingDetail = ({ booking, onChange }: { booking: BookingDto; onChange: (booking: BookingDto) => void }) => {
  const location = useLocation();
  const backTo = (location.state as { from?: string } | null)?.from ?? "/partner/bookings";
  const today = todayIso();
  const [roomType, setRoomType] = useState<RoomTypeDto | null>(null);
  const [policy, setPolicy] = useState<HotelPolicyDto | null>(null);

  useEffect(() => {
    let cancelled = false;
    partnerRoomApi.listRoomTypes(booking.hotelId).then((items) => { if (!cancelled) setRoomType(items.find((item) => item.id === booking.roomTypeId) ?? null); }).catch(() => undefined);
    partnerHotelApi.getPolicy(booking.hotelId).then((data) => { if (!cancelled) setPolicy(data); }).catch(() => undefined);
    return () => { cancelled = true; };
  }, [booking.hotelId, booking.roomTypeId]);

  const statusMeta = BOOKING_STATUS_META[booking.status];
  const cover = roomType?.images[0]?.url;

  return (
    <div className="space-y-5">
      <Link to={backTo} className="inline-flex items-center gap-1.5 text-sm font-semibold text-[#1677FF] hover:underline">
        <ArrowBackOutlined sx={{ fontSize: 18 }} /> Danh sách đơn đặt phòng
      </Link>

      <section className="flex flex-col gap-4 rounded-3xl border border-slate-200/80 bg-white p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">Đơn #{booking.code}</h1>
            <span className={`rounded-full px-2.5 py-1 text-xs font-bold ${statusMeta.className}`}>{statusMeta.label}</span>
          </div>
          <p className="mt-1 text-sm text-slate-500">Đặt lúc {formatTime(booking.createdAt)} {formatDate(booking.createdAt)} qua {CHANNEL_LABELS[booking.channel]}</p>
          <Link to={`/partner/support?category=BOOKING&booking=${booking.code}&subject=${encodeURIComponent(`Sự cố với đơn ${booking.code}`)}`} className="mt-1 inline-block text-xs font-semibold text-[#1677FF] hover:underline">
            Báo sự cố cho MeGo
          </Link>
        </div>
        <div className="flex gap-6">
          <div><p className="text-xs font-semibold text-slate-500">Thời gian lưu trú</p><p className="text-xl font-extrabold text-[#1677FF]">{booking.nights} đêm</p></div>
          <div><p className="text-xs font-semibold text-slate-500">Tổng đơn</p><p className="text-xl font-extrabold text-slate-900">{formatVnd(booking.totalAmount)}</p></div>
        </div>
      </section>

      {(booking.hasPendingCancellation || booking.overdueArrival) && (
        <div role="alert" className="flex flex-col gap-2 rounded-2xl border border-red-200 bg-red-50 p-4 text-sm text-red-700 sm:flex-row sm:items-center sm:justify-between dark:bg-red-500/10">
          <span className="flex items-center gap-2 font-semibold">
            <ReportProblemOutlined sx={{ fontSize: 20 }} />
            {booking.hasPendingCancellation ? "Khách đã gửi yêu cầu hủy đơn này, đang chờ khách sạn duyệt." : "Đơn đã quá giờ nhận phòng mà khách chưa đến."}
          </span>
          <Link to={`/partner/cancellations?tab=${booking.hasPendingCancellation ? "requests" : "overdue"}`} className="whitespace-nowrap font-bold underline">Xử lý tại Hủy & No-Show</Link>
        </div>
      )}

      {booking.status === "PENDING_PAYMENT" && (booking.paymentStatus === "AWAITING_CONFIRMATION" || booking.paymentStatus === "REJECTED") && (
        <PaymentConfirmationCard key={booking.paymentStatus} booking={booking} onChange={onChange} />
      )}

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-[minmax(0,1fr)_380px]">
        <div className="min-w-0 space-y-5">
          <section className={cardClass}>
            <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-slate-900"><PersonOutlineOutlined className="text-[#1677FF]" /> Thông tin khách lưu trú</h2>
            <div className="flex flex-col gap-4 sm:flex-row sm:items-start">
              <span className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-blue-100 text-base font-bold text-[#1677FF]">{nameInitials(booking.guestName)}</span>
              <div className="grid grid-cols-1 min-w-0 flex-1 gap-3 sm:grid-cols-2">
                <div>
                  <p className="text-lg font-bold text-slate-900">{booking.guestName}</p>
                  {booking.memberTier && <span className={`mt-1 inline-block rounded-md px-2 py-0.5 text-xs font-bold ${MEMBER_TIER_META[booking.memberTier].className}`}>Hạng {MEMBER_TIER_META[booking.memberTier].label}</span>}
                </div>
                <div className="space-y-1 text-sm text-slate-700">
                  <a href={`tel:${booking.guestPhone}`} className="flex items-center gap-1.5 hover:text-[#1677FF]"><PhoneOutlined sx={{ fontSize: 16 }} className="text-slate-400" /> {booking.guestPhone}</a>
                  <a href={`mailto:${booking.guestEmail}`} className="flex items-center gap-1.5 break-all hover:text-[#1677FF]"><EmailOutlined sx={{ fontSize: 16 }} className="text-slate-400" /> {booking.guestEmail}</a>
                  <p className="text-slate-500">{booking.adults} người lớn{booking.children ? `, ${booking.children} trẻ em` : ""}</p>
                </div>
              </div>
            </div>
          </section>

          <section className={cardClass}>
            <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-slate-900"><EventAvailableOutlined className="text-[#1677FF]" /> Phòng & lịch trình</h2>
            <div className="flex flex-col gap-4 sm:flex-row">
              {cover && <img src={cover} alt="" className="h-28 w-full shrink-0 rounded-2xl object-cover sm:w-40" loading="lazy" />}
              <div className="min-w-0 flex-1">
                <p className="text-lg font-bold text-slate-900">{booking.roomTypeName}</p>
                <p className="text-sm text-slate-500">{roomType?.bedType ?? ""}{roomType?.areaM2 ? ` · ${roomType.areaM2} m²` : ""}</p>
                <p className="mt-2 text-sm text-slate-700">
                  {booking.roomCount} phòng · Buồng giao: <strong>{booking.roomNumber ?? "chưa gán"}</strong>
                </p>
              </div>
            </div>
            <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-3">
              <div className="rounded-2xl bg-slate-50 p-3 dark:bg-white/5">
                <p className="text-xs font-semibold uppercase text-slate-500">Nhận phòng</p>
                <p className="font-bold text-slate-900">{formatDate(booking.checkIn)}</p>
                <p className="text-xs text-slate-500">{formatWeekday(booking.checkIn)}, từ {policy?.checkInFrom?.slice(0, 5) ?? "14:00"}</p>
              </div>
              <div className="rounded-2xl bg-slate-50 p-3 dark:bg-white/5">
                <p className="text-xs font-semibold uppercase text-slate-500">Trả phòng</p>
                <p className="font-bold text-slate-900">{formatDate(booking.checkOut)}</p>
                <p className="text-xs text-slate-500">{formatWeekday(booking.checkOut)}, trước {policy?.checkOutUntil?.slice(0, 5) ?? "12:00"}</p>
              </div>
              <div className="rounded-2xl bg-blue-50 p-3 dark:bg-blue-500/10">
                <p className="text-xs font-semibold uppercase text-slate-500">Thực tế</p>
                <p className="text-sm text-slate-800">{booking.checkedInAt ? `Vào ${formatTime(booking.checkedInAt)} ${formatDate(booking.checkedInAt)}` : "Chưa nhận phòng"}</p>
                <p className="text-sm text-slate-800">{booking.checkedOutAt ? `Ra ${formatTime(booking.checkedOutAt)} ${formatDate(booking.checkedOutAt)}` : booking.noShowAt ? "No-show" : ""}</p>
              </div>
            </div>
          </section>

          <SpecialRequestCard key={booking.requestReply ?? ""} booking={booking} onChange={onChange} />

          <section className={cardClass}>
            <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-slate-900"><HistoryOutlined className="text-[#1677FF]" /> Nhật ký đơn</h2>
            <ol className="space-y-3 border-l-2 border-slate-100 pl-4">
              {[...booking.history].reverse().map((event, index) => (
                <li key={`${event.at}-${index}`} className="relative">
                  <span className="absolute -left-[21px] top-1.5 h-2.5 w-2.5 rounded-full bg-[#1677FF]" />
                  <p className="text-xs text-slate-500">{formatTime(event.at)} {formatDate(event.at)} · {event.actor}</p>
                  <p className="text-sm text-slate-800">{event.message}</p>
                </li>
              ))}
            </ol>
          </section>
        </div>

        <aside className="space-y-5 lg:sticky lg:top-24 lg:self-start">
          {booking.status === "CONFIRMED" && <CheckInPanel booking={booking} today={today} onChange={onChange} />}
          {booking.status === "CANCELLED" && booking.cancellation && (
            <section className={`${cardClass} space-y-1 text-sm text-slate-700`}>
              <h2 className="text-base font-bold text-slate-900">Đã hủy đơn</h2>
              <p>Lý do khách: {booking.cancellation.reason}</p>
              <p>Phí hủy: <strong>{formatVnd(booking.cancellation.penaltyAmount ?? 0)}</strong> · Hoàn: <strong>{formatVnd(booking.cancellation.refundAmount ?? 0)}</strong></p>
              {booking.cancellation.note && <p className="text-slate-500">Ghi chú: {booking.cancellation.note}</p>}
            </section>
          )}
          <SurchargePanel booking={booking} onChange={onChange} />
          <FinancePanel booking={booking} onChange={onChange} />
        </aside>
      </div>
    </div>
  );
};

export const PartnerBookingDetailPage = () => {
  const { bookingId } = useParams();
  const id = Number(bookingId);
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<LoadState>({ key: "", booking: null, error: null });
  const key = `${id}#${requestId}`;

  useEffect(() => {
    document.title = "Chi tiết đơn đặt phòng | MeGo Partner";
  }, []);

  useEffect(() => {
    if (!Number.isInteger(id) || id <= 0) return;
    let cancelled = false;
    partnerBookingApi
      .get(id)
      .then((booking) => { if (!cancelled) setState({ key, booking, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ key, booking: null, error: error instanceof Error ? error.message : "Không tải được đơn đặt phòng." }); });
    return () => { cancelled = true; };
  }, [id, key]);

  if (!Number.isInteger(id) || id <= 0) return <LoadError message="Đường dẫn đơn đặt phòng không hợp lệ." onRetry={() => window.history.back()} />;
  if (state.key !== key) return <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải đơn đặt phòng" />;
  if (state.error || !state.booking) return <LoadError message={state.error ?? "Không tìm thấy đơn đặt phòng."} onRetry={() => setRequestId((value) => value + 1)} />;

  return <BookingDetail booking={state.booking} onChange={(booking) => setState((current) => ({ ...current, booking }))} />;
};

export default PartnerBookingDetailPage;
