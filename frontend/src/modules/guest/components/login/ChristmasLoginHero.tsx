import React, { useEffect, useRef } from "react";

// ══════════════════════════════════════════════════════════════════════════════
// CHRISTMAS LOGIN HERO — Khu vực bên trái Winter Wonderland
// ══════════════════════════════════════════════════════════════════════════════

export interface ChristmasLoginHeroProps {
  title?: string;
  subtitle?: React.ReactNode;
  promoTitle?: string;
  promoDesc?: React.ReactNode;
}

export const ChristmasLoginHero: React.FC<ChristmasLoginHeroProps> = ({
  title = "Chào mừng bạn trở lại!",
  subtitle,
  promoTitle = "🌟 Ưu đãi Giáng Sinh đặc biệt",
  promoDesc,
}) => {
  const canvasRef = useRef<HTMLCanvasElement>(null);

  // Snow animation
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const prefersReduced =
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (prefersReduced) return;

    let animationId: number;
    const snowflakes: {
      x: number;
      y: number;
      r: number;
      speed: number;
      opacity: number;
      drift: number;
    }[] = [];

    const resize = () => {
      canvas.width = canvas.offsetWidth;
      canvas.height = canvas.offsetHeight;
    };
    resize();
    window.addEventListener("resize", resize);

    // Tạo snowflakes
    const count = 55;
    for (let i = 0; i < count; i++) {
      snowflakes.push({
        x: Math.random() * canvas.width,
        y: Math.random() * canvas.height,
        r: Math.random() * 3 + 1,
        speed: Math.random() * 0.6 + 0.2,
        opacity: Math.random() * 0.5 + 0.3,
        drift: (Math.random() - 0.5) * 0.3,
      });
    }

    const draw = () => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      snowflakes.forEach((s) => {
        ctx.beginPath();
        ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(255,253,248,${s.opacity})`;
        ctx.fill();

        s.y += s.speed;
        s.x += s.drift;

        if (s.y > canvas.height + 5) {
          s.y = -5;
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
    <div className="relative w-full h-full min-h-[580px] lg:min-h-[660px] rounded-3xl overflow-hidden flex flex-col bg-[#FFFDF8] select-none">
      {/* Snow canvas overlay */}
      <canvas
        ref={canvasRef}
        className="absolute inset-0 w-full h-full pointer-events-none z-20"
        style={{ opacity: 0.8 }}
      />

      {/* Dây đèn Giáng Sinh phía trên */}
      <div className="relative z-30 flex items-start justify-center px-4 pt-0 overflow-hidden">
        <ChristmasLightsStrip />
      </div>

      {/* Logo MEGO góc trên trái */}
      <div className="absolute top-6 left-6 z-30">
        <div className="flex items-center gap-2">
          <div className="w-8 h-8 rounded-lg bg-[#8F101C] flex items-center justify-center shadow-lg">
            <span className="text-[#E8C98A] font-black text-sm">M</span>
          </div>
          <span className="font-black text-[#8F101C] text-lg tracking-tight">
            MEGO
          </span>
        </div>
      </div>

      {/* Nội dung chính */}
      <div className="relative z-10 flex-1 flex flex-col items-center justify-center px-6 pb-6 pt-16">
        {/* Khung cửa sổ cổ điển */}
        <div className="relative w-full max-w-[300px] mx-auto mb-6">
          {/* Frame ngoài của sổ */}
          <div
            className="relative rounded-t-[120px] overflow-hidden border-[10px] shadow-2xl"
            style={{
              borderColor: "#6B3D2E",
              background: "linear-gradient(180deg, #1a3a5c 0%, #0d2240 60%, #1a4a2e 100%)",
              minHeight: "220px",
            }}
          >
            {/* Vạch dọc giữa cửa sổ */}
            <div
              className="absolute top-0 left-1/2 w-[6px] h-full z-10"
              style={{ background: "#6B3D2E", transform: "translateX(-50%)" }}
            />
            {/* Vạch ngang giữa cửa sổ */}
            <div
              className="absolute top-1/2 left-0 w-full h-[6px] z-10"
              style={{ background: "#6B3D2E", transform: "translateY(-50%)" }}
            />

            {/* Khung cảnh bên trong: trời đêm mùa đông */}
            <div className="absolute inset-0 overflow-hidden">
              {/* Sky gradient */}
              <div
                className="absolute inset-0"
                style={{
                  background:
                    "linear-gradient(180deg, #0a1628 0%, #1a2a4a 40%, #1a3a2e 80%, #0d2a1a 100%)",
                }}
              />

              {/* Stars */}
              {[
                { left: "15%", top: "8%" },
                { left: "30%", top: "5%" },
                { left: "55%", top: "10%" },
                { left: "70%", top: "6%" },
                { left: "85%", top: "12%" },
                { left: "42%", top: "3%" },
                { left: "60%", top: "18%" },
                { left: "20%", top: "20%" },
                { left: "80%", top: "22%" },
              ].map((s, i) => (
                <div
                  key={i}
                  className="christmas-star absolute w-1 h-1 rounded-full bg-[#FFFDF8]"
                  style={{ left: s.left, top: s.top, opacity: 0.7 + (i % 3) * 0.1 }}
                />
              ))}

              {/* Moon */}
              <div
                className="absolute rounded-full bg-[#FFFDF8]"
                style={{
                  width: "22px",
                  height: "22px",
                  top: "10%",
                  right: "18%",
                  boxShadow: "0 0 12px 4px rgba(255,253,248,0.3)",
                }}
              />

              {/* Nhà gỗ phủ tuyết */}
              <div
                className="absolute"
                style={{ bottom: "30%", left: "50%", transform: "translateX(-50%)" }}
              >
                {/* Mái nhà */}
                <div
                  style={{
                    width: 0,
                    height: 0,
                    borderLeft: "40px solid transparent",
                    borderRight: "40px solid transparent",
                    borderBottom: "36px solid #5a3520",
                    position: "relative",
                  }}
                >
                  {/* Tuyết trên mái */}
                  <div
                    style={{
                      position: "absolute",
                      bottom: "-8px",
                      left: "-32px",
                      right: "-32px",
                      height: "10px",
                      background: "#FFFDF8",
                      borderRadius: "4px 4px 0 0",
                    }}
                  />
                </div>
                {/* Thân nhà */}
                <div
                  style={{
                    width: "56px",
                    height: "32px",
                    background: "#7a4530",
                    margin: "0 auto",
                    position: "relative",
                  }}
                >
                  {/* Cửa sổ nhà — ánh đèn vàng ấm */}
                  <div
                    style={{
                      position: "absolute",
                      top: "6px",
                      left: "6px",
                      width: "12px",
                      height: "12px",
                      background: "#E8C98A",
                      borderRadius: "1px",
                      boxShadow: "0 0 8px 3px rgba(232,201,138,0.6)",
                    }}
                  />
                  <div
                    style={{
                      position: "absolute",
                      top: "6px",
                      right: "6px",
                      width: "12px",
                      height: "12px",
                      background: "#E8C98A",
                      borderRadius: "1px",
                      boxShadow: "0 0 8px 3px rgba(232,201,138,0.6)",
                    }}
                  />
                  {/* Cửa nhà */}
                  <div
                    style={{
                      position: "absolute",
                      bottom: 0,
                      left: "50%",
                      transform: "translateX(-50%)",
                      width: "14px",
                      height: "16px",
                      background: "#3a1e10",
                      borderRadius: "6px 6px 0 0",
                    }}
                  />
                </div>
              </div>

              {/* Cây thông bên trái */}
              <PineTreeSmall
                style={{ position: "absolute", bottom: "26%", left: "10%" }}
                scale={0.7}
              />
              {/* Cây thông bên phải */}
              <PineTreeSmall
                style={{ position: "absolute", bottom: "26%", right: "8%" }}
                scale={0.85}
              />
              {/* Cây thông nhỏ xa xa */}
              <PineTreeSmall
                style={{ position: "absolute", bottom: "36%", left: "22%" }}
                scale={0.5}
              />
              <PineTreeSmall
                style={{ position: "absolute", bottom: "36%", right: "18%" }}
                scale={0.5}
              />

              {/* Lớp tuyết phủ dưới */}
              <div
                className="absolute bottom-0 left-0 right-0"
                style={{
                  height: "30%",
                  background:
                    "linear-gradient(180deg, transparent 0%, #FFFDF8 50%)",
                  borderRadius: "50% 50% 0 0 / 20% 20% 0 0",
                }}
              />

              {/* Người tuyết nhỏ */}
              <div
                className="absolute z-10"
                style={{ bottom: "22%", left: "50%", transform: "translateX(20px)" }}
              >
                <SnowmanIcon />
              </div>

              {/* Ánh sáng đèn từ cửa sổ nhà tỏa ra */}
              <div
                className="absolute"
                style={{
                  bottom: "32%",
                  left: "50%",
                  transform: "translateX(-50%)",
                  width: "60px",
                  height: "30px",
                  background: "radial-gradient(ellipse, rgba(232,201,138,0.25) 0%, transparent 70%)",
                  pointerEvents: "none",
                }}
              />
            </div>
          </div>

          {/* Bệ cửa sổ */}
          <div
            className="w-full h-4 rounded-b-lg shadow-lg"
            style={{ background: "#6B3D2E" }}
          />

          {/* Tuyết trên bệ cửa sổ */}
          <div
            className="w-[calc(100%+16px)] -mx-2 h-3 rounded-b-xl"
            style={{
              background: "linear-gradient(180deg, #FFFDF8 0%, #EDE3D2 100%)",
              marginTop: "-2px",
            }}
          />
        </div>

        {/* Lời chào */}
        <div className="text-center space-y-2 mt-2">
          <h2
            className="text-2xl lg:text-3xl font-black tracking-tight"
            style={{ color: "#8F101C", fontFamily: "'Playfair Display', Georgia, serif" }}
          >
            {title}
          </h2>
          <p className="text-sm font-medium" style={{ color: "#5a3a2a" }}>
            {subtitle ?? (
              <>
                Tận hưởng kỳ nghỉ tuyệt vời cùng{" "}
                <span className="font-bold" style={{ color: "#8F101C" }}>
                  MEGO
                </span>
                .
              </>
            )}
          </p>
        </div>

        {/* Các biểu tượng Giáng Sinh trang trí */}
        <div className="flex items-center justify-center gap-6 mt-5">
          <div className="flex flex-col items-center gap-1 opacity-70">
            <span className="text-2xl">🎄</span>
            <span className="text-[9px] font-semibold" style={{ color: "#244C3B" }}>
              Merry
            </span>
          </div>
          <div className="flex flex-col items-center gap-1">
            <span className="text-3xl">⭐</span>
            <span className="text-[9px] font-semibold" style={{ color: "#8F101C" }}>
              Christmas
            </span>
          </div>
          <div className="flex flex-col items-center gap-1 opacity-70">
            <span className="text-2xl">🎁</span>
            <span className="text-[9px] font-semibold" style={{ color: "#244C3B" }}>
              Joy
            </span>
          </div>
        </div>
      </div>

      {/* Footer card */}
      <div
        className="relative z-10 mx-4 mb-4 p-3 rounded-2xl border flex items-center gap-3 shadow-sm"
        style={{
          background: "rgba(232,201,138,0.15)",
          borderColor: "rgba(232,201,138,0.4)",
        }}
      >
        <div
          className="w-8 h-8 rounded-xl flex items-center justify-center font-black text-xs text-white shadow"
          style={{ background: "#8F101C" }}
        >
          M
        </div>
        <div className="flex-1 min-w-0">
          <p className="text-xs font-bold" style={{ color: "#5a1a20" }}>
            {promoTitle}
          </p>
          <p className="text-[10px]" style={{ color: "#7a5a40" }}>
            {promoDesc ?? "Giảm đến 40% cho kỳ nghỉ mùa đông 2024"}
          </p>
        </div>
        <span
          className="text-[10px] font-bold px-2 py-0.5 rounded-lg text-white shrink-0"
          style={{ background: "#244C3B" }}
        >
          HOT
        </span>
      </div>
    </div>
  );
};

// ── Cây thông nhỏ SVG ──
function PineTreeSmall({
  style,
  scale = 1,
}: {
  style?: React.CSSProperties;
  scale?: number;
}) {
  const w = 28 * scale;
  const h = 48 * scale;
  return (
    <div style={{ ...style, width: w, height: h }}>
      <svg viewBox="0 0 28 48" width={w} height={h} fill="none">
        {/* Thân cây */}
        <rect x="11" y="40" width="6" height="8" rx="1" fill="#5a3520" />
        {/* Tầng 1 (dưới) */}
        <polygon points="4,42 14,22 24,42" fill="#244C3B" />
        {/* Tầng 2 (giữa) */}
        <polygon points="6,30 14,14 22,30" fill="#2d6b4a" />
        {/* Tầng 3 (trên) */}
        <polygon points="8,22 14,6 20,22" fill="#3a8a5e" />
        {/* Tuyết */}
        <ellipse cx="4" cy="42" rx="3" ry="1.5" fill="#FFFDF8" opacity="0.9" />
        <ellipse cx="24" cy="42" rx="3" ry="1.5" fill="#FFFDF8" opacity="0.9" />
        <ellipse cx="6" cy="30" rx="2.5" ry="1.2" fill="#FFFDF8" opacity="0.9" />
        <ellipse cx="22" cy="30" rx="2.5" ry="1.2" fill="#FFFDF8" opacity="0.9" />
        {/* Đèn trang trí */}
        <circle cx="10" cy="36" r="1.2" fill="#E8C98A" opacity="0.9" />
        <circle cx="18" cy="34" r="1.2" fill="#A71925" opacity="0.9" />
        <circle cx="12" cy="27" r="1" fill="#E8C98A" opacity="0.9" />
      </svg>
    </div>
  );
}

// ── Người tuyết SVG nhỏ ──
function SnowmanIcon() {
  return (
    <svg viewBox="0 0 24 36" width={18} height={27} fill="none">
      <circle cx="12" cy="10" r="7" fill="#FFFDF8" stroke="#EDE3D2" strokeWidth="0.5" />
      <circle cx="12" cy="25" r="9" fill="#FFFDF8" stroke="#EDE3D2" strokeWidth="0.5" />
      <circle cx="10" cy="8" r="1" fill="#141C2B" />
      <circle cx="14" cy="8" r="1" fill="#141C2B" />
      <path d="M10 11.5 Q12 13 14 11.5" stroke="#141C2B" strokeWidth="0.7" strokeLinecap="round" fill="none" />
      <rect x="9" y="5" width="6" height="2.5" rx="1.2" fill="#8F101C" />
      <circle cx="12" cy="22" r="1" fill="#141C2B" />
      <circle cx="12" cy="25" r="1" fill="#141C2B" />
      <circle cx="12" cy="28" r="1" fill="#141C2B" />
      <line x1="3" y1="23" x2="8" y2="25" stroke="#5a3520" strokeWidth="1" strokeLinecap="round" />
      <line x1="21" y1="23" x2="16" y2="25" stroke="#5a3520" strokeWidth="1" strokeLinecap="round" />
    </svg>
  );
}

// ── Dây đèn Giáng Sinh ──
function ChristmasLightsStrip() {
  const colors = [
    "#E8C98A", "#A71925", "#244C3B", "#E8C98A", "#A71925",
    "#244C3B", "#E8C98A", "#A71925", "#244C3B", "#E8C98A",
    "#A71925", "#244C3B",
  ];
  return (
    <div className="w-full overflow-hidden">
      <svg
        viewBox="0 0 320 28"
        preserveAspectRatio="none"
        className="w-full"
        style={{ height: "28px" }}
      >
        {/* Dây */}
        <path
          d="M0,8 C20,4 40,12 60,8 C80,4 100,12 120,8 C140,4 160,12 180,8 C200,4 220,12 240,8 C260,4 280,12 300,8 C315,5 320,8 320,8"
          stroke="#5a3520"
          strokeWidth="1.5"
          fill="none"
        />
        {/* Bóng đèn */}
        {colors.map((color, i) => {
          const x = (i / (colors.length - 1)) * 300 + 10;
          const baseY = 8 + Math.sin((i / (colors.length - 1)) * Math.PI * 2) * 2;
          return (
            <g key={i}>
              <line x1={x} y1={baseY} x2={x} y2={baseY + 5} stroke="#5a3520" strokeWidth="1" />
              <ellipse
                cx={x}
                cy={baseY + 10}
                rx="4"
                ry="5"
                fill={color}
                className="christmas-light"
                style={{ animationDelay: `${i * 0.15}s` }}
              />
              <ellipse
                cx={x}
                cy={baseY + 10}
                rx="4"
                ry="5"
                fill={color}
                opacity="0.3"
                style={{ filter: "blur(2px)" }}
              />
            </g>
          );
        })}
      </svg>
    </div>
  );
}

export default ChristmasLoginHero;
