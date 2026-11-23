import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import CheckCircleOutlineOutlined from "@mui/icons-material/CheckCircleOutlineOutlined";
import HeadsetMicOutlined from "@mui/icons-material/HeadsetMicOutlined";
import { PARTNER_HOTLINE, PARTNER_HOTLINE_HREF, PARTNER_PORTAL_VERSION } from "../../data/partnerMock";
import PartnerBrand from "../layout/PartnerBrand";
import { useTheme } from "../../../../contexts/ThemeContext";

interface PartnerPublicShellProps {
  children: ReactNode;
  /** Nút / link ở góc phải header (VD: "Đăng nhập", "Đăng ký hợp tác") */
  headerAction?: ReactNode;
}

/** Khung chung cho các trang công khai của cổng đối tác: đăng nhập, đăng ký, theo dõi hồ sơ. */
export const PartnerPublicShell = ({ children, headerAction }: PartnerPublicShellProps) => {
  const { isFestival, currentEvent } = useTheme();

  return (
    <div
      className="flex min-h-screen flex-col transition-colors duration-300"
      style={{
        backgroundColor: "var(--bg-page)",
        color: "var(--text-primary)",
      }}
    >
      {/* ── Partner Festival Announcement Bar (khi bật lễ hội) ── */}
      {isFestival && (
        <div
          className="relative py-2 px-4 text-center text-xs font-semibold text-white overflow-hidden shadow-xs"
          style={{
            background: currentEvent.bannerGrad,
            backgroundSize: "200% 100%",
            animation: "festivalSlideGrad 6s linear infinite",
          }}
        >
          <div className="relative z-10 flex items-center justify-center gap-2 flex-wrap">
            <span className="text-sm">{currentEvent.icons.left}</span>
            <span>
              <strong>Chương trình Đối tác {currentEvent.name}:</strong> 0% phí hoa hồng 30 ngày đầu & Hỗ trợ đẩy bán mùa cao điểm!
            </span>
            <span
              className="px-2 py-0.5 rounded-full text-[10.5px] font-extrabold uppercase shadow-xs"
              style={{
                backgroundColor: currentEvent.accentColor,
                color: "#1A0A00",
              }}
            >
              {currentEvent.tag}
            </span>
            <span className="text-sm">{currentEvent.icons.right}</span>
          </div>
        </div>
      )}

      {/* ── Header ── */}
      <header
        className="sticky top-0 z-30 border-b backdrop-blur-md transition-colors"
        style={{
          backgroundColor: "var(--bg-surface)",
          borderColor: isFestival ? currentEvent.colors.borderColor : "var(--border-default)",
        }}
      >
        <div className="mx-auto flex h-16 max-w-[1280px] items-center justify-between gap-4 px-4 sm:px-8">
          <PartnerBrand to="/partner/login" />
          {headerAction}
        </div>
      </header>

      {/* ── Main Content ── */}
      <main className="mx-auto w-full max-w-[1280px] flex-1 px-4 py-6 sm:px-8 sm:py-8">
        {children}
      </main>

      {/* ── Footer ── */}
      <footer
        className="border-t px-4 py-4 text-xs transition-colors"
        style={{
          backgroundColor: "var(--bg-surface)",
          borderColor: "var(--border-default)",
          color: "var(--text-secondary)",
        }}
      >
        <div className="mx-auto flex max-w-[1280px] flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <div className="flex flex-wrap items-center gap-x-6 gap-y-2">
            <span>© {new Date().getFullYear()} MeGo Hospitality Ecosystem.</span>
            <span className="inline-flex items-center gap-1.5 font-medium">
              <CheckCircleOutlineOutlined sx={{ fontSize: 15 }} className="text-emerald-500" />
              Certified OTA 2-Way Synchronization Standard
            </span>
          </div>
          <div className="flex flex-wrap items-center gap-x-5 gap-y-2">
            <Link to="/policies/terms" className="hover:text-[#1677FF] dark:hover:text-amber-400">
              Điều khoản Đối tác MeGo
            </Link>
            <Link to="/policies/privacy" className="hover:text-[#1677FF] dark:hover:text-amber-400">
              Chính sách Bảo mật
            </Link>
            <a
              href={PARTNER_HOTLINE_HREF}
              className="inline-flex items-center gap-1.5 hover:text-[#1677FF] dark:hover:text-amber-400"
            >
              <HeadsetMicOutlined sx={{ fontSize: 15 }} />
              Hotline hỗ trợ đối tác: <strong className="text-[#1677FF] dark:text-amber-400">{PARTNER_HOTLINE}</strong>
            </a>
            <span className="rounded-md bg-slate-100 dark:bg-slate-800 px-2 py-0.5 font-mono text-[11px] text-slate-700 dark:text-slate-300">
              {PARTNER_PORTAL_VERSION}
            </span>
          </div>
        </div>
      </footer>
    </div>
  );
};

export default PartnerPublicShell;
