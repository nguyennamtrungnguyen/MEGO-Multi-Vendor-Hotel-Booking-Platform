import React from "react";
import { Link } from "react-router-dom";

// ══════════════════════════════════════════════════════════════════════════════
// NEW YEAR FORM WRAPPER — Khu vực bên phải (Đỏ & Gold)
// ══════════════════════════════════════════════════════════════════════════════

export interface NewYearFormWrapperProps {
  children: React.ReactNode;
  title?: string;
  subtitle?: React.ReactNode;
  badgeText?: string;
  registerLink?: string;
  showRegisterLink?: boolean;
  year?: number;
  linkPrompt?: string;
  linkText?: string;
  linkTo?: string;
  footerText?: string;
}

export const NewYearFormWrapper: React.FC<NewYearFormWrapperProps> = ({
  children,
  title = "Đăng nhập",
  subtitle,
  badgeText,
  registerLink = "/register",
  showRegisterLink = true,
  year = new Date().getFullYear(),
  linkPrompt = "Chưa có tài khoản?",
  linkText = "Đăng ký ngay",
  linkTo,
  footerText,
}) => {
  const finalLinkTo = linkTo ?? registerLink;
  return (
    <div
      className="relative flex flex-col justify-center min-h-full overflow-hidden"
      style={{
        background: "linear-gradient(160deg, #A71925 0%, #C51D2E 48%, #7A0D16 100%)",
      }}
    >
      {/* Sparkle dots trang trí */}
      {Array.from({ length: 20 }).map((_, i) => (
        <div
          key={i}
          className="absolute rounded-full christmas-star pointer-events-none"
          style={{
            width: `${Math.random() * 3 + 1}px`,
            height: `${Math.random() * 3 + 1}px`,
            left: `${Math.random() * 100}%`,
            top: `${Math.random() * 100}%`,
            background: "#E8C98A",
            opacity: Math.random() * 0.4 + 0.1,
            animationDelay: `${Math.random() * 3}s`,
          }}
        />
      ))}

      {/* Vòng tròn trang trí */}
      <div
        className="absolute top-10 right-10 w-32 h-32 rounded-full pointer-events-none"
        style={{ background: "radial-gradient(circle, rgba(232,201,138,0.1) 0%, transparent 70%)" }}
      />
      <div
        className="absolute bottom-20 left-6 w-24 h-24 rounded-full pointer-events-none"
        style={{ background: "radial-gradient(circle, rgba(232,201,138,0.08) 0%, transparent 70%)" }}
      />

      {/* Form content */}
      <div className="relative z-10 w-full px-6 sm:px-10 lg:px-12 py-8 sm:py-10 lg:py-12 flex flex-col justify-center">
        {/* Header New Year */}
        <div className="mb-6 text-center">
          <div
            className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full text-xs font-bold mb-3 border"
            style={{ background: "rgba(232,201,138,0.1)", borderColor: "rgba(232,201,138,0.25)" }}
          >
            <span>🎆</span>
            <span style={{ color: "#E8C98A" }}>{badgeText ?? `Happy New Year ${year}`}</span>
            <span>🎆</span>
          </div>
          <h1
            className="text-2xl sm:text-3xl font-black tracking-tight text-white"
            style={{ fontFamily: "'Playfair Display', Georgia, serif", textShadow: "0 0 20px rgba(232,201,138,0.3)" }}
          >
            {title}
          </h1>
          <p className="text-sm mt-1.5" style={{ color: "rgba(255,253,248,0.65)" }}>
            {subtitle ?? (
              <>
                Chào mừng bạn trở lại với{" "}
                <span className="font-bold" style={{ color: "#E8C98A" }}>MEGO</span>.
              </>
            )}
          </p>
        </div>

        {/* Form box */}
        <div
          className="rounded-3xl p-6 sm:p-8 shadow-2xl backdrop-blur-sm"
          style={{
            background: "rgba(255,253,248,0.97)",
            border: "1px solid rgba(232,201,138,0.3)",
          }}
        >
          {children}
        </div>

        {/* Register / Login link */}
        {showRegisterLink && (
          <p className="text-center text-xs mt-4" style={{ color: "rgba(255,253,248,0.5)" }}>
            {linkPrompt}{" "}
            <Link
              to={finalLinkTo}
              className="font-bold hover:underline transition-colors"
              style={{ color: "#E8C98A" }}
            >
              {linkText}
            </Link>
          </p>
        )}

        <p className="text-center text-[10px] mt-3" style={{ color: "rgba(255,253,248,0.25)" }}>
          {footerText ?? `🥂 Happy New Year ${year} from MEGO Team`}
        </p>
      </div>
    </div>
  );
};

export default NewYearFormWrapper;
