import React, { useState } from "react";
import { useTheme } from "../../contexts/ThemeContext";

const FestivalNoticeBar: React.FC = () => {
  const { currentEvent } = useTheme();
  const [dismissed, setDismissed] = useState(false);

  if (dismissed) return null;

  return (
    <aside
      role="region"
      aria-label="Thông báo sự kiện và khuyến mãi"
      className="festival-notice-bar"
      style={{
        position: "relative",
        width: "100%",
        background: currentEvent.bannerGrad,
        backgroundSize: "200% 100%",
        animation: "festivalSlideGrad 5s linear infinite",
        color: "#FFFFFF",
        textAlign: "center",
        padding: "8px 48px 8px 16px",
        fontSize: "13px",
        fontWeight: 600,
        letterSpacing: "0.02em",
        zIndex: 9997,
        boxShadow: "0 2px 10px rgba(0,0,0,0.35)",
        overflow: "visible",
      }}
    >
      {/* Shimmer light effect */}
      <span
        aria-hidden="true"
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(105deg, transparent 30%, rgba(255,255,255,0.2) 50%, transparent 70%)",
          backgroundSize: "200% 100%",
          animation: "festivalShimmer 3s linear infinite",
          pointerEvents: "none",
        }}
      />

      {/* Main Bar Content */}
      <div className="relative inline-flex items-center gap-2 sm:gap-3 flex-wrap justify-center text-center">
      
        {/* Festival animated icon left */}
        <span
          className="text-base select-none"
          style={{ animation: "festivalBounce 1.6s ease-in-out infinite", display: "inline-block" }}
          aria-hidden="true"
        >
          {currentEvent.icons.left}
        </span>

        {/* Event tag */}
        <span
          className="px-2 py-0.5 rounded-md font-extrabold text-[11.5px] uppercase tracking-wider"
          style={{
            backgroundColor: currentEvent.accentColor,
            color: "#1A0A00",
            boxShadow: "0 1px 4px rgba(0,0,0,0.25)",
          }}
        >
          {currentEvent.tag}
        </span>

        {/* Event Title & Promo message */}
        <span className="text-white font-medium drop-shadow-xs">
          <span>{currentEvent.name}: </span>
          <span className="text-[#FFEB3B] font-bold underline decoration-dotted underline-offset-2">
            {currentEvent.discountText}
          </span>
        </span>

        {/* Festival animated icon right */}
        <span
          className="text-base select-none"
          style={{ animation: "festivalBounce 1.6s ease-in-out 0.4s infinite", display: "inline-block" }}
          aria-hidden="true"
        >
          {currentEvent.icons.right}
        </span>
      </div>

      {/* Dismiss / Close button */}
      <button
        type="button"
        onClick={() => setDismissed(true)}
        aria-label="Đóng thanh thông báo"
        title="Đóng thông báo"
        className="absolute right-2.5 top-1/2 -translate-y-1/2 w-6 h-6 rounded-full bg-black/30 hover:bg-black/60 text-white/90 hover:text-white flex items-center justify-center text-sm font-bold border border-white/20 transition-all cursor-pointer"
      >
        ✕
      </button>
    </aside>
  );
};

export default FestivalNoticeBar;
