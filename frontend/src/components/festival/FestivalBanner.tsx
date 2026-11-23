import React, { useEffect, useState } from "react";
import { useTheme } from "../../contexts/ThemeContext";

const FestivalBanner: React.FC = () => {
  const { currentEvent } = useTheme();
  const [visible, setVisible] = useState(true);

  // Ẩn dây trang trí khi cuộn trang xuống quá 60px để giao diện gọn gàng
  useEffect(() => {
    const onScroll = () => setVisible(window.scrollY < 60);
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  if (!visible) return null;

  // Lấy icon hoặc hình dáng đèn theo sự kiện
  const getOrnament = (index: number) => {
    switch (currentEvent.id) {
      case "tet": {
        const tetIcons = ["🏮", "🧧", "🌸", "🏮", "💰", "🌼"];
        return { emoji: tetIcons[index % tetIcons.length], color: "#FF1744" };
      }
      case "valentine": {
        const heartIcons = ["💖", "💝", "💕", "❤️", "🌹"];
        return { emoji: heartIcons[index % heartIcons.length], color: "#FF4081" };
      }
      case "women_day": {
        const flowerIcons = ["🌷", "💐", "🌸", "🌹", "✨"];
        return { emoji: flowerIcons[index % flowerIcons.length], color: "#BA68C8" };
      }
      case "summer": {
        const summerIcons = ["⭐", "🐚", "🏖️", "🌺", "🍹"];
        return { emoji: summerIcons[index % summerIcons.length], color: "#FFB703" };
      }
      case "halloween": {
        const halloIcons = ["🎃", "🦇", "👻", "🕷️", "🍬"];
        return { emoji: halloIcons[index % halloIcons.length], color: "#FF6D00" };
      }
      case "mid_autumn": {
        const autumnIcons = ["🏮", "🥮", "🌕", "🐇", "✨"];
        return { emoji: autumnIcons[index % autumnIcons.length], color: "#FFD700" };
      }
      case "liberation": {
        const libIcons = ["⭐", "🇻🇳", "🎈", "🎉", "✨"];
        return { emoji: libIcons[index % libIcons.length], color: "#D50000" };
      }
      case "new_year":
      case "christmas":
      default: {
        const xmasBulbs = ["#FF3B30", "#FFD700", "#34C759", "#007AFF", "#AF52DE", "#FF9500"];
        return { color: xmasBulbs[index % xmasBulbs.length] };
      }
    }
  };

  const itemCount = 16;
  const items = Array.from({ length: itemCount });

  return (
    <div
      className="festival-hanging-decor"
      aria-hidden="true"
      style={{
        position: "fixed",
        top: 0,
        left: 0,
        right: 0,
        height: 0,
        zIndex: 9998,
        pointerEvents: "none",
      }}
    >
      <div
        style={{
          position: "absolute",
          top: 0,
          left: 0,
          right: 0,
          display: "flex",
          justifyContent: "space-around",
          alignItems: "flex-start",
          padding: "0 12px",
          overflow: "hidden",
        }}
      >
        {items.map((_, i) => {
          const item = getOrnament(i);
          const delay = (i * 0.16) % 1.5;
          const height = 24 + (i % 3) * 10;

          return (
            <div
              key={i}
              style={{
                display: "flex",
                flexDirection: "column",
                alignItems: "center",
                animation: `festivalSwing ${1.8 + (i % 3) * 0.4}s ease-in-out infinite alternate`,
                animationDelay: `${delay}s`,
                transformOrigin: "top center",
              }}
            >
              {/* Wire / Dây treo */}
              <div
                style={{
                  width: "1.5px",
                  height: `${height}px`,
                  background: "linear-gradient(to bottom, rgba(160,130,70,0.7), rgba(200,160,80,0.3))",
                }}
              />

              {/* Ornament body */}
              {item.emoji ? (
                <span
                  style={{
                    fontSize: "16px",
                    filter: `drop-shadow(0 0 6px ${item.color}99)`,
                    animation: `festivalGlow 1.5s ease-in-out infinite alternate`,
                    animationDelay: `${delay}s`,
                    userSelect: "none",
                  }}
                >
                  {item.emoji}
                </span>
              ) : (
                /* Glowing bulb for Christmas/NewYear/Default */
                <div
                  style={{
                    width: "13px",
                    height: "17px",
                    borderRadius: "50% 50% 45% 45%",
                    background: item.color,
                    boxShadow: `0 0 10px 4px ${item.color}88, 0 0 20px 8px ${item.color}33`,
                    animation: `festivalGlow 1.2s ease-in-out infinite alternate`,
                    animationDelay: `${delay * 0.6}s`,
                  }}
                />
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default FestivalBanner;
