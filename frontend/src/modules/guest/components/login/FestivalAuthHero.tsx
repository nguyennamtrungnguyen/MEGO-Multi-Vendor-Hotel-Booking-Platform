import React from "react";
import { useTheme } from "../../../../contexts/ThemeContext";
import { Shield, Clock, Star, Award } from "../../../../components/common/Icons";

export interface FestivalAuthHeroProps {
  title?: string;
  subtitle?: React.ReactNode;
  promoTitle?: string;
  promoDesc?: React.ReactNode;
  isPartner?: boolean;
}

export const FestivalAuthHero: React.FC<FestivalAuthHeroProps> = ({
  title,
  subtitle,
  promoTitle,
  promoDesc,
  isPartner = false,
}) => {
  const { isFestival, currentEvent, dailyInfo } = useTheme();

  // Chọn hình nền phù hợp theo sự kiện
  const getHeroImage = () => {
    if (!isFestival) {
      return "https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=1600&q=85";
    }
    switch (currentEvent.id) {
      case "tet":
        return "https://images.unsplash.com/photo-1544644181-1484b3fdfc62?auto=format&fit=crop&w=1600&q=85";
      case "valentine":
        return "https://images.unsplash.com/photo-1518199266791-5375a83190b7?auto=format&fit=crop&w=1600&q=85";
      case "summer":
        return "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1600&q=85";
      case "halloween":
        return "https://images.unsplash.com/photo-1509557965875-b88c97052f0e?auto=format&fit=crop&w=1600&q=85";
      case "christmas":
      case "new_year":
      default:
        return "https://images.unsplash.com/photo-1542314831-068cd1dbfeeb?auto=format&fit=crop&w=1600&q=85";
    }
  };

  const heroHeading = title ?? (
    isFestival
      ? (isPartner
          ? `Đối tác Đồng hành — ${currentEvent.name}`
          : `${currentEvent.icons.left} ${currentEvent.name}`)
      : (isPartner
          ? "Cổng Đối Tác MeGo Hospitality"
          : "MeGo Khách Sạn & Resort")
  );

  const heroSub = subtitle ?? (
    isFestival
      ? (isPartner
          ? `Gia tăng 200% lượng đặt phòng trong dịp ${currentEvent.name} cùng mạng lưới MeGo Hospitality.`
          : currentEvent.subtitle)
      : (isPartner
          ? "Hệ thống quản trị lưu trú, đồng bộ phòng trống và doanh thu thời gian thực."
          : "Khám phá hàng ngàn điểm lưu trú chuẩn 5 sao với giá tốt nhất mỗi ngày.")
  );

  const heroPromoTitle = promoTitle ?? (
    isFestival
      ? (isPartner
          ? `Ưu đãi Đối tác: ${currentEvent.tag}`
          : `${currentEvent.icons.right} ${currentEvent.discountText}`)
      : (isPartner
          ? "Đồng bộ đa kênh 2 chiều (OTA 2-Way Sync)"
          : "Ưu đãi độc quyền hội viên")
  );

  const heroPromoDesc = promoDesc ?? (
    isFestival
      ? (isPartner
          ? "Kích hoạt hợp đồng điện tử hôm nay — Nhận 0% hoa hồng 30 ngày đầu & huy hiệu Cơ sở Lưu trú Đề cử."
          : `${dailyInfo.greeting} — Đặt phòng ngay để nhận mã giảm giá đặc quyền và tích lũy MeGo Points.`)
      : (isPartner
          ? "Tự động kết nối dữ liệu phòng trống và biểu giá tức thì với hơn 50 kênh đại lý toàn cầu."
          : "Đăng ký tài khoản nhận ngay 500 điểm thưởng và quyền lợi hội viên MeGo Club.")
  );

  return (
    <div className="relative w-full h-full min-h-[580px] lg:min-h-[660px] rounded-3xl overflow-hidden flex flex-col justify-between p-7 sm:p-9 lg:p-10 select-none shadow-xl">
      {/* Background Image */}
      <img
        src={getHeroImage()}
        alt={currentEvent.name}
        className="absolute inset-0 w-full h-full object-cover object-center transform scale-105 transition-transform duration-1000 ease-out"
      />

      {/* Dynamic Gradient Overlay */}
      <div
        className="absolute inset-0 transition-opacity duration-500"
        style={{
          background: `linear-gradient(to top, rgba(10,5,5,0.92) 0%, rgba(15,10,20,0.65) 50%, rgba(20,10,15,0.45) 100%)`,
        }}
      />

      {/* ── Top Floating Badges ── */}
      <div className="relative z-10 flex flex-wrap items-center gap-2">
        <span
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-bold text-white border shadow-sm backdrop-blur-md"
          style={{
            backgroundColor: "rgba(0, 0, 0, 0.4)",
            borderColor: currentEvent.colors.borderColor,
          }}
        >
          <Award className="w-3.5 h-3.5 text-amber-300" />
          <span>{isPartner ? "MeGo Partner Portal" : "MeGo Luxury Hospitality"}</span>
        </span>

        {isFestival ? (
          <span
            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-full text-xs font-extrabold shadow-sm"
            style={{
              backgroundColor: currentEvent.accentColor,
              color: "#1A0A00",
            }}
          >
            <span>{currentEvent.icons.main}</span>
            <span>{currentEvent.tag}</span>
          </span>
        ) : (
          <span className="inline-flex items-center gap-1 px-3 py-1.5 rounded-full text-xs font-semibold bg-white/20 text-white backdrop-blur-md border border-white/25">
            <span>{isPartner ? "OTA B2B Cloud" : "Hệ Thống Đặt Phòng 5 Sao"}</span>
          </span>
        )}
      </div>

      {/* ── Middle Narrative & Event Highlights ── */}
      <div className="relative z-10 space-y-4 my-auto py-6">
        <h2
          className="text-2xl sm:text-3xl lg:text-4xl font-black text-white leading-tight tracking-tight drop-shadow-md"
          style={{ fontFamily: "'Playfair Display', Georgia, serif" }}
        >
          {heroHeading}
        </h2>

        <p className="text-xs sm:text-sm text-slate-100/90 leading-relaxed max-w-lg drop-shadow-xs font-medium">
          {heroSub}
        </p>

        {/* Highlight Banner Box */}
        <div
          className="p-3.5 sm:p-4 rounded-2xl border backdrop-blur-md"
          style={{
            backgroundColor: "rgba(0, 0, 0, 0.45)",
            borderColor: currentEvent.colors.borderColor,
          }}
        >
          <div className="flex items-center gap-2 text-xs font-bold text-[#FFD700]">
            {isFestival && <span>{currentEvent.icons.left}</span>}
            <span>{heroPromoTitle}</span>
          </div>
          <p className="text-[12px] text-white/90 mt-1 leading-normal font-normal">
            {heroPromoDesc}
          </p>
        </div>

        {/* Feature Badges */}
        <div className="flex flex-wrap items-center gap-2.5 pt-1">
          <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-xl bg-white/15 backdrop-blur-md border border-white/20 text-white text-xs font-semibold">
            <Shield className="w-4 h-4 text-emerald-400 shrink-0" />
            <span>Xác thực an toàn 100%</span>
          </div>

          <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-xl bg-white/15 backdrop-blur-md border border-white/20 text-white text-xs font-semibold">
            <Clock className="w-4 h-4 text-amber-300 shrink-0" />
            <span>{isFestival ? "Hỗ trợ 24/7 mùa lễ hội" : "Hỗ trợ kỹ thuật 24/7"}</span>
          </div>
        </div>
      </div>

      {/* ── Bottom Floating Card ── */}
      <div className="relative z-10 p-3.5 rounded-2xl bg-black/45 backdrop-blur-xl border border-white/20 text-white flex items-center justify-between gap-4 shadow-xl">
        <div className="flex items-center gap-3">
          <div
            className="w-12 h-10 rounded-xl flex items-center justify-center font-black text-sm text-white shadow-md"
            style={{ backgroundColor: currentEvent.colors.primary }}
          >
            MeGo
          </div>
          <div>
            <div className="flex items-center gap-1 text-amber-300">
              {Array.from({ length: 5 }).map((_, i) => (
                <Star key={i} className="w-3.5 h-3.5 fill-amber-300" />
              ))}
              <span className="text-white text-xs font-extrabold ml-1">4.9 / 5.0</span>
            </div>
            <p className="text-[11px] text-slate-200 mt-0.5">
              {isPartner ? "Hơn 2,500 đối tác tin tưởng" : "Hơn 500,000+ đêm nghỉ đã hoàn tất"}
            </p>
          </div>
        </div>

        <span
          className="px-2.5 py-1 rounded-lg text-[10.5px] font-bold border"
          style={{
            backgroundColor: "rgba(34, 197, 94, 0.3)",
            borderColor: "rgba(34, 197, 94, 0.6)",
            color: "#86EFAC",
          }}
        >
          ✓ Đã xác minh
        </span>
      </div>
    </div>
  );
};

export default FestivalAuthHero;
