import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import AddBusinessOutlined from "@mui/icons-material/AddBusinessOutlined";
import CheckRounded from "@mui/icons-material/CheckRounded";
import KeyboardArrowDownOutlined from "@mui/icons-material/KeyboardArrowDownOutlined";
import LogoutOutlined from "@mui/icons-material/LogoutOutlined";
import MenuOutlined from "@mui/icons-material/MenuOutlined";
import NotificationsNoneOutlined from "@mui/icons-material/NotificationsNoneOutlined";
import PersonOutlineOutlined from "@mui/icons-material/PersonOutlineOutlined";
import SearchOutlined from "@mui/icons-material/SearchOutlined";
import StarRounded from "@mui/icons-material/StarRounded";
import partnerApi from "../../services/partnerApi";
import { useClickOutside } from "../../hooks/useClickOutside";
import { useAppSelector } from "../../../../stores/store";
import type { HotelSummaryDto } from "../../types/backend.types";
import type { PartnerNotification } from "../../types/partner.types";
import { usePartnerHotel } from "./hotelContext";

type OpenMenu = "hotel" | "notifications" | "account" | null;

interface PartnerTopbarProps {
  userName: string;
  onOpenSidebar: () => void;
  onLogout: () => void;
}

const initials = (text: string, take: "first" | "last") => {
  const words = text.split(" ").filter(Boolean);
  const picked = take === "first" ? words.slice(0, 2) : words.slice(-2);
  return picked.map((word) => word[0]).join("").toUpperCase();
};

/** Id thông báo đã đọc, lưu theo tài khoản (backend có thể thay bằng cột read_at) */
const readKey = (email: string) => `mego_partner_read_notifications:${email}`;
const loadRead = (email: string): string[] => {
  try {
    return JSON.parse(localStorage.getItem(readKey(email)) ?? "[]") as string[];
  } catch {
    return [];
  }
};

const ROLE_TITLES: Record<string, string> = { PARTNER: "Chủ cơ sở lưu trú", PARTNER_STAFF: "Nhân viên khách sạn" };

