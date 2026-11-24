import { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";
import BuildOutlined from "@mui/icons-material/BuildOutlined";
import CleaningServicesOutlined from "@mui/icons-material/CleaningServicesOutlined";
import CheckCircleOutlined from "@mui/icons-material/CheckCircleOutlined";
import MeetingRoomOutlined from "@mui/icons-material/MeetingRoomOutlined";
import RefreshOutlined from "@mui/icons-material/RefreshOutlined";
import SearchOutlined from "@mui/icons-material/SearchOutlined";
import HotelRequired from "../components/layout/HotelRequired";
import { ROOM_STATUS_OPTIONS, roomStatusMeta } from "../components/roomTypes/roomStatus";
import LoadError from "../components/shared/LoadError";
import partnerRoomApi from "../services/partnerRoomApi";
import type { HotelSummaryDto, RoomBoardItemDto, RoomStatus } from "../types/backend.types";
import { formatDayMonth } from "../utils/formatters";

type StatusFilter = "ALL" | RoomStatus;

/** Tự làm mới sơ đồ để lễ tân luôn thấy phòng vừa nhận / trả */
const REFRESH_MS = 60_000;

const STATUS_STYLE: Record<RoomStatus, { card: string; dot: string }> = {
  OCCUPIED: { card: "border-blue-200 bg-blue-50/60", dot: "bg-[#004CCD]" },
  AVAILABLE: { card: "border-emerald-200 bg-emerald-50/50", dot: "bg-emerald-500" },
  CLEANING: { card: "border-amber-200 bg-amber-50/60", dot: "bg-amber-500" },
  MAINTENANCE: { card: "border-slate-200 bg-slate-100/70", dot: "bg-slate-400" },
};

/** Với lễ tân, "Sẵn sàng" của hệ thống nghĩa là phòng trống */
const statusLabel = (status: RoomStatus) => (status === "AVAILABLE" ? "Phòng trống" : roomStatusMeta(status).label);

const byRoomNumber = (a: RoomBoardItemDto, b: RoomBoardItemDto) => a.roomNumber.localeCompare(b.roomNumber, "vi", { numeric: true });

interface RoomCardProps {
  room: RoomBoardItemDto;
  busy: boolean;
  onChange: (room: RoomBoardItemDto, status: RoomStatus) => void;
}

const ActionButton = ({ label, icon, onClick, disabled, primary }: { label: string; icon: React.ReactNode; onClick: () => void; disabled: boolean; primary?: boolean }) => (
  <button
    type="button"
    onClick={onClick}
    disabled={disabled}
    className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-semibold disabled:opacity-50 ${
      primary ? "bg-emerald-600 text-white hover:bg-emerald-700" : "bg-white text-slate-600 ring-1 ring-slate-200 hover:bg-slate-50"
    }`}
  >
    {icon} {label}
  </button>
);

const RoomCard = ({ room, busy, onChange }: RoomCardProps) => {
  const meta = roomStatusMeta(room.status);
  return (
    <li className={`flex min-w-0 flex-col gap-2 rounded-2xl border p-3.5 ${STATUS_STYLE[room.status].card}`}>
      <div className="flex items-start justify-between gap-2">
        <div className="min-w-0">
          <p className="text-lg font-extrabold leading-tight text-slate-900">Phòng {room.roomNumber}</p>
          <p className="truncate text-xs text-slate-500">{room.roomTypeName ?? "—"}</p>
        </div>
        <span className={`inline-flex shrink-0 items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ${meta.className}`}>
          <span className={`h-1.5 w-1.5 rounded-full ${STATUS_STYLE[room.status].dot}`} />
          {statusLabel(room.status)}
        </span>
      </div>

      {room.status === "OCCUPIED" && (
        <div className="min-w-0 rounded-xl bg-white/80 p-2.5 text-xs">
          {room.bookingId ? (
            <>
              <p className="truncate text-sm font-bold text-slate-900">{room.guestName ?? "Khách"}</p>
              <p className="mt-0.5 text-slate-500">
                {room.checkOut ? `Trả phòng ${formatDayMonth(room.checkOut)}` : "Đang lưu trú"}
                {" · "}
                <Link to={`/partner/bookings/${room.bookingId}`} className="font-semibold text-[#1677FF] hover:underline">#{room.bookingCode}</Link>
              </p>
            </>
          ) : (
            <p className="text-slate-500">Chưa gắn với đơn nào. Kiểm tra lại trong Quản lý đặt phòng.</p>
          )}
        </div>
      )}

      <div className="mt-auto flex flex-wrap gap-1.5">
        {room.status === "CLEANING" && (
          <ActionButton primary label="Dọn xong" icon={<CheckCircleOutlined sx={{ fontSize: 15 }} />} disabled={busy} onClick={() => onChange(room, "AVAILABLE")} />
        )}
        {room.status === "AVAILABLE" && (
          <ActionButton label="Cần dọn" icon={<CleaningServicesOutlined sx={{ fontSize: 15 }} />} disabled={busy} onClick={() => onChange(room, "CLEANING")} />
        )}
        {(room.status === "AVAILABLE" || room.status === "CLEANING") && (
          <ActionButton label="Bảo trì" icon={<BuildOutlined sx={{ fontSize: 15 }} />} disabled={busy} onClick={() => onChange(room, "MAINTENANCE")} />
        )}
        {room.status === "MAINTENANCE" && (
          <ActionButton primary label="Mở lại" icon={<CheckCircleOutlined sx={{ fontSize: 15 }} />} disabled={busy} onClick={() => onChange(room, "AVAILABLE")} />
        )}
      </div>
    </li>
  );
};

interface LoadState {
  requestId: number;
  rooms: RoomBoardItemDto[] | null;
  error: string | null;
}

const RoomBoardContent = ({ hotel }: { hotel: HotelSummaryDto }) => {
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<LoadState>({ requestId: 0, rooms: null, error: null });
  const [filter, setFilter] = useState<StatusFilter>("ALL");
  const [typeId, setTypeId] = useState<number | "ALL">("ALL");
  const [query, setQuery] = useState("");
  const [busyId, setBusyId] = useState<number | null>(null);

  const reload = useCallback(() => setRequestId((id) => id + 1), []);

  useEffect(() => {
    let cancelled = false;
    partnerRoomApi
      .getRoomBoard(hotel.id)
      .then((rooms) => { if (!cancelled) setState({ requestId, rooms, error: null }); })
      // Lần làm mới nền bị lỗi mạng thì giữ sơ đồ cũ, chỉ báo lỗi khi chưa có dữ liệu
      .catch((error: unknown) => {
        if (!cancelled) setState((current) => ({ requestId, rooms: current.rooms, error: error instanceof Error ? error.message : "Không tải được sơ đồ phòng." }));
      });
    return () => { cancelled = true; };
  }, [hotel.id, requestId]);

  useEffect(() => {
    const timer = window.setInterval(reload, REFRESH_MS);
    return () => window.clearInterval(timer);
  }, [reload]);

  const changeStatus = async (room: RoomBoardItemDto, status: RoomStatus) => {
    setBusyId(room.id);
    try {
      await partnerRoomApi.setRoomStatus(room.id, status);
      setState((current) => ({ ...current, rooms: current.rooms?.map((item) => (item.id === room.id ? { ...item, status } : item)) ?? null }));
      toast.success(`Phòng ${room.roomNumber}: ${statusLabel(status).toLowerCase()}.`);
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không đổi được trạng thái phòng.");
    } finally {
      setBusyId(null);
    }
  };

  const rooms = state.rooms;
  const counts = useMemo(() => {
    const result: Record<RoomStatus, number> = { OCCUPIED: 0, AVAILABLE: 0, CLEANING: 0, MAINTENANCE: 0 };
    rooms?.forEach((room) => { result[room.status] += 1; });
    return result;
  }, [rooms]);

  const roomTypes = useMemo(() => {
    const map = new Map<number, string>();
    rooms?.forEach((room) => map.set(room.roomTypeId, room.roomTypeName ?? `Hạng ${room.roomTypeId}`));
    return [...map.entries()];
  }, [rooms]);

  const floors = useMemo(() => {
    const keyword = query.trim().toLowerCase();
    const visible = (rooms ?? []).filter((room) => {
      if (filter !== "ALL" && room.status !== filter) return false;
      if (typeId !== "ALL" && room.roomTypeId !== typeId) return false;
      if (!keyword) return true;
      return [room.roomNumber, room.guestName, room.bookingCode].some((value) => value?.toLowerCase().includes(keyword));
    });
    const grouped = new Map<number | null, RoomBoardItemDto[]>();
    visible.sort(byRoomNumber).forEach((room) => grouped.set(room.floor, [...(grouped.get(room.floor) ?? []), room]));
    // Tầng tăng dần, phòng chưa ghi tầng xếp cuối
    return [...grouped.entries()].sort(([a], [b]) => (a === null ? 1 : b === null ? -1 : a - b));
  }, [rooms, filter, typeId, query]);

  if (!rooms) {
    if (state.error) return <LoadError message={state.error} onRetry={reload} />;
    return <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải sơ đồ phòng" />;
  }

  const total = rooms.length;
  const occupancy = total ? Math.round((counts.OCCUPIED * 100) / total) : 0;

  return (
    <div className="space-y-5">
      <section className="flex flex-col gap-3 rounded-3xl border border-slate-200/80 bg-white p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Sơ đồ phòng</h1>
          <p className="mt-1 text-sm text-slate-500">
            {hotel.name} · {total} phòng · đang có khách {counts.OCCUPIED} ({occupancy}%)
          </p>
        </div>
        <button type="button" onClick={reload} className="inline-flex items-center gap-1.5 self-start rounded-xl bg-slate-100 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-200">
          <RefreshOutlined sx={{ fontSize: 18 }} /> Làm mới
        </button>
      </section>

      {state.error && (
        <p role="alert" className="rounded-xl bg-red-50 px-4 py-2.5 text-sm font-semibold text-red-600">Không làm mới được: {state.error} Đang hiển thị dữ liệu lần trước.</p>
      )}

      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        {ROOM_STATUS_OPTIONS.map((option) => (
          <button
            key={option.value}
            type="button"
            onClick={() => setFilter(filter === option.value ? "ALL" : option.value)}
            aria-pressed={filter === option.value}
            className={`rounded-2xl border bg-white p-4 text-left transition-colors ${filter === option.value ? "border-[#1677FF] ring-2 ring-blue-100" : "border-slate-200/80 hover:border-blue-300"}`}
          >
            <span className="flex items-center gap-2 text-xs font-semibold text-slate-500">
              <span className={`h-2.5 w-2.5 rounded-full ${STATUS_STYLE[option.value].dot}`} /> {statusLabel(option.value)}
            </span>
            <span className="mt-1 block text-2xl font-extrabold text-slate-900">{counts[option.value]}</span>
          </button>
        ))}
      </div>

      <div className="flex flex-col gap-3 rounded-2xl border border-slate-200/80 bg-white p-3 sm:flex-row sm:items-center">
        <div className="relative flex-1">
          <SearchOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          <input
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            aria-label="Tìm phòng, tên khách hoặc mã đơn"
            placeholder="Tìm số phòng, tên khách, mã đơn..."
            className="w-full rounded-xl border border-slate-200 bg-slate-50/60 py-2.5 pl-10 pr-3 text-sm outline-none focus:border-[#1677FF] focus:bg-white focus:ring-2 focus:ring-blue-100"
          />
        </div>
        <select
          value={typeId}
          onChange={(event) => setTypeId(event.target.value === "ALL" ? "ALL" : Number(event.target.value))}
          aria-label="Lọc theo hạng phòng"
          className="rounded-xl border border-slate-200 bg-slate-50/60 px-3 py-2.5 text-sm outline-none focus:border-[#1677FF]"
        >
          <option value="ALL">Tất cả hạng phòng</option>
          {roomTypes.map(([id, name]) => <option key={id} value={id}>{name}</option>)}
        </select>
        {filter !== "ALL" && (
          <button type="button" onClick={() => setFilter("ALL")} className="rounded-xl px-3 py-2 text-sm font-semibold text-[#1677FF] hover:bg-blue-50">Bỏ lọc trạng thái</button>
        )}
      </div>

      {total === 0 ? (
        <div className="mx-auto flex max-w-lg flex-col items-center gap-3 rounded-3xl border border-dashed border-slate-300 bg-white px-8 py-14 text-center">
          <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-50 text-[#1677FF]"><MeetingRoomOutlined sx={{ fontSize: 30 }} /></span>
          <h2 className="text-lg font-extrabold text-slate-900">Chưa khai báo phòng nào</h2>
          <p className="text-sm text-slate-500">Thêm số phòng cho từng hạng phòng để theo dõi phòng nào đang có khách, phòng nào trống.</p>
          <Link to="/partner/room-types" className="rounded-xl bg-[#1677FF] px-4 py-2 text-sm font-semibold text-white hover:bg-blue-600">Khai báo phòng</Link>
        </div>
      ) : floors.length === 0 ? (
        <p className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-500">Không có phòng nào khớp bộ lọc.</p>
      ) : (
        floors.map(([floor, list]) => (
          <section key={floor ?? "none"} aria-label={floor === null ? "Phòng chưa ghi tầng" : `Tầng ${floor}`} className="space-y-3">
            <h2 className="text-sm font-bold uppercase tracking-wide text-slate-500">
              {floor === null ? "Chưa ghi tầng" : `Tầng ${floor}`} <span className="font-semibold normal-case text-slate-400">· {list.length} phòng</span>
            </h2>
            <ul className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-4">
              {list.map((room) => <RoomCard key={room.id} room={room} busy={busyId === room.id} onChange={(item, status) => { void changeStatus(item, status); }} />)}
            </ul>
          </section>
        ))
      )}
    </div>
  );
};

export const PartnerRoomBoardPage = () => {
  useEffect(() => {
    document.title = "Sơ đồ phòng | MeGo Partner";
  }, []);

  return <HotelRequired>{(hotel) => <RoomBoardContent key={hotel.id} hotel={hotel} />}</HotelRequired>;
};

export default PartnerRoomBoardPage;
