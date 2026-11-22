import React, { useEffect, useRef } from "react";
import { useTheme } from "../../contexts/ThemeContext";

// Interface chung cho tất cả các loại hạt animation
interface AnimatableParticle {
  update: (canvasWidth: number, canvasHeight: number) => void;
  draw: (ctx: CanvasRenderingContext2D) => void;
}

// 1. Pháo hoa nổ
class FireworkSpark {
  x: number;
  y: number;
  vx: number;
  vy: number;
  alpha: number;
  color: string;
  radius: number;

  constructor(x: number, y: number, color: string) {
    this.x = x;
    this.y = y;
    const angle = Math.random() * Math.PI * 2;
    const speed = Math.random() * 4.5 + 1.2;
    this.vx = Math.cos(angle) * speed;
    this.vy = Math.sin(angle) * speed;
    this.alpha = 1;
    this.color = color;
    this.radius = Math.random() * 2.2 + 1;
  }

  update() {
    this.x += this.vx;
    this.y += this.vy;
    this.vy += 0.06; // trọng lực
    this.alpha -= 0.016;
    this.vx *= 0.98;
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.globalAlpha = Math.max(0, this.alpha);
    ctx.fillStyle = this.color;
    ctx.beginPath();
    ctx.arc(this.x, this.y, this.radius, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }
}

// 2. Bông tuyết mùa đông
class SnowflakeItem implements AnimatableParticle {
  x: number;
  y: number;
  r: number;
  speed: number;
  wind: number;
  alpha: number;

  constructor(w: number, h: number) {
    this.x = Math.random() * w;
    this.y = Math.random() * h;
    this.r = Math.random() * 2.8 + 1;
    this.speed = Math.random() * 1.2 + 0.4;
    this.wind = Math.random() * 0.5 - 0.25;
    this.alpha = Math.random() * 0.5 + 0.3;
  }

  update(w: number, h: number) {
    this.y += this.speed;
    this.x += this.wind;
    if (this.y > h + 10) {
      this.y = -10;
      this.x = Math.random() * w;
    }
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.globalAlpha = this.alpha;
    ctx.fillStyle = "#FFFFFF";
    ctx.beginPath();
    ctx.arc(this.x, this.y, this.r, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }
}

// 3. Cánh hoa mai / hoa đào
class PetalItem implements AnimatableParticle {
  x: number;
  y: number;
  size: number;
  speed: number;
  angle: number;
  spin: number;
  osc: number;
  color: string;

  constructor(w: number, h: number, colors: string[]) {
    this.x = Math.random() * w;
    this.y = Math.random() * h;
    this.size = Math.random() * 7 + 4;
    this.speed = Math.random() * 1.4 + 0.6;
    this.angle = Math.random() * 360;
    this.spin = (Math.random() - 0.5) * 0.05;
    this.osc = Math.random() * 5;
    this.color = colors[Math.floor(Math.random() * colors.length)];
  }

  update(w: number, h: number) {
    this.y += this.speed;
    this.x += Math.sin(this.osc) * 0.8;
    this.osc += 0.02;
    this.angle += this.spin;
    if (this.y > h + 15) {
      this.y = -15;
      this.x = Math.random() * w;
    }
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.translate(this.x, this.y);
    ctx.rotate(this.angle);
    ctx.globalAlpha = 0.7;
    ctx.fillStyle = this.color;
    ctx.beginPath();
    ctx.ellipse(0, 0, this.size, this.size * 0.55, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }
}

// 4. Trái tim tình nhân
class HeartItem implements AnimatableParticle {
  x: number;
  y: number;
  size: number;
  speed: number;
  osc: number;
  color: string;
  alpha: number;

  constructor(w: number, h: number, colors: string[]) {
    this.x = Math.random() * w;
    this.y = Math.random() * h;
    this.size = Math.random() * 10 + 6;
    this.speed = Math.random() * 0.9 + 0.4;
    this.osc = Math.random() * 5;
    this.color = colors[Math.floor(Math.random() * colors.length)];
    this.alpha = Math.random() * 0.5 + 0.35;
  }

