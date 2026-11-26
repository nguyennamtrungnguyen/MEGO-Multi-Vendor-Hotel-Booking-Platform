import { useEffect, useState, type ReactNode } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import { Alert, Button, CircularProgress } from "@mui/material";
import type { CustomerData, CustomerProfile } from "../types/customer.types";
import { customerApiMethods } from "../services/customerApi";
import { useAppDispatch, useAppSelector } from "../../../stores/store";
import { logout } from "../../../stores/authSlice";

export function PageHeading({
  title,
  subtitle,
}: {
  title: string;
  subtitle?: string;
}) {
  return (
    <div className="mb-6 bg-transparent">
      <h1 className="text-2xl font-bold text-slate-900">{title}</h1>
      {subtitle && <p className="mt-1 text-sm text-slate-500">{subtitle}</p>}
    </div>
  );
}
export function EmptyState({
  title,
  action = "Khám phá khách sạn",
  to = "/hotels",
}: {
  title: string;
  action?: string;
  to?: string;
}) {
  return (
    <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center">
      <p className="text-slate-600">{title}</p>
      <Button component={Link} to={to} sx={{ mt: 2 }}>
        {action}
      </Button>
    </div>
  );
}
export function ErrorState({ onRetry }: { onRetry: () => void }) {
  return (
    <Alert
      severity="error"
      action={
        <Button color="inherit" onClick={onRetry}>
          Thử lại
        </Button>
      }
    >
      Không thể tải dữ liệu. Vui lòng thử lại.
    </Alert>
  );
}
export function LoadingState() {
  return (
    <div className="flex min-h-40 items-center justify-center">
      <CircularProgress aria-label="Đang tải" />
    </div>
  );
}
export function AccountLayout({ children }: { children: ReactNode }) {
  const [profile, setProfile] = useState<CustomerProfile | null>(null);
  const [points, setPoints] = useState(0);
  const navigate = useNavigate();
  const location = useLocation();
  const dispatch = useAppDispatch();
  const { isAuthenticated, user } = useAppSelector((state) => state.auth);

  useEffect(() => {
    if (!isAuthenticated || !user) return;
    let active = true;
    void Promise.all([
      customerApiMethods.getProfile(),
      customerApiMethods.getData(),
    ])
      .then(([value, data]: [CustomerProfile, CustomerData]) => {
        if (active) {
          setProfile(value);
          setPoints(data.loyalty.points);
        }
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, [isAuthenticated, user]);

  if (!isAuthenticated || !user) {
    const redirectUrl = `/login?redirect=${encodeURIComponent(
      location.pathname + location.search,
    )}`;
    const isBookingsPage = location.pathname.includes("mybookings") || location.pathname.includes("bookings");
    return (
      <main className="mx-auto max-w-4xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="rounded-3xl border border-slate-200 bg-white p-8 sm:p-12 text-center shadow-sm">
          <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-2xl bg-blue-50 text-3xl">
            📋
          </div>
          <h1 className="text-xl sm:text-2xl font-extrabold text-slate-900">
            {isBookingsPage
              ? "Vui lòng đăng nhập để xem danh sách đặt chỗ"
              : "Vui lòng đăng nhập để truy cập tài khoản"}
          </h1>
          <p className="mx-auto mt-2 max-w-md text-xs sm:text-sm text-slate-500 leading-relaxed">
            Đăng nhập tài khoản MeGo để quản lý mã đặt chỗ, kiểm tra xác nhận từ
            khách sạn, theo dõi lịch sử lưu trú và nhận ưu đãi hội viên MeGo Club.
          </p>
          <div className="mt-6 flex flex-wrap items-center justify-center gap-3">
            <Link
              to={redirectUrl}
              className="rounded-xl bg-[#1677FF] px-6 py-2.5 text-sm font-bold text-white shadow-md shadow-blue-500/20 transition-all hover:bg-blue-600 active:scale-95"
            >
              Đăng nhập ngay
            </Link>
            <Link
              to="/register"
              className="rounded-xl border border-[#1677FF] bg-white px-6 py-2.5 text-sm font-bold text-[#1677FF] transition-all hover:bg-blue-50 active:scale-95"
            >
              Đăng ký tài khoản
            </Link>
          </div>
          <div className="mt-6 pt-5 border-t border-slate-100">
            <Link
              to="/hotels"
              className="text-xs sm:text-sm font-semibold text-slate-500 hover:text-[#1677FF] transition-colors"
            >
              ← Tiếp tục khám phá khách sạn
            </Link>
          </div>
        </div>
      </main>
    );
  }

  const links = [
    ["♙ Hồ sơ cá nhân", "/customer/profile"],
    ["▣ Đơn đặt phòng", "/customer/mybookings"],
    ["♡ Danh sách yêu thích", "/customer/wishlist"],
    ["✧ Điểm thưởng & Voucher", "/customer/loyalty"],
    ["◉ Đổi mật khẩu", "/customer/change-password"],
    ["▱ Phương thức thanh toán", "/customer/payment-methods"],
  ];
  return (
    <main className="mx-auto grid max-w-7xl gap-4 px-3 py-6 text-slate-800 sm:px-5 md:grid-cols-[240px_minmax(0,1fr)] lg:gap-6">
      <aside className="hidden space-y-4 md:block">
        <div className="overflow-hidden rounded-2xl border border-slate-100 bg-white shadow-sm">
          <div className="h-14 bg-gradient-to-r from-blue-100 to-cyan-50" />
          <div className="px-4 pb-4 text-center">
            <img
              src={
                user?.avatar ||
                profile?.avatarUrl ||
                "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?auto=format&fit=crop&w=160&q=80"
              }
              alt="Ảnh đại diện"
              className="mx-auto -mt-8 h-16 w-16 rounded-full border-4 border-white object-cover"
            />
            <p className="mt-1 font-bold">
              {user?.name || profile?.fullName || "Tài khoản MeGo"}
            </p>
            <span className="rounded-full bg-blue-50 px-2 py-0.5 text-[10px] font-semibold text-blue-700">
              ⭐ MEGO CLUB MEMBER
            </span>
            <div className="mt-3 flex items-center justify-between rounded-lg bg-indigo-50 px-3 py-2 text-xs">
              <span>
                Điểm tích lũy
                <br />
                <b className="text-blue-700">
                  {points.toLocaleString("vi-VN")} pts
                </b>
              </span>
              <Link className="text-blue-700" to="/customer/loyalty">
                Xem ví›
              </Link>
            </div>
          </div>
        </div>
        <nav
          aria-label="Tài khoản"
          className="rounded-2xl border border-slate-100 bg-white p-2 shadow-sm"
        >
          {links.map(([label, path]) => (
            <NavLink
              key={path}
              to={path}
              className={({ isActive }) =>
                `mb-1 block rounded-lg px-3 py-2 text-xs ${isActive ? "border-l-2 border-blue-600 bg-blue-50 font-semibold text-blue-700" : "text-slate-600 hover:bg-slate-50"}`
              }
            >
              {label}
            </NavLink>
          ))}
          <button
            type="button"
            onClick={() => {
              dispatch(logout());
              navigate("/login");
            }}
            className="block w-full border-t border-slate-100 px-3 py-3 text-left text-xs text-red-600"
          >
            ↪ Đăng xuất
          </button>
        </nav>
        <div className="rounded-2xl bg-gradient-to-br from-blue-50 to-indigo-100 p-4 text-xs">
          <b>◉ Hỗ trợ riêng 24/7</b>
          <p className="mt-1 text-slate-600">
            Chuyên viên hỗ trợ dành cho thành viên.
          </p>
          <strong className="mt-2 block text-lg text-blue-700">
            1900 1234
          </strong>
        </div>
      </aside>
      <div className="md:hidden">
        <nav
          aria-label="Tài khoản"
          className="flex gap-2 overflow-x-auto rounded-xl bg-white p-2 shadow-sm"
        >
          {links.map(([label, path]) => (
            <NavLink
              key={path}
              to={path}
              className={({ isActive }) =>
                `whitespace-nowrap rounded-lg px-3 py-2 text-xs ${isActive ? "bg-blue-50 font-semibold text-blue-700" : "text-slate-600"}`
              }
            >
              {label}
            </NavLink>
          ))}
        </nav>
      </div>
      <section className="min-w-0">{children}</section>
    </main>
  );
}
export const panelClass =
  "rounded-2xl border border-slate-100 bg-white p-5 shadow-sm";
