import React, { useEffect, useRef } from "react";

// ══════════════════════════════════════════════════════════════════════════════
// NEW YEAR LOGIN HERO — Khu vực bên trái (Đỏ & Gold)
// ══════════════════════════════════════════════════════════════════════════════

export interface NewYearLoginHeroProps {
  year?: number;
  title?: string;
  subtitle?: string;
  promoTitle?: string;
  promoDesc?: string;
}

export const NewYearLoginHero: React.FC<NewYearLoginHeroProps> = ({
  year = new Date().getFullYear(),
  title = "Chào mừng bạn trở lại!",
  subtitle = "Năm mới, hành trình mới cùng MEGO",
  promoTitle = "Ưu đãi Năm Mới đặc biệt",
  promoDesc,
}) => {
  const canvasRef = useRef<HTMLCanvasElement>(null);

  // Fireworks / particles animation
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
      x: number; y: number; vx: number; vy: number;
      alpha: number; color: string; size: number;
    }[] = [];

    const resize = () => {
      canvas.width = canvas.offsetWidth;
      canvas.height = canvas.offsetHeight;
    };
    resize();
    window.addEventListener("resize", resize);

    const colors = ["#E8C98A", "#FFFDF8", "#D4AF37", "#F5CBA7", "#FAE3A0"];

    const spawnFirework = () => {
      const cx = Math.random() * canvas.width;
      const cy = Math.random() * canvas.height * 0.6 + canvas.height * 0.1;
      const count = 18 + Math.floor(Math.random() * 14);
      for (let i = 0; i < count; i++) {
        const angle = (i / count) * Math.PI * 2;
        const speed = Math.random() * 2.5 + 1;
        particles.push({
          x: cx, y: cy,
          vx: Math.cos(angle) * speed,
          vy: Math.sin(angle) * speed,
          alpha: 1,
          color: colors[Math.floor(Math.random() * colors.length)],
          size: Math.random() * 2.5 + 1,
        });
      }
    };

    let frame = 0;
    const draw = () => {
      ctx.fillStyle = "rgba(122,13,22,0.18)";
      ctx.fillRect(0, 0, canvas.width, canvas.height);

      frame++;
      if (frame % 60 === 0) spawnFirework();

      for (let i = particles.length - 1; i >= 0; i--) {
        const p = particles[i];
        p.x += p.vx;
        p.y += p.vy;
        p.vy += 0.04; // gravity
        p.alpha -= 0.014;
        if (p.alpha <= 0) { particles.splice(i, 1); continue; }
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2);
        ctx.fillStyle = p.color;
        ctx.globalAlpha = p.alpha;
        ctx.fill();
        ctx.globalAlpha = 1;
      }

      animationId = requestAnimationFrame(draw);
    };
    // Initial fireworks
    setTimeout(spawnFirework, 500);
    setTimeout(spawnFirework, 1200);
    draw();

    return () => {
      cancelAnimationFrame(animationId);
      window.removeEventListener("resize", resize);
    };
  }, []);

  return (
    <div
      className="relative w-full h-full min-h-[580px] lg:min-h-[660px] rounded-3xl overflow-hidden flex flex-col select-none"
      style={{ background: "linear-gradient(135deg, #7A0D16 0%, #B51525 48%, #DC1F32 100%)" }}
    >
      {/* Fireworks canvas */}
      <canvas
        ref={canvasRef}
        className="absolute inset-0 w-full h-full pointer-events-none z-10"
      />

      {/* Stars background */}
      <div className="absolute inset-0 z-5">
        {Array.from({ length: 30 }).map((_, i) => (
          <div
            key={i}
            className="absolute rounded-full bg-[#FFFDF8] christmas-star"
            style={{
              width: `${Math.random() * 2 + 1}px`,
              height: `${Math.random() * 2 + 1}px`,
              left: `${Math.random() * 100}%`,
              top: `${Math.random() * 60}%`,
              opacity: Math.random() * 0.6 + 0.2,
            }}
          />
        ))}
      </div>

      {/* Logo MEGO */}
      <div className="absolute top-6 left-6 z-30">
        <div className="flex items-center gap-2">
          <div className="w-8 h-8 rounded-lg flex items-center justify-center shadow-lg" style={{ background: "#D4AF37" }}>
            <span className="text-[#0a0818] font-black text-sm">M</span>
          </div>
          <span className="font-black text-[#E8C98A] text-lg tracking-tight">MEGO</span>
        </div>
      </div>

      {/* Nội dung chính */}
      <div className="relative z-20 flex-1 flex flex-col items-center justify-center px-6 py-8 pt-16">
        {/* Số đếm ngược */}
        <div className="text-center mb-6">
          <div
            className="text-7xl lg:text-8xl font-black tracking-tight"
            style={{
              color: "#E8C98A",
              textShadow: "0 0 40px rgba(232,201,138,0.5), 0 0 80px rgba(232,201,138,0.2)",
              fontFamily: "'Playfair Display', Georgia, serif",
            }}
          >
            {year}
          </div>
          <div
            className="text-sm font-bold tracking-[0.3em] uppercase mt-1"
            style={{ color: "rgba(232,201,138,0.7)" }}
          >
            Happy New Year
          </div>
        </div>

        {/* Bong bóng champagne */}
        <div className="flex items-center justify-center gap-4 mb-6">
          <span className="text-4xl" style={{ filter: "drop-shadow(0 0 8px rgba(232,201,138,0.5))" }}>🥂</span>
          <div className="text-center">
            <p
              className="text-xl font-black"
              style={{ color: "#FFFDF8", fontFamily: "'Playfair Display', Georgia, serif" }}
            >
              {title}
            </p>
            <p className="text-xs mt-1" style={{ color: "rgba(255,253,248,0.6)" }}>
              {subtitle}
            </p>
          </div>
          <span className="text-4xl" style={{ filter: "drop-shadow(0 0 8px rgba(232,201,138,0.5))" }}>🎆</span>
        </div>

        {/* Các card đếm ngược / highlight */}
        <div className="grid grid-cols-3 gap-3 w-full max-w-xs">
          {[
            { label: "Khách sạn", value: "50K+", icon: "🏨" },
            { label: "Quốc gia", value: "80+", icon: "🌏" },
            { label: "Du khách", value: "500K+", icon: "✈️" },
          ].map((item) => (
            <div
              key={item.label}
              className="rounded-xl p-3 text-center border"
              style={{
                background: "rgba(232,201,138,0.08)",
                borderColor: "rgba(232,201,138,0.2)",
              }}
            >
              <div className="text-lg">{item.icon}</div>
              <div className="text-sm font-black" style={{ color: "#E8C98A" }}>
                {item.value}
              </div>
              <div className="text-[9px] font-medium" style={{ color: "rgba(255,253,248,0.5)" }}>
                {item.label}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Footer */}
      <div
        className="relative z-20 mx-4 mb-4 p-3 rounded-2xl border flex items-center gap-3"
        style={{
          background: "rgba(232,201,138,0.08)",
          borderColor: "rgba(232,201,138,0.2)",
        }}
      >
        <span className="text-xl">🎉</span>
        <div className="flex-1 min-w-0">
          <p className="text-xs font-bold" style={{ color: "#E8C98A" }}>
            {promoTitle}
          </p>
          <p className="text-[10px]" style={{ color: "rgba(255,253,248,0.5)" }}>
            {promoDesc ?? `Giảm đến 50% cho kỳ nghỉ đầu năm ${year}`}
          </p>
        </div>
        <span
          className="text-[10px] font-bold px-2 py-0.5 rounded-lg text-[#0a0818] shrink-0"
          style={{ background: "#E8C98A" }}
        >
          NEW
        </span>
      </div>
    </div>
  );
};

export default NewYearLoginHero;