  update(w: number, h: number) {
    this.y -= this.speed;
    this.x += Math.sin(this.osc) * 0.6;
    this.osc += 0.02;
    if (this.y < -20) {
      this.y = h + 20;
      this.x = Math.random() * w;
    }
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.translate(this.x, this.y);
    ctx.globalAlpha = this.alpha;
    ctx.fillStyle = this.color;
    const s = this.size;
    ctx.beginPath();
    ctx.moveTo(0, s * 0.3);
    ctx.bezierCurveTo(-s * 0.5, -s * 0.3, -s, s * 0.3, 0, s);
    ctx.bezierCurveTo(s, s * 0.3, s * 0.5, -s * 0.3, 0, s * 0.3);
    ctx.fill();
    ctx.restore();
  }
}

// 5. Bong bóng mùa hè
class BubbleItem implements AnimatableParticle {
  x: number;
  y: number;
  r: number;
  speed: number;
  osc: number;

  constructor(w: number, h: number) {
    this.x = Math.random() * w;
    this.y = Math.random() * h;
    this.r = Math.random() * 6 + 3;
    this.speed = Math.random() * 1.1 + 0.5;
    this.osc = Math.random() * 5;
  }

  update(w: number, h: number) {
    this.y -= this.speed;
    this.x += Math.sin(this.osc) * 0.5;
    this.osc += 0.03;
    if (this.y < -15) {
      this.y = h + 15;
      this.x = Math.random() * w;
    }
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.globalAlpha = 0.45;
    ctx.strokeStyle = "#00E5FF";
    ctx.lineWidth = 1.2;
    ctx.fillStyle = "rgba(0, 229, 255, 0.15)";
    ctx.beginPath();
    ctx.arc(this.x, this.y, this.r, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();
    ctx.restore();
  }
}

// 6. Tinh tú / Sao lấp lánh
class StarItem implements AnimatableParticle {
  x: number;
  y: number;
  r: number;
  alpha: number;
  dAlpha: number;

  constructor(w: number, h: number) {
    this.x = Math.random() * w;
    this.y = Math.random() * h;
    this.r = Math.random() * 2 + 0.8;
    this.alpha = Math.random() * 0.6 + 0.2;
    this.dAlpha = (Math.random() * 0.02 + 0.01) * (Math.random() > 0.5 ? 1 : -1);
  }

  update() {
    this.alpha += this.dAlpha;
    if (this.alpha > 0.8 || this.alpha < 0.1) {
      this.dAlpha = -this.dAlpha;
    }
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.globalAlpha = Math.max(0, this.alpha);
    ctx.fillStyle = "#FFD700";
    ctx.beginPath();
    ctx.arc(this.x, this.y, this.r, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }
}

// 7. Lồng đèn / Đom đóm vàng
class LanternItem implements AnimatableParticle {
  x: number;
  y: number;
  r: number;
  speed: number;
  glow: number;
  osc: number;

  constructor(w: number, h: number) {
    this.x = Math.random() * w;
    this.y = Math.random() * h;
    this.r = Math.random() * 3.5 + 1.5;
    this.speed = Math.random() * 0.5 + 0.2;
    this.glow = Math.random() * 10 + 4;
    this.osc = Math.random() * 5;
  }

  update(w: number, h: number) {
    this.y -= this.speed;
    this.x += Math.sin(this.osc) * 0.4;
    this.osc += 0.02;
    if (this.y < -15) {
      this.y = h + 15;
      this.x = Math.random() * w;
    }
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.globalAlpha = 0.65;
    ctx.fillStyle = "#FFD700";
    ctx.shadowColor = "#FFA000";
    ctx.shadowBlur = this.glow;
    ctx.beginPath();
    ctx.arc(this.x, this.y, this.r, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }
}

// 8. Dơi & Hạt Halloween
class BatItem implements AnimatableParticle {
  x: number;
  y: number;
  speedX: number;
  size: number;
  osc: number;

  constructor(w: number, h: number) {
    this.x = Math.random() * w;
    this.y = Math.random() * h;
    this.speedX = Math.random() * 1.5 + 0.5;
    this.size = Math.random() * 6 + 3;
    this.osc = Math.random() * 5;
  }

  update(w: number, h: number) {
    this.x += this.speedX;
    this.y += Math.sin(this.osc) * 0.8;
    this.osc += 0.04;
    if (this.x > w + 20) {
      this.x = -20;
      this.y = Math.random() * (h * 0.7);
    }
  }

