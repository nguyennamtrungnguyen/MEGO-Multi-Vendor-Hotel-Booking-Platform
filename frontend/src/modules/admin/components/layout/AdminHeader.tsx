import React, { useState, useEffect, useMemo } from "react";
import { Link, useNavigate } from "react-router-dom";
import { toast } from "react-toastify";
import {
  adminNotificationTarget,
  listAdminNotifications,
  markAdminNotificationRead,
  markAllAdminNotificationsRead,
  timeAgo,
  type AdminNotification,
} from "../../services/adminNotificationApi";
import { useAppDispatch, useAppSelector } from "../../../../stores/store";
import { logout } from "../../../../stores/authSlice";

interface AdminHeaderProps {
  onToggleSidebar: () => void;
}

export const AdminHeader: React.FC<AdminHeaderProps> = ({ onToggleSidebar }) => {
  const navigate = useNavigate();
  const dispatch = useAppDispatch();
  const { user: authUser } = useAppSelector((state) => state.auth);

  // Fallback đọc từ mego_auth_user trong localStorage nếu Redux chưa kịp hydrate
  const currentUser = useMemo(() => {
    if (authUser) return authUser;
    try {
      const saved = localStorage.getItem("mego_auth_user");
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  }, [authUser]);

  const userDisplayName = currentUser?.name || "Vũ Hoàng Nam";
  const userEmail = currentUser?.email || "admin@mego.vn";
  const isSuperAdmin = userEmail.toLowerCase() === "admin@mego.vn";
  const userRoleLabel = isSuperAdmin
    ? "Master Admin (Super Admin)"
    : "Quản trị viên (Admin Staff)";
  const userAccessBadge = isSuperAdmin ? "Root L4 Access" : "Staff Admin";

  const userInitials = useMemo(() => {
    if (!userDisplayName) return "AD";
    const parts = userDisplayName.trim().split(" ");
    if (parts.length >= 2) {
      return (parts[parts.length - 2][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return userDisplayName.slice(0, 2).toUpperCase();
  }, [userDisplayName]);

  const [currentTime, setCurrentTime] = useState<string>("");
  const [showNotifications, setShowNotifications] = useState(false);
  const [notifications, setNotifications] = useState<AdminNotification[]>([]);
  const unreadCount = notifications.filter((n) => !n.read).length;

  // Thông báo thật của admin: tải khi mở trang, khi quay lại tab và mỗi 30 giây
  useEffect(() => {
    let cancelled = false;
    const load = () => {
      listAdminNotifications().then((items) => { if (!cancelled) setNotifications(items); }).catch(() => undefined);
    };
    load();
    const timer = window.setInterval(load, 30_000);
    window.addEventListener("focus", load);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
      window.removeEventListener("focus", load);
    };
  }, []);

  const openNotification = (n: AdminNotification) => {
    setShowNotifications(false);
    if (!n.read) {
      setNotifications((prev) => prev.map((item) => (item.id === n.id ? { ...item, read: true } : item)));
      markAdminNotificationRead(n.id).catch(() => undefined);
    }
    navigate(adminNotificationTarget(n));
  };

  const markAllRead = () => {
    setNotifications((prev) => prev.map((item) => ({ ...item, read: true })));
    markAllAdminNotificationsRead().catch(() => undefined);
  };
  const [showProfileMenu, setShowProfileMenu] = useState(false);
  const [searchQuery, setSearchQuery] = useState("");

  useEffect(() => {
    const updateTime = () => {
      const now = new Date();
      const hours = String(now.getHours()).padStart(2, "0");
      const minutes = String(now.getMinutes()).padStart(2, "0");
      const seconds = String(now.getSeconds()).padStart(2, "0");
      setCurrentTime(`${hours}:${minutes}:${seconds} ICT`);
    };
    updateTime();
    const timer = setInterval(updateTime, 1000);
    return () => clearInterval(timer);
  }, []);

  const handleLogout = () => {
    setShowProfileMenu(false);
    dispatch(logout());
    try {
      localStorage.removeItem("mego_auth_user");
      localStorage.removeItem("mego_auth_token");
      localStorage.removeItem("mego_admin_token");
      sessionStorage.clear();
    } catch {
      // Storage unavailable
    }
    toast.success("Đã đăng xuất khỏi tài khoản Quản trị viên.");
    navigate("/admin/login");
  };

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    navigate(`/admin/hotels?q=${encodeURIComponent(searchQuery)}`);
  };

  return (
    <header className="h-16 bg-white/90 backdrop-blur-md border-b border-slate-200/80 sticky top-0 z-30 px-4 sm:px-6 flex items-center justify-between gap-4">
      {/* Left: Mobile Toggle & Global Search */}
      <div className="flex items-center gap-3 flex-1 max-w-xl">
        <button
          onClick={onToggleSidebar}
          type="button"
          className="p-2 rounded-xl text-slate-500 hover:text-slate-800 hover:bg-slate-100 lg:hidden"
          title="Mở menu quản trị"
        >
          <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M4 6h16M4 12h16M4 18h16" />
          </svg>
        </button>

        <form onSubmit={handleSearchSubmit} className="relative w-full">
          <span className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
            <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
            </svg>
          </span>
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Tìm khách sạn, đối tác, mã đặt phòng, mã thuế, audit log..."
            className="w-full pl-9 pr-4 py-2 text-xs bg-slate-50/90 border border-slate-200/90 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600 transition-all placeholder:text-slate-400 text-slate-800"
          />
        </form>
      </div>

      {/* Right: Status Indicators, Notification & User Info */}
      <div className="flex items-center gap-2.5 sm:gap-4">
        {/* Real-time Sync Badge */}
        <div className="hidden md:flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-emerald-50 border border-emerald-200/60 text-emerald-700 text-[11px] font-semibold">
          <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse"></span>
          <span>Production • Real-time Sync</span>
        </div>

        {/* Live Clock */}
        {currentTime && (
          <div className="hidden xl:flex items-center gap-1.5 text-xs font-semibold text-slate-500 bg-slate-50 px-2.5 py-1 rounded-lg border border-slate-200/70">
            <svg className="w-3.5 h-3.5 text-slate-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
            </svg>
            <span>{currentTime}</span>
          </div>
        )}

        {/* Chuông thông báo: thông báo thật (hoàn tiền cần xử lý, khiếu nại thanh toán...) */}
        <div className="relative">
          <button
            onClick={() => setShowNotifications(!showNotifications)}
            type="button"
            aria-expanded={showNotifications}
            aria-label={`Thông báo (${unreadCount} chưa đọc)`}
            className="relative p-2 rounded-xl text-slate-500 hover:text-slate-800 hover:bg-slate-100 transition-colors"
            title="Thông báo"
          >
            <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9" />
            </svg>
            {unreadCount > 0 && (
              <span className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-rose-500 px-1 text-[10px] font-bold text-white ring-2 ring-white">
                {unreadCount > 9 ? "9+" : unreadCount}
              </span>
            )}
          </button>

          {showNotifications && (
            <div className="absolute right-0 mt-2 w-80 sm:w-96 bg-white border border-slate-200 rounded-2xl shadow-xl p-3 z-50 animate-in fade-in slide-in-from-top-2 duration-150">
              <div className="flex items-center justify-between pb-2 border-b border-slate-100">
                <span className="text-xs font-bold text-slate-900">Thông báo</span>
                <button
                  type="button"
                  disabled={unreadCount === 0}
                  onClick={markAllRead}
                  className="text-[11px] font-semibold text-blue-600 hover:underline disabled:text-slate-300 disabled:no-underline"
                >
                  Đánh dấu đã đọc
                </button>
              </div>
              <div className="divide-y divide-slate-100 max-h-72 overflow-y-auto">
                {notifications.length === 0 && (
                  <p className="py-6 text-center text-xs text-slate-500">Chưa có thông báo nào.</p>
                )}
                {notifications.map((n) => (
                  <button
                    key={n.id}
                    type="button"
                    onClick={() => openNotification(n)}
                    className={`block w-full py-2.5 px-2 space-y-1 text-left rounded-lg transition-colors hover:bg-slate-50 ${n.read ? "" : "bg-blue-50/50"}`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className={`text-xs text-slate-800 ${n.read ? "font-medium" : "font-bold"}`}>{n.title}</span>
                      <span className="shrink-0 text-[10px] text-slate-400">{timeAgo(n.createdAt)}</span>
                    </div>
                    <p className="text-[11px] text-slate-600 leading-relaxed">{n.body}</p>
                  </button>
                ))}
              </div>
              <div className="pt-2 border-t border-slate-100 text-center">
                <Link
                  to="/admin/refunds"
                  onClick={() => setShowNotifications(false)}
                  className="text-xs font-semibold text-blue-600 hover:text-blue-800"
                >
                  Mở hàng đợi hoàn tiền →
                </Link>
              </div>
            </div>
          )}
        </div>

        {/* Admin Profile Dropdown */}
        <div className="relative">
          <button
            onClick={() => setShowProfileMenu(!showProfileMenu)}
            type="button"
            className="flex items-center gap-2.5 p-1.5 pr-2.5 rounded-xl hover:bg-slate-100 transition-colors"
          >
            <div className="w-8 h-8 rounded-full bg-blue-600 text-white font-bold text-xs flex items-center justify-center ring-2 ring-blue-500/20">
              {userInitials}
            </div>
            <div className="hidden sm:block text-left">
              <div className="text-xs font-bold text-slate-800 leading-none">{userDisplayName}</div>
              <div className="text-[10px] font-medium text-blue-600 mt-0.5">{userRoleLabel}</div>
            </div>
            <svg className="w-3.5 h-3.5 text-slate-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M19 9l-7 7-7-7" />
            </svg>
          </button>

          {showProfileMenu && (
            <div className="absolute right-0 mt-2 w-56 bg-white border border-slate-200 rounded-2xl shadow-xl p-2 z-50">
              <div className="px-3 py-2 border-b border-slate-100">
                <p className="text-xs font-bold text-slate-900">{userDisplayName}</p>
                <p className="text-[11px] text-slate-500">{userEmail}</p>
                <span className="inline-block mt-1 text-[10px] font-semibold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded border border-emerald-200">
                  {userAccessBadge}
                </span>
              </div>
              <div className="py-1">
                <Link
                  to="/admin/roles"
                  onClick={() => setShowProfileMenu(false)}
                  className="flex items-center gap-2 px-3 py-2 text-xs text-slate-700 hover:bg-slate-50 rounded-lg"
                >
                  <span>🛡️</span> Phân quyền & Vai trò
                </Link>
                <Link
                  to="/admin/audit-logs"
                  onClick={() => setShowProfileMenu(false)}
                  className="flex items-center gap-2 px-3 py-2 text-xs text-slate-700 hover:bg-slate-50 rounded-lg"
                >
                  <span>📜</span> Nhật ký Audit Log
                </Link>
                <Link
                  to="/"
                  onClick={() => setShowProfileMenu(false)}
                  className="flex items-center gap-2 px-3 py-2 text-xs text-blue-600 hover:bg-blue-50 rounded-lg"
                >
                  <span>🏨</span> Về trang khách (Guest)
                </Link>
                <div className="pt-1 mt-1 border-t border-slate-100">
                  <button
                    type="button"
                    onClick={handleLogout}
                    className="w-full flex items-center gap-2 px-3 py-2 text-xs font-semibold text-rose-600 hover:bg-rose-50 rounded-lg transition-colors cursor-pointer text-left"
                  >
                    <span>🚪</span> Đăng xuất
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </header>
  );
};

export default AdminHeader;
