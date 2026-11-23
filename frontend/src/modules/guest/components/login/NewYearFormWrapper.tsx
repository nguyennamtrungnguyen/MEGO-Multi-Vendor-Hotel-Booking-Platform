import React, { useEffect, useRef } from "react";
import { Link } from "react-router-dom";
import { useTheme } from "../../../../contexts/ThemeContext";

// ══════════════════════════════════════════════════════════════════════════════
// NEW YEAR FORM WRAPPER — Khu vực bên phải (Đỏ Rượu & Vàng Hoàng Kim)
// Tối ưu tương phản tuyệt đối cho cả Chế độ Sáng & Tối (Light & Dark Mode)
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

const getUpcomingYear = () => {
  const now = new Date();
  return now.getMonth() >= 10 ? now.getFullYear() + 1 : now.getFullYear();
};

export const NewYearFormWrapper: React.FC<NewYearFormWrapperProps> = ({
  children,
  title = "Đăng nhập",
  subtitle,
  badgeText,
  registerLink = "/register",
  showRegisterLink = true,
  year,
  linkPrompt = "Chưa có tài khoản?",
  linkText = "Đăng ký ngay",
  linkTo,
  footerText,
}) => {
  const finalLinkTo = linkTo ?? registerLink;
  const currentYear = year ?? getUpcomingYear();
  const { isDark } = useTheme();
  const canvasRef = useRef<HTMLCanvasElement>(null);

  // Hiệu ứng bụi vàng & pháo hoa kim tuyến bay nhẹ trên nền
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const prefersReduced =
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (prefersReduced) return;

    let animationId: number;
    const sparks: {
      x: number;
      y: number;
      r: number;
      speedY: number;
      speedX: number;
      opacity: number;
      color: string;
      twinkle: number;
    }[] = [];

    const resize = () => {
      canvas.width = canvas.offsetWidth;
      canvas.height = canvas.offsetHeight;
    };
    resize();
    window.addEventListener("resize", resize);

    const goldPalette = ["#FFD700", "#E8C98A", "#FFF8DC", "#F5CBA7", "#FFE4B5"];

    for (let i = 0; i < 40; i++) {
      sparks.push({
        x: Math.random() * (canvas.width || 600),
        y: Math.random() * (canvas.height || 800),
        r: Math.random() * 2 + 0.6,
        speedY: -(Math.random() * 0.45 + 0.15),
        speedX: (Math.random() - 0.5) * 0.35,
        opacity: Math.random() * 0.6 + 0.2,
        color: goldPalette[Math.floor(Math.random() * goldPalette.length)],
        twinkle: Math.random() * Math.PI * 2,
      });
    }

    const draw = () => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      sparks.forEach((s) => {
        s.twinkle += 0.05;
        const currentOpacity = Math.max(0.1, s.opacity + Math.sin(s.twinkle) * 0.2);

        ctx.beginPath();
        ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2);
        ctx.fillStyle = s.color;
        ctx.globalAlpha = currentOpacity;
        ctx.fill();
        ctx.globalAlpha = 1;

        s.y += s.speedY;
        s.x += s.speedX;

        if (s.y < -5) {
          s.y = canvas.height + 5;
          s.x = Math.random() * canvas.width;
        }
        if (s.x > canvas.width + 5) s.x = -5;
        if (s.x < -5) s.x = canvas.width + 5;
      });
      animationId = requestAnimationFrame(draw);
    };
    draw();

    return () => {
      cancelAnimationFrame(animationId);
      window.removeEventListener("resize", resize);
    };
  }, []);

  return (
    <div
      className="relative flex flex-col justify-center min-h-full overflow-hidden transition-colors duration-300"
      style={{
        background: isDark
          ? "linear-gradient(160deg, #4A050B 0%, #6B0A12 45%, #2D0306 100%)"
          : "linear-gradient(160deg, #8A0E17 0%, #B51525 45%, #6B0810 100%)",
      }}
    >
      {/* Canvas kim tuyến vàng bay lên */}
      <canvas
        ref={canvasRef}
        className="absolute inset-0 w-full h-full pointer-events-none z-10"
      />

      {/* Họa tiết hoa văn góc vàng kim */}
      <div className="absolute top-0 right-0 w-44 h-44 rounded-full pointer-events-none opacity-20 blur-2xl bg-[#E8C98A]" />
      <div className="absolute bottom-0 left-0 w-40 h-40 rounded-full pointer-events-none opacity-15 blur-2xl bg-[#FFD700]" />

      {/* Dải đèn / ngôi sao vàng treo phía trên */}
      <div className="absolute top-0 left-0 right-0 z-20 pointer-events-none">
        <NewYearGarlandTop />
      </div>

      {/* Form content */}
      <div className="relative z-30 w-full px-5 sm:px-9 lg:px-12 py-8 sm:py-10 flex flex-col justify-center">
        {/* Header New Year */}
        <div className="mb-5 text-center">
          <div
            className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full text-xs font-bold mb-3 border shadow-xs"
            style={{
              background: "rgba(232,201,138,0.18)",
              borderColor: "rgba(232,201,138,0.45)",
            }}
          >
            <span>🎆</span>
            <span style={{ color: "#FFD700" }}>
              {badgeText ?? `Happy New Year ${currentYear}`}
            </span>
            <span>🎆</span>
          </div>
          <h1
            className="text-2xl sm:text-3xl font-black tracking-tight text-white drop-shadow-sm"
            style={{
              fontFamily: "'Playfair Display', Georgia, serif",
              textShadow: "0 2px 12px rgba(0,0,0,0.5), 0 0 25px rgba(232,201,138,0.35)",
            }}
          >
            {title}
          </h1>
          <p
            className="text-xs sm:text-sm mt-1.5 font-medium"
            style={{ color: "rgba(255,253,248,0.85)" }}
          >
            {subtitle ?? (
              <>
                Chào mừng bạn bước vào năm mới cùng{" "}
                <span className="font-extrabold text-[#FFD700]">MEGO</span>.
              </>
            )}
          </p>
        </div>

        {/* Form box — Đảm bảo chữ và nền có độ tương phản cao, chữ sắc nét */}
        <div
          className="rounded-3xl p-5 sm:p-7 shadow-2xl backdrop-blur-md transition-colors newyear-form-box"
          style={{
            background: isDark
              ? "rgba(22, 10, 14, 0.98)"
              : "rgba(255, 253, 248, 0.98)",
            border: "1.5px solid rgba(232, 201, 138, 0.5)",
            boxShadow:
              "0 20px 50px rgba(0,0,0,0.4), 0 0 25px rgba(232, 201, 138, 0.2)",
          }}
        >
          {children}
        </div>

        {/* Register / Login link */}
        {showRegisterLink && (
          <p
            className="text-center text-xs mt-4 font-medium"
            style={{ color: "rgba(255,253,248,0.85)" }}
          >
            {linkPrompt}{" "}
            <Link
              to={finalLinkTo}
              className="font-extrabold hover:underline underline-offset-2 transition-colors ml-1"
              style={{ color: "#FFD700" }}
            >
              {linkText}
            </Link>
          </p>
        )}

        {/* Footer happy new year */}
        <p
          className="text-center text-[10.5px] mt-2 font-medium"
          style={{ color: "rgba(255,253,248,0.6)" }}
        >
          {footerText ?? `🥂 Happy New Year ${currentYear} from MEGO Team`}
        </p>
      </div>
    </div>
  );
};

// ── Dải đèn sao vàng treo phía trên ──
function NewYearGarlandTop() {
  const items = ["⭐", "✨", "🏮", "⭐", "🎉", "⭐", "✨", "🏮", "⭐"];
  return (
    <div className="flex items-center justify-between px-6 py-2 opacity-80">
      {items.map((icon, idx) => (
        <span
          key={idx}
          className="text-xs transform transition-transform hover:scale-125"
          style={{
            animation: "festivalGlow 1.6s ease-in-out infinite alternate",
            animationDelay: `${idx * 0.2}s`,
            filter: "drop-shadow(0 0 6px rgba(255, 215, 0, 0.5))",
          }}
        >
          {icon}
        </span>
      ))}
    </div>
  );
}

export default NewYearFormWrapper;