  draw(ctx: CanvasRenderingContext2D) {
    ctx.save();
    ctx.translate(this.x, this.y);
    ctx.globalAlpha = 0.55;
    ctx.fillStyle = "#E65100";
    ctx.shadowColor = "#FF6D00";
    ctx.shadowBlur = 6;
    ctx.beginPath();
    ctx.arc(0, 0, this.size * 0.5, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }
}

const FestivalOverlay: React.FC = () => {
  const { currentEvent } = useTheme();
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    let animId: number;
    const mode = currentEvent.overlayMode;

    const resize = () => {
      canvas.width = window.innerWidth;
      canvas.height = window.innerHeight;
    };
    resize();
    window.addEventListener("resize", resize);

    const w = canvas.width;
    const h = canvas.height;

    // Danh sách pháo hoa
    let sparks: FireworkSpark[] = [];
    const FIREWORK_COLORS = [
      "#FFD700", "#FF4500", "#FF1493", "#00E5FF",
      "#76FF03", "#FF9100", "#E040FB", "#FFEA00",
    ];

    const spawnFirework = () => {
      const curW = canvas?.width || 800;
      const curH = canvas?.height || 600;
      const x = Math.random() * curW * 0.8 + curW * 0.1;
      const y = Math.random() * (curH * 0.45) + 60;
      const color = FIREWORK_COLORS[Math.floor(Math.random() * FIREWORK_COLORS.length)];
      const count = Math.floor(Math.random() * 45 + 35);
      for (let i = 0; i < count; i++) {
        sparks.push(new FireworkSpark(x, y, color));
      }
    };

    let fwTimer: ReturnType<typeof setInterval> | null = null;
    if (mode === "fireworks_snow") {
      spawnFirework();
      fwTimer = setInterval(() => {
        spawnFirework();
        if (Math.random() > 0.6) setTimeout(spawnFirework, 350);
      }, 2200);
    }

    // Danh sách hạt nền
    const floatingItems: AnimatableParticle[] = [];

    if (mode === "fireworks_snow") {
      for (let i = 0; i < 65; i++) {
        floatingItems.push(new SnowflakeItem(w, h));
      }
    } else if (mode === "petals") {
      const petalColors = currentEvent.id === "tet"
        ? ["#FFD700", "#FFC107", "#FF69B4", "#FFB6C1", "#FF1493"]
        : ["#FF80AB", "#F8BBD0", "#E1BEE7", "#BA68C8", "#FF4081"];
      for (let i = 0; i < 45; i++) {
        floatingItems.push(new PetalItem(w, h, petalColors));
      }
    } else if (mode === "hearts") {
      const heartColors = ["#FF4081", "#E91E63", "#FF80AB", "#F48FB1", "#D81B60"];
      for (let i = 0; i < 35; i++) {
        floatingItems.push(new HeartItem(w, h, heartColors));
      }
    } else if (mode === "bubbles") {
      for (let i = 0; i < 40; i++) {
        floatingItems.push(new BubbleItem(w, h));
      }
    } else if (mode === "stars") {
      for (let i = 0; i < 50; i++) {
        floatingItems.push(new StarItem(w, h));
      }
    } else if (mode === "lanterns") {
      for (let i = 0; i < 45; i++) {
        floatingItems.push(new LanternItem(w, h));
      }
    } else if (mode === "bats") {
      for (let i = 0; i < 30; i++) {
        floatingItems.push(new BatItem(w, h));
      }
    }

    // Render loop
    const animate = () => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);

      const curW = canvas.width;
      const curH = canvas.height;

      // Cập nhật và vẽ hạt nền
      for (let i = 0; i < floatingItems.length; i++) {
        floatingItems[i].update(curW, curH);
        floatingItems[i].draw(ctx);
      }

      // Cập nhật và vẽ pháo hoa
      if (sparks.length > 0) {
        sparks = sparks.filter((s) => s.alpha > 0);
        for (let i = 0; i < sparks.length; i++) {
          sparks[i].update();
          sparks[i].draw(ctx);
        }
      }

      animId = requestAnimationFrame(animate);
    };

    animate();

    return () => {
      cancelAnimationFrame(animId);
      if (fwTimer) clearInterval(fwTimer);
      window.removeEventListener("resize", resize);
    };
  }, [currentEvent.id, currentEvent.overlayMode]);

  return (
    <canvas
      ref={canvasRef}
      className="fixed inset-0 pointer-events-none z-[9999]"
      style={{ opacity: 0.82 }}
      aria-hidden="true"
    />
  );
};

export default FestivalOverlay;
