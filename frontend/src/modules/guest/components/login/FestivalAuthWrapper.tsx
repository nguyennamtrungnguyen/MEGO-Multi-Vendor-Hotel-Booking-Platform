import React from "react";
import { Link } from "react-router-dom";
import { useTheme } from "../../../../contexts/ThemeContext";

export interface FestivalAuthWrapperProps {
  children: React.ReactNode;
  title?: string;
  subtitle?: React.ReactNode;
  badgeText?: string;
  linkPrompt?: string;
  linkText?: string;
  linkTo?: string;
  footerText?: string;
}

export const FestivalAuthWrapper: React.FC<FestivalAuthWrapperProps> = ({
  children,
  title,
  subtitle,
  badgeText,
  linkPrompt = "Chưa có tài khoản?",
  linkText = "Đăng ký ngay",
  linkTo = "/register",
  footerText,
}) => {
  const { currentEvent, isDark, dailyInfo } = useTheme();

  const finalTitle = title ?? (currentEvent.id === "tet" ? "Khai Xuân Đắc Lộc" : "Đăng nhập");
  const finalBadge = badgeText ?? `${currentEvent.icons.left} ${currentEvent.tag} ${currentEvent.icons.right}`;
  const finalFooter = footerText ?? `✨ — Chúc bạn kỳ nghỉ tuyệt vời cùng MEGO`;

  return (
    <div
      className="relative flex flex-col justify-center min-h-full overflow-hidden transition-colors duration-300"
      style={{
        background: isDark
          ? "linear-gradient(160deg, #1A0D00 0%, #120404 45%, #0B111D 100%)"
          : currentEvent.bannerGrad,
      }}
    >
      {/* Decorative ambient spots */}
      <div
        className="absolute top-0 right-0 w-64 h-64 rounded-full pointer-events-none opacity-20 blur-2xl"
        style={{ background: currentEvent.accentColor }}
      />
      <div
        className="absolute bottom-0 left-0 w-64 h-64 rounded-full pointer-events-none opacity-15 blur-2xl"
        style={{ background: currentEvent.colors.primary }}
      />

      {/* Hanging lights / garland decoration top */}
      <div className="absolute top-0 left-0 right-0 h-4 flex justify-around items-center px-4 overflow-hidden pointer-events-none opacity-80 z-20">
        {Array.from({ length: 12 }).map((_, i) => (
          <div
            key={i}
            className="w-2.5 h-2.5 rounded-full"
            style={{
              background: i % 2 === 0 ? currentEvent.accentColor : "#FFFFFF",
              boxShadow: `0 0 8px 2px ${currentEvent.accentColor}`,
              animation: `festivalGlow ${1.2 + (i % 3) * 0.4}s ease-in-out infinite alternate`,
              animationDelay: `${i * 0.15}s`,
            }}
          />
        ))}
      </div>

      {/* Main Content Area */}
      <div className="relative z-30 w-full px-5 sm:px-9 lg:px-11 py-8 sm:py-10 flex flex-col justify-center animate-in fade-in duration-300">
        {/* Header Section */}
        <div className="mb-5 text-center">
          {/* Badge */}
          <div
            className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold mb-2.5 shadow-xs"
            style={{
              background: "rgba(0, 0, 0, 0.35)",
              color: "#FFD700",
              border: "1px solid rgba(255, 215, 0, 0.4)",
            }}
          >
            <span>{finalBadge}</span>
          </div>

          {/* Heading */}
          <h1
            className="text-2xl sm:text-3xl font-black tracking-tight text-white drop-shadow-sm"
            style={{
              fontFamily: "'Playfair Display', Georgia, serif",
              textShadow: "0 2px 10px rgba(0,0,0,0.4)",
            }}
          >
            {finalTitle}
          </h1>

          {/* Subtitle */}
          <p className="text-xs sm:text-sm mt-1 text-white/90 drop-shadow-xs max-w-md mx-auto">
            {subtitle ?? (
              <>
                {dailyInfo.greeting} — Trải nghiệm cùng{" "}
                <span className="font-extrabold text-[#FFD700]">MEGO</span>
              </>
            )}
          </p>
        </div>

        {/* ── Thẻ chứa Form (Form Box): Đảm bảo độ tương phản tuyệt đối giữa nền và chữ ── */}
        <div
          className="rounded-3xl p-5 sm:p-7 shadow-2xl backdrop-blur-md transition-colors"
          style={{
            backgroundColor: isDark ? "rgba(19, 28, 46, 0.98)" : "rgba(255, 255, 255, 0.98)",
            border: `1.5px solid ${currentEvent.colors.borderColor}`,
            boxShadow: isDark
              ? "0 20px 50px rgba(0,0,0,0.6)"
              : "0 20px 50px rgba(15,23,42,0.15)",
          }}
        >
          {children}
        </div>

        {/* Link chuyển trang (Đăng ký / Đăng nhập) */}
        {linkText && (
          <p className="text-center text-xs mt-4 text-white/95 font-medium drop-shadow-xs">
            {linkPrompt}{" "}
            <Link
              to={linkTo}
              className="font-extrabold text-[#FFD700] hover:text-white underline underline-offset-2 transition-colors ml-1"
            >
              {linkText}
            </Link>
          </p>
        )}

        {/* Footer text */}
        <p className="text-center text-[11px] mt-2 text-white/70">
          {finalFooter}
        </p>
      </div>
    </div>
  );
};

export default FestivalAuthWrapper;