const HotelBadge = ({ hotel }: { hotel: HotelSummaryDto }) => (
  <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-blue-50 text-xs font-extrabold text-[#004CCD] dark:text-blue-300">
    {initials(hotel.name, "first")}
  </span>
);

export const PartnerTopbar = ({ userName, onOpenSidebar, onLogout }: PartnerTopbarProps) => {
  const navigate = useNavigate();
  const [openMenu, setOpenMenu] = useState<OpenMenu>(null);
  const [query, setQuery] = useState("");
  const { pathname } = useLocation();
  const [notifications, setNotifications] = useState<PartnerNotification[]>([]);
  const hotelRef = useRef<HTMLDivElement>(null);
  const notificationRef = useRef<HTMLDivElement>(null);
  const accountRef = useRef<HTMLDivElement>(null);
  const close = useCallback(() => setOpenMenu(null), []);

  useClickOutside(hotelRef, openMenu === "hotel", close);
  useClickOutside(notificationRef, openMenu === "notifications", close);
  useClickOutside(accountRef, openMenu === "account", close);

  const toggle = (menu: Exclude<OpenMenu, null>) => setOpenMenu((current) => (current === menu ? null : menu));
  const { hotels, selectedHotel: hotel, selectHotel, loading: hotelsLoading } = usePartnerHotel();
  const user = useAppSelector((state) => state.auth.user);
  const email = user?.email ?? "";
  const [readIds, setReadIds] = useState<string[]>(() => loadRead(email));
  const hotelId = hotel?.id;

  // Thông báo của khách sạn đang chọn: tải lại khi chuyển trang, khi quay lại tab và mỗi 30 giây
  useEffect(() => {
    if (!hotelId) return;
    let cancelled = false;
    const load = () => {
      partnerApi.listNotifications(hotelId).then((items) => { if (!cancelled) setNotifications(items); }).catch(() => undefined);
    };
    load();
    const timer = window.setInterval(load, 30_000);
    window.addEventListener("focus", load);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
      window.removeEventListener("focus", load);
    };
  }, [hotelId, pathname]);

  const markRead = (ids: string[]) => {
    const next = [...new Set([...readIds, ...ids])].slice(-300);
    setReadIds(next);
    ids.filter((id) => id.startsWith("u-")).forEach((id) => { partnerApi.markNotificationRead(id).catch(() => undefined); });
    try {
      localStorage.setItem(readKey(email), JSON.stringify(next));
    } catch {
      // Storage không khả dụng: chỉ nhớ trong phiên
    }
  };
  const isUnread = (item: PartnerNotification) => item.unread && !readIds.includes(item.id);
  const unreadCount = notifications.filter(isUnread).length;

  const handleSearch = (event: FormEvent) => {
    event.preventDefault();
    const keyword = query.trim();
    if (!keyword) return;
    navigate(`/partner/bookings?q=${encodeURIComponent(keyword)}`);
  };

  return (
    <header className="sticky top-0 z-30 flex h-16 items-center gap-3 border-b border-slate-200 bg-white/95 px-4 backdrop-blur sm:px-6">
      <button type="button" onClick={onOpenSidebar} className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 lg:hidden" aria-label="Mở menu">
        <MenuOutlined fontSize="small" />
      </button>

      {/* Chọn cơ sở lưu trú */}
      <div ref={hotelRef} className="relative min-w-0">
        <button
          type="button"
          onClick={() => toggle("hotel")}
          aria-expanded={openMenu === "hotel"}
          disabled={!hotel}
          className="flex min-w-0 items-center gap-2.5 rounded-xl border border-slate-200 py-1.5 pl-1.5 pr-2.5 text-left hover:bg-slate-50 disabled:cursor-default"
        >
          {hotel ? (
            <>
              <HotelBadge hotel={hotel} />
              <span className="hidden min-w-0 sm:block">
                <span className="flex items-center gap-1 truncate text-sm font-bold text-slate-900">
                  <span className="max-w-[220px] truncate">{hotel.name}</span>
                  <span className="flex text-amber-400" aria-label={`${hotel.starRating} sao`}>
                    {Array.from({ length: hotel.starRating }, (_, index) => <StarRounded key={index} sx={{ fontSize: 13 }} />)}
                  </span>
                </span>
                <span className="block truncate text-[11px] text-slate-500">Mã CS: #{hotel.id} • {hotel.destinationName ?? "Chưa có điểm đến"}</span>
              </span>
            </>
          ) : (
            <span className="px-2 text-sm text-slate-500">{hotelsLoading ? "Đang tải khách sạn..." : "Chưa có khách sạn"}</span>
          )}
          <KeyboardArrowDownOutlined sx={{ fontSize: 18 }} className="text-slate-400" />
        </button>
        {openMenu === "hotel" && (
          <div className="absolute left-0 top-full mt-2 w-80 rounded-2xl border border-slate-100 bg-white p-2 shadow-xl">
            <p className="px-3 py-2 text-[11px] font-bold uppercase tracking-wider text-slate-400">Cơ sở bạn quản lý ({hotels.length})</p>
            {hotels.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => { selectHotel(item.id); close(); }}
                className={`flex w-full items-center gap-3 rounded-xl px-3 py-2 text-left ${item.id === hotel?.id ? "bg-blue-50/60" : "hover:bg-slate-50"}`}
              >
                <HotelBadge hotel={item} />
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-sm font-semibold text-slate-900">{item.name}</span>
                  <span className="block text-[11px] text-slate-500">#{item.id} • {item.destinationName ?? "—"}</span>
                </span>
                {item.id === hotel?.id && <CheckRounded sx={{ fontSize: 18 }} className="text-[#1677FF]" />}
              </button>
            ))}
            <button
              type="button"
              // Backend chưa có API tự thêm khách sạn: gửi yêu cầu cho MeGo qua Trung tâm hỗ trợ
              onClick={() => { close(); navigate(`/partner/support?category=ACCOUNT&subject=${encodeURIComponent("Đăng ký thêm cơ sở lưu trú")}`); }}
              className="mt-1 flex w-full items-center gap-2 rounded-xl px-3 py-2 text-sm font-semibold text-[#1677FF] hover:bg-slate-50"
            >
              <AddBusinessOutlined sx={{ fontSize: 18 }} /> Thêm cơ sở mới
            </button>
          </div>
        )}
      </div>

      <form onSubmit={handleSearch} className="ml-auto hidden w-full max-w-xs md:block" role="search">
        <label className="relative block">
          <span className="sr-only">Tìm mã booking hoặc tên khách</span>
          <SearchOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          <input
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Tìm mã booking, tên khách..."
            className="w-full rounded-xl border border-slate-200 bg-slate-50 py-2 pl-9 pr-3 text-sm outline-none focus:border-[#1677FF] focus:bg-white focus:ring-2 focus:ring-blue-100"
          />
        </label>
      </form>

      {/* Thông báo */}
      <div ref={notificationRef} className="relative ml-auto md:ml-0">
        <button
          type="button"
          onClick={() => toggle("notifications")}
          aria-expanded={openMenu === "notifications"}
          aria-label={`Thông báo (${unreadCount} chưa đọc)`}
          className="relative rounded-xl p-2 text-slate-600 hover:bg-slate-100"
        >
          <NotificationsNoneOutlined fontSize="small" />
          {unreadCount > 0 && (
            <span className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-red-500 px-1 text-[10px] font-bold text-white">
              {unreadCount}
            </span>
          )}
        </button>
        {openMenu === "notifications" && (
          <div className="absolute right-0 top-full mt-2 w-80 rounded-2xl border border-slate-100 bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 px-4 py-3">
              <p className="text-sm font-bold text-slate-900">Thông báo</p>
              <button
                type="button"
                disabled={unreadCount === 0}
                onClick={() => markRead(notifications.map((item) => item.id))}
                className="text-xs font-semibold text-[#1677FF] hover:underline disabled:text-slate-300 disabled:no-underline"
              >
                Đánh dấu đã đọc
              </button>
            </div>
            <ul className="max-h-80 divide-y divide-slate-100 overflow-y-auto">
              {notifications.length === 0 && <li className="px-4 py-6 text-center text-sm text-slate-500">Không có thông báo mới.</li>}
              {notifications.map((item) => (
                <li key={item.id}>
                  <button
                    type="button"
                    onClick={() => { markRead([item.id]); close(); if (item.to) navigate(item.to); }}
                    className={`flex w-full gap-3 px-4 py-3 text-left hover:bg-slate-50 dark:hover:bg-white/5 ${isUnread(item) ? "bg-blue-50/40 dark:bg-blue-500/10" : ""}`}
                  >
                    <span className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${isUnread(item) ? "bg-[#1677FF]" : "bg-transparent"}`} />
                    <span className="min-w-0 flex-1">
                      <span className="block text-sm font-semibold text-slate-900">{item.title}</span>
                      <span className="block truncate text-xs text-slate-500">{item.description}</span>
                    </span>
                    <span className="shrink-0 text-[11px] text-slate-400">{item.time}</span>
                  </button>
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>

      {/* Tài khoản */}
      <div ref={accountRef} className="relative">
        <button
          type="button"
          onClick={() => toggle("account")}
          aria-expanded={openMenu === "account"}
          className="flex items-center gap-2 rounded-xl py-1 pl-1 pr-2 hover:bg-slate-100"
        >
          <span className="flex h-9 w-9 items-center justify-center rounded-full bg-[#004CCD] text-xs font-bold text-white">{initials(userName, "last")}</span>
          <span className="hidden text-left xl:block">
            <span className="block whitespace-nowrap text-sm font-bold text-slate-900">{userName}</span>
            <span className="block whitespace-nowrap text-[11px] text-slate-500">{ROLE_TITLES[user?.role ?? ""] ?? "Đối tác MeGo"}</span>
          </span>
          <KeyboardArrowDownOutlined sx={{ fontSize: 18 }} className="hidden text-slate-400 xl:block" />
        </button>
        {openMenu === "account" && (
          <div className="absolute right-0 top-full mt-2 w-60 rounded-2xl border border-slate-100 bg-white p-2 shadow-xl">
            <div className="border-b border-slate-100 px-3 pb-3 pt-1">
              <p className="text-sm font-bold text-slate-900">{userName}</p>
              <p className="truncate text-xs text-slate-500">{user?.email}</p>
            </div>
            {user?.role === "PARTNER" && (
              <button
                type="button"
                onClick={() => { close(); navigate("/partner/register/status"); }}
                className="mt-1 flex w-full items-center gap-2 rounded-xl px-3 py-2 text-sm text-slate-700 hover:bg-slate-50"
              >
                <PersonOutlineOutlined sx={{ fontSize: 18 }} /> Hồ sơ đối tác
              </button>
            )}
            <button
              type="button"
              onClick={() => { close(); onLogout(); }}
              className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-sm font-semibold text-red-600 hover:bg-red-50"
            >
              <LogoutOutlined sx={{ fontSize: 18 }} /> Đăng xuất
            </button>
          </div>
        )}
      </div>
    </header>
  );
};

export default PartnerTopbar;
