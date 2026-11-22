import React, { useEffect, useRef } from "react";
import { Link } from "react-router-dom";
import { useTheme } from "../../../../contexts/ThemeContext";

// ══════════════════════════════════════════════════════════════════════════════
// CHRISTMAS FORM WRAPPER — Khu vực bên phải (Burgundy Christmas Login)
// Bọc bên ngoài LoginForm với background và hiệu ứng Giáng Sinh chuẩn đẹp
// ══════════════════════════════════════════════════════════════════════════════

export interface ChristmasFormWrapperProps {
  children: React.ReactNode;
  title?: string;
  subtitle?: React.ReactNode;
  badgeText?: string;
  registerLink?: string;
  showRegisterLink?: boolean;
  linkPrompt?: string;
  linkText?: string;
  linkTo?: string;
  footerText?: string;
}

export const ChristmasFormWrapper: React.FC<ChristmasFormWrapperProps> = ({
  children,
  title = "Đăng nhập",
  subtitle,
  badgeText = "Christmas Special",
  registerLink = "/register",
  showRegisterLink = true,
  linkPrompt = "Chưa có tài khoản?",
  linkText = "Đăng ký ngay",
  linkTo,
  footerText = "🎅 Merry Christmas & Happy New Year from MEGO Team",
}) => {
  const finalLinkTo = linkTo ?? registerLink;
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const { isDark } = useTheme();

  // Hiệu ứng tuyết rơi nhẹ trên khu vực bên phải
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const prefersReduced =
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (prefersReduced) return;

    let animationId: number;
    const flakes: {
      x: number; y: number; r: number; speed: number; opacity: number; drift: number;
    }[] = [];

    const resize = () => {
      canvas.width = canvas.offsetWidth;
      canvas.height = canvas.offsetHeight;
    };
    resize();
    window.addEventListener("resize", resize);

    for (let i = 0; i < 35; i++) {
      flakes.push({
        x: Math.random() * (canvas.width || 600),
        y: Math.random() * (canvas.height || 800),
        r: Math.random() * 2.5 + 0.5,
        speed: Math.random() * 0.5 + 0.15,
        opacity: Math.random() * 0.35 + 0.15,
        drift: (Math.random() - 0.5) * 0.2,
      });
    }

    const draw = () => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      flakes.forEach((s) => {
        ctx.beginPath();
        ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(255,253,248,${s.opacity})`;
        ctx.fill();
        s.y += s.speed;
        s.x += s.drift;
        if (s.y > canvas.height + 5) { s.y = -5; s.x = Math.random() * canvas.width; }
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
          ? "linear-gradient(160deg, #5A0810 0%, #7A101A 45%, #3D0509 100%)"
          : "linear-gradient(160deg, #8F101C 0%, #A71925 45%, #6B0D14 100%)",
      }}
    >
      {/* Snow canvas */}
      <canvas
        ref={canvasRef}
        className="absolute inset-0 w-full h-full pointer-events-none z-10"
      />

      {/* Họa tiết bông tuyết trang trí góc */}
      <SnowflakeDecor className="absolute top-6 right-6 w-20 h-20 opacity-15 z-10 pointer-events-none" />
      <SnowflakeDecor className="absolute bottom-16 left-4 w-16 h-16 opacity-10 z-10 rotate-45 pointer-events-none" />
      <SnowflakeDecor className="absolute top-1/3 left-2 w-12 h-12 opacity-8 z-10 pointer-events-none" />
      <SnowflakeDecor className="absolute bottom-1/3 right-2 w-14 h-14 opacity-10 z-10 rotate-30 pointer-events-none" />

      {/* Cây thông góc trang trí */}
      <div className="absolute bottom-0 right-0 opacity-15 z-10 pointer-events-none">
        <svg viewBox="0 0 60 90" width={60} height={90} fill="none">
          <rect x="23" y="78" width="14" height="12" rx="2" fill="rgba(36,76,59,0.5)" />
          <polygon points="4,82 30,52 56,82" fill="rgba(36,76,59,0.4)" />
          <polygon points="8,62 30,36 52,62" fill="rgba(36,76,59,0.4)" />
          <polygon points="12,44 30,18 48,44" fill="rgba(36,76,59,0.5)" />
          <polygon points="16,28 30,4 44,28" fill="rgba(36,76,59,0.5)" />
        </svg>
      </div>
      <div className="absolute bottom-0 left-0 opacity-12 z-10 pointer-events-none">
        <svg viewBox="0 0 50 75" width={50} height={75} fill="none">
          <rect x="19" y="64" width="12" height="11" rx="2" fill="rgba(36,76,59,0.4)" />
          <polygon points="3,68 25,42 47,68" fill="rgba(36,76,59,0.35)" />
          <polygon points="6,52 25,30 44,52" fill="rgba(36,76,59,0.35)" />
          <polygon points="10,36 25,15 40,36" fill="rgba(36,76,59,0.4)" />
        </svg>
      </div>

      {/* Dây đèn phía trên */}
      <div className="absolute top-0 left-0 right-0 z-20 pointer-events-none">
        <ChristmasLightsTop />
      </div>

      {/* Form content */}
      <div className="relative z-30 w-full px-5 sm:px-9 lg:px-12 py-8 sm:py-10 flex flex-col justify-center">
        {/* Header Christmas */}
        <div className="mb-5 text-center">
          <div
            className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full text-xs font-bold mb-3 shadow-xs"
            style={{
              background: "rgba(232,201,138,0.2)",
              borderColor: "rgba(232,201,138,0.45)",
              border: "1px solid",
            }}
          >
            <span>🎄</span>
            <span style={{ color: "#FFD700" }}>{badgeText}</span>
            <span>🎄</span>
          </div>
          <h1
            className="text-2xl sm:text-3xl font-black tracking-tight text-white drop-shadow-sm"
            style={{
              fontFamily: "'Playfair Display', Georgia, serif",
              textShadow: "0 2px 10px rgba(0,0,0,0.4)",
            }}
          >
            {title}
          </h1>
          <p className="text-xs sm:text-sm mt-1.5 font-medium" style={{ color: "rgba(255,253,248,0.85)" }}>
            {subtitle ?? (
              <>
                Chào mừng bạn trở lại với{" "}
                <span className="font-extrabold text-[#FFD700]">MEGO</span>.
              </>
            )}
          </p>
        </div>

        {/* Form box — Đảm bảo chữ và nền có độ tương phản cao, chữ dễ thấy */}
        <div
          className="rounded-3xl p-5 sm:p-7 shadow-2xl backdrop-blur-md transition-colors christmas-form-box"
          style={{
            background: isDark ? "rgba(18, 12, 14, 0.98)" : "rgba(255, 253, 248, 0.98)",
            border: "1.5px solid rgba(232, 201, 138, 0.45)",
            boxShadow: "0 20px 50px rgba(0,0,0,0.4)",
          }}
        >
          {children}
        </div>

        {/* Register / Login link */}
        {showRegisterLink && (
          <p className="text-center text-xs mt-4 font-medium" style={{ color: "rgba(255,253,248,0.85)" }}>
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

        {/* Footer merry christmas */}
        <p className="text-center text-[10.5px] mt-2 font-medium" style={{ color: "rgba(255,253,248,0.6)" }}>
          {footerText}
        </p>
      </div>
    </div>
  );
};

// ── Bông tuyết trang trí SVG ──
function SnowflakeDecor({ className }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 100 100"
      className={className}
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
    >
      <line x1="50" y1="5" x2="50" y2="95" stroke="white" strokeWidth="3" strokeLinecap="round" />
      <line x1="5" y1="50" x2="95" y2="50" stroke="white" strokeWidth="3" strokeLinecap="round" />
      <line x1="19" y1="19" x2="81" y2="81" stroke="white" strokeWidth="3" strokeLinecap="round" />
      <line x1="81" y1="19" x2="19" y2="81" stroke="white" strokeWidth="3" strokeLinecap="round" />
      {/* Nhánh phụ */}
      <line x1="50" y1="5" x2="38" y2="17" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <line x1="50" y1="5" x2="62" y2="17" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <line x1="50" y1="95" x2="38" y2="83" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <line x1="50" y1="95" x2="62" y2="83" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <line x1="5" y1="50" x2="17" y2="38" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <line x1="5" y1="50" x2="17" y2="62" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <line x1="95" y1="50" x2="83" y2="38" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <line x1="95" y1="50" x2="83" y2="62" stroke="white" strokeWidth="2" strokeLinecap="round" />
      <circle cx="50" cy="50" r="6" fill="white" />
    </svg>
  );
}

// ── Dây đèn phía trên ──
function ChristmasLightsTop() {
  const colors = [
    "#E8C98A", "#FFFDF8", "#244C3B", "#E8C98A", "#FFFDF8",
    "#244C3B", "#E8C98A", "#FFFDF8",
  ];
  return (
    <svg
      viewBox="0 0 400 22"
      preserveAspectRatio="none"
      className="w-full"
      style={{ height: "22px" }}
    >
      <path
        d="M0,6 C30,2 60,10 90,6 C120,2 150,10 180,6 C210,2 240,10 270,6 C300,2 330,10 360,6 C385,3 400,6 400,6"
        stroke="rgba(255,253,248,0.3)"
        strokeWidth="1"
        fill="none"
      />
      {colors.map((color, i) => {
        const x = (i / (colors.length - 1)) * 380 + 10;
        const baseY = 6 + Math.sin((i / (colors.length - 1)) * Math.PI * 2) * 2;
        return (
          <g key={i}>
            <line x1={x} y1={baseY} x2={x} y2={baseY + 4} stroke="rgba(255,253,248,0.3)" strokeWidth="0.8" />
            <ellipse
              cx={x}
              cy={baseY + 8}
              rx="3"
              ry="4"
              fill={color}
              className="christmas-light"
              style={{ animationDelay: `${i * 0.2}s` }}
            />
          </g>
        );
      })}
    </svg>
  );
}

export default ChristmasFormWrapper;
