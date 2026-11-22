import React, { useEffect, useRef } from "react";

// ══════════════════════════════════════════════════════════════════════════════
// NEW YEAR LOGIN HERO — Khu vực bên trái (Đỏ Rượu & Vàng Gold Hoàng Kim)
// Hiệu ứng pháo hoa Canvas 60fps & đếm ngược chào năm mới
// ══════════════════════════════════════════════════════════════════════════════

export interface NewYearLoginHeroProps {
  year?: number;
  title?: string;
  subtitle?: React.ReactNode;
  promoTitle?: string;
  promoDesc?: React.ReactNode;
  isPartner?: boolean;
}

const getUpcomingYear = () => {
  const now = new Date();
  return now.getMonth() >= 10 ? now.getFullYear() + 1 : now.getFullYear();
};

export const NewYearLoginHero: React.FC<NewYearLoginHeroProps> = ({
  year,
  title = "Chào mừng bạn trở lại!",
  subtitle = "Năm mới rạng rỡ, mở ra hành trình kỳ nghỉ tuyệt vời cùng MEGO",
  promoTitle = "🎆 Ưu đãi Năm Mới đặc biệt",
  promoDesc,
  isPartner = false,
}) => {
  const currentYear = year ?? getUpcomingYear();
  const canvasRef = useRef<HTMLCanvasElement>(null);

  // Fireworks / particles animation trên canvas
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const prefersReduced =
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (prefersReduced) return;

    let animationId: number;
    const particles: {
      x: number;
      y: number;
      vx: number;
      vy: number;
      alpha: number;
      color: string;
      size: number;
    }[] = [];

    const resize = () => {
      canvas.width = canvas.offsetWidth;
      canvas.height = canvas.offsetHeight;
    };
    resize();
    window.addEventListener("resize", resize);

    const colors = ["#FFD700", "#E8C98A", "#FFFDF8", "#FF6B6B", "#FFA07A", "#FFC107"];

    const spawnFirework = () => {
      const cx = Math.random() * canvas.width;
      const cy = Math.random() * (canvas.height * 0.55) + canvas.height * 0.08;
      const count = 22 + Math.floor(Math.random() * 16);
      for (let i = 0; i < count; i++) {
        const angle = (i / count) * Math.PI * 2;
        const speed = Math.random() * 2.8 + 1.2;
        particles.push({
          x: cx,
          y: cy,
          vx: Math.cos(angle) * speed,
          vy: Math.sin(angle) * speed,
          alpha: 1,
          color: colors[Math.floor(Math.random() * colors.length)],
          size: Math.random() * 2.5 + 1.2,
        });
      }
    };

    let frame = 0;
    const draw = () => {
      ctx.fillStyle = "rgba(74, 5, 11, 0.22)";
      ctx.fillRect(0, 0, canvas.width, canvas.height);

      frame++;
      if (frame % 50 === 0) spawnFirework();

      for (let i = particles.length - 1; i >= 0; i--) {
        const p = particles[i];
        p.x += p.vx;
        p.y += p.vy;
        p.vy += 0.038; // gravity
        p.alpha -= 0.015;
        if (p.alpha <= 0) {
          particles.splice(i, 1);
          continue;
        }
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2);
        ctx.fillStyle = p.color;
        ctx.globalAlpha = p.alpha;
        ctx.fill();
        ctx.globalAlpha = 1;
      }

      animationId = requestAnimationFrame(draw);
    };

    // Pháo hoa chào màn
    setTimeout(spawnFirework, 400);
    setTimeout(spawnFirework, 1000);
    draw();

    return () => {
      cancelAnimationFrame(animationId);
      window.removeEventListener("resize", resize);
    };
  }, []);

  return (
    <div
      className="relative w-full h-full min-h-[580px] lg:min-h-[660px] rounded-3xl overflow-hidden flex flex-col select-none shadow-2xl"
      style={{
        background: "linear-gradient(135deg, #5A0810 0%, #8A0E17 45%, #B51525 100%)",
        border: "1px solid rgba(232, 201, 138, 0.3)",
      }}
    >
      {/* Fireworks canvas */}
      <canvas
        ref={canvasRef}
        className="absolute inset-0 w-full h-full pointer-events-none z-10"
      />

      {/* Ánh sáng vàng trang trí */}
      <div className="absolute top-1/4 left-1/2 -translate-x-1/2 w-80 h-80 rounded-full pointer-events-none opacity-20 blur-3xl bg-[#FFD700]" />

      {/* Logo MEGO */}
      <div className="absolute top-6 left-6 z-30">
        <div className="flex items-center gap-2">
          <div
            className="w-8 h-8 rounded-lg flex items-center justify-center shadow-lg font-black text-sm"
            style={{ background: "#FFD700", color: "#4A050B" }}
          >
            M
          </div>
          <span className="font-black text-[#FFD700] text-lg tracking-tight drop-shadow-sm">
            MEGO
          </span>
          {isPartner && (
            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-white/15 text-[#FFFDF8] border border-white/20">
              PARTNER
            </span>
          )}
        </div>
      </div>

      {/* Nội dung chính */}
      <div className="relative z-20 flex-1 flex flex-col items-center justify-center px-6 py-8 pt-16">
        {/* Số năm hiển thị nổi bật */}
        <div className="text-center mb-5">
          <div
            className="text-7xl lg:text-8xl font-black tracking-tight"
            style={{
              color: "#FFD700",
              textShadow:
                "0 0 40px rgba(255,215,0,0.6), 0 0 80px rgba(232,201,138,0.3)",
              fontFamily: "'Playfair Display', Georgia, serif",
            }}
          >
            {currentYear}
          </div>
          <div
            className="text-xs sm:text-sm font-extrabold tracking-[0.35em] uppercase mt-1"
            style={{ color: "#FFE4B5", textShadow: "0 0 12px rgba(255,215,0,0.4)" }}
          >
            HAPPY NEW YEAR
          </div>
        </div>

        {/* Tiêu đề & Lời chúc */}
        <div className="flex items-center justify-center gap-3 mb-6 max-w-md text-center">
          <span
            className="text-3xl"
            style={{ filter: "drop-shadow(0 0 10px rgba(255,215,0,0.6))" }}
          >
            🥂
          </span>
          <div>
            <p
              className="text-xl sm:text-2xl font-black text-white"
              style={{
                fontFamily: "'Playfair Display', Georgia, serif",
                textShadow: "0 2px 10px rgba(0,0,0,0.4)",
              }}
            >
              {title}
            </p>
            <div
              className="text-xs sm:text-sm mt-1 font-medium leading-relaxed"
              style={{ color: "rgba(255,253,248,0.85)" }}
            >
              {subtitle}
            </div>
          </div>
          <span
            className="text-3xl"
            style={{ filter: "drop-shadow(0 0 10px rgba(255,215,0,0.6))" }}
          >
            🎆
          </span>
        </div>

        {/* Các thẻ thống kê & cam kết nổi bật */}
        <div className="grid grid-cols-3 gap-3 w-full max-w-sm">
          {(isPartner
            ? [
                { label: "Đối tác tin cậy", value: "50K+", icon: "🏨" },
                { label: "Tăng trưởng booking", value: "x2.5", icon: "📈" },
                { label: "Hỗ trợ 24/7", value: "100%", icon: "⭐" },
              ]
            : [
                { label: "Khách sạn & Resort", value: "50K+", icon: "🏨" },
                { label: "Điểm đến quốc tế", value: "80+", icon: "🌏" },
                { label: "Du khách hài lòng", value: "500K+", icon: "✈️" },
              ]
          ).map((item) => (
            <div
              key={item.label}
              className="rounded-2xl p-3 text-center border backdrop-blur-sm transition-transform hover:-translate-y-1"
              style={{
                background: "rgba(255, 255, 255, 0.08)",
                borderColor: "rgba(232, 201, 138, 0.35)",
                boxShadow: "0 4px 15px rgba(0,0,0,0.2)",
              }}
            >
              <div className="text-xl mb-1">{item.icon}</div>
              <div className="text-base font-black text-[#FFD700]">
                {item.value}
              </div>
              <div
                className="text-[10px] font-medium leading-tight mt-0.5"
                style={{ color: "rgba(255,253,248,0.75)" }}
              >
                {item.label}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Thẻ Khuyến mãi / Ưu đãi đầu năm dưới đáy */}
      <div
        className="relative z-20 mx-4 mb-4 p-3.5 rounded-2xl border flex items-center gap-3 backdrop-blur-md shadow-lg"
        style={{
          background: "rgba(0, 0, 0, 0.25)",
          borderColor: "rgba(232, 201, 138, 0.35)",
        }}
      >
        <div
          className="w-9 h-9 rounded-xl flex items-center justify-center font-black text-sm text-[#4A050B] shadow-md shrink-0"
          style={{ background: "#FFD700" }}
        >
          {isPartner ? "OTA" : "M"}
        </div>
        <div className="flex-1 min-w-0">
          <p className="text-xs font-bold text-[#FFD700] truncate">
            {promoTitle}
          </p>
          <div
            className="text-[11px] leading-tight font-medium"
            style={{ color: "rgba(255,253,248,0.8)" }}
          >
            {promoDesc ??
              (isPartner
                ? `0% hoa hồng 30 ngày đầu & hỗ trợ đồng bộ phòng 2 chiều đa kênh dịp Năm Mới ${currentYear}`
                : `Giảm đến 50% & tặng voucher đón năm mới ${currentYear} cho kỳ nghỉ của bạn`)}
          </div>
        </div>
        <span
          className="text-[10px] font-extrabold px-2.5 py-1 rounded-lg text-[#4A050B] shrink-0 shadow-xs"
          style={{ background: "#FFD700" }}
        >
          HOT
        </span>
      </div>
    </div>
  );
};

export default NewYearLoginHero;
