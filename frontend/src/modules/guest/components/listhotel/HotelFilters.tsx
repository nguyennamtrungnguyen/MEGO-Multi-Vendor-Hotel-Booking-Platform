import React, { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { SlidersHorizontal, MapPin } from "../../../../components/common/Icons";
import type {
  HotelFilterState,
  PropertyType,
} from "../../../../types/accommodation";

interface HotelFiltersProps {
  filters: HotelFilterState;
  onChange: (filters: HotelFilterState) => void;
  onReset: () => void;
  className?: string;
  totalActiveCount?: number;
}

const STAR_ITEMS = [
  { stars: 5, count: 64 },
  { stars: 4, count: 112 },
  { stars: 3, count: 86 },
  { stars: 2, count: 42 },
  { stars: 1, count: 24 },
];

const RATING_ITEMS = [
  { threshold: 4.5, labelKey: "hotels.filters.rating9", count: 78 },
  { threshold: 4.0, labelKey: "hotels.filters.rating8", count: 145 },
  { threshold: 3.5, labelKey: "hotels.filters.rating7", count: 210 },
];

const AMENITY_ITEMS = [
  { value: "Hồ bơi", labelKey: "hotels.filters.amenityPool", icon: "🏊" },
  { value: "Bữa sáng miễn phí", labelKey: "hotels.filters.amenityBreakfast", icon: "🍽️" },
  { value: "Giáp biển", labelKey: "hotels.filters.amenityBeach", icon: "🏖️" },
  { value: "Đưa đón sân bay", labelKey: "hotels.filters.amenityAirport", icon: "🚗" },
  { value: "Cho phép hủy miễn phí", labelKey: "hotels.filters.amenityFreeCancel", icon: "🛡️" },
  { value: "Wifi 500Mbps", labelKey: "hotels.filters.amenityWifi", icon: "📶" },
  { value: "Spa & Massage", labelKey: "hotels.filters.amenitySpa", icon: "💆" },
];

const PROPERTY_TYPES_ITEMS: { labelKey: string; value: PropertyType; count: number }[] = [
  { labelKey: "hotels.filters.typeHotel", value: "hotel", count: 180 },
  { labelKey: "hotels.filters.typeResort", value: "resort", count: 45 },
  { labelKey: "hotels.filters.typeHomestay", value: "homestay", count: 38 },
  { labelKey: "hotels.filters.typeApartment", value: "apartment", count: 35 },
  { labelKey: "hotels.filters.typeVilla", value: "villa", count: 30 },
];

const PRICE_MIN = 0;
const PRICE_MAX = 15000000;
const PRICE_STEP = 50000;

const LOCATION_AREAS = [
  { labelKey: "hotels.filters.areaMyKhe", count: 142 },
  { labelKey: "hotels.filters.areaCenter", count: 96 },
  { labelKey: "hotels.filters.areaSonTra", count: 48 },
  { labelKey: "hotels.filters.areaNguHanhSon", count: 42 },
];

export const HotelFilters: React.FC<HotelFiltersProps> = ({
  filters,
  onChange,
  onReset,
  className = "",
  totalActiveCount = 0,
}) => {
  const { t, i18n } = useTranslation();
  const locale = i18n.language === "en" ? "en-US" : "vi-VN";
  const [minPriceInput, setMinPriceInput] = useState<number>(
    filters.minPrice ?? 1000000
  );
  const [maxPriceInput, setMaxPriceInput] = useState<number>(
    filters.maxPrice ?? 6500000
  );

  useEffect(() => {
    setMinPriceInput(filters.minPrice ?? 1000000);
    setMaxPriceInput(filters.maxPrice ?? 6500000);
  }, [filters.minPrice, filters.maxPrice]);

  const handleStarToggle = (star: number) => {
    const exists = filters.stars.includes(star);
    const updated = exists
      ? filters.stars.filter((s) => s !== star)
      : [...filters.stars, star];
    onChange({ ...filters, stars: updated });
  };

  const handleRatingSelect = (threshold: number) => {
    const nextVal = filters.ratingThreshold === threshold ? undefined : threshold;
    onChange({ ...filters, ratingThreshold: nextVal });
  };

  const handlePropertyTypeToggle = (type: PropertyType) => {
    const exists = filters.propertyTypes.includes(type);
    const updated = exists
      ? filters.propertyTypes.filter((t) => t !== type)
      : [...filters.propertyTypes, type];
    onChange({ ...filters, propertyTypes: updated });
  };

  const handleAmenityToggle = (amenity: string) => {
    const exists = filters.amenities.includes(amenity);
    const updated = exists
      ? filters.amenities.filter((a) => a !== amenity)
      : [...filters.amenities, amenity];
    onChange({ ...filters, amenities: updated });
  };

  const handlePolicyToggle = (policy: string) => {
    const exists = filters.policies.includes(policy);
    const updated = exists
      ? filters.policies.filter((p) => p !== policy)
      : [...filters.policies, policy];
    onChange({ ...filters, policies: updated });
  };

  const handlePriceApply = (min: number, max: number) => {
    const safeMin = Math.min(Math.max(min, PRICE_MIN), PRICE_MAX);
    const safeMax = Math.min(Math.max(max, PRICE_MIN), PRICE_MAX);
    const nextMin = Math.min(safeMin, safeMax);
    const nextMax = Math.max(safeMin, safeMax);

    setMinPriceInput(nextMin);
    setMaxPriceInput(nextMax);
    onChange({
      ...filters,
      minPrice: nextMin,
      maxPrice: nextMax,
      priceRange: undefined,
    });
  };

  const handleMinPriceSlider = (value: number) => {
    handlePriceApply(Math.min(value, maxPriceInput), maxPriceInput);
  };

  const handleMaxPriceSlider = (value: number) => {
    handlePriceApply(minPriceInput, Math.max(value, minPriceInput));
  };

  const minSliderPercent = ((minPriceInput - PRICE_MIN) / (PRICE_MAX - PRICE_MIN)) * 100;
  const maxSliderPercent = ((maxPriceInput - PRICE_MIN) / (PRICE_MAX - PRICE_MIN)) * 100;
  const activeMin = Math.min(minSliderPercent, maxSliderPercent);
  const activeMax = Math.max(minSliderPercent, maxSliderPercent);

  return (
    <div className={`space-y-5 text-slate-800 ${className}`}>
      {/* ── 1. Header: Title & Reset ───────────────────────────────────── */}
      <div className="flex items-center justify-between pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <SlidersHorizontal className="w-4 h-4 text-[#1677FF]" />
          <h3 className="text-sm font-bold text-slate-900">{t("hotels.filters.title")}</h3>
          {totalActiveCount > 0 && (
            <span className="w-4.5 h-4.5 px-1 rounded-full bg-[#1677FF] text-white text-[10px] font-bold flex items-center justify-center">
              {totalActiveCount}
            </span>
          )}
        </div>
        <button
          type="button"
          onClick={onReset}
          className="text-xs text-[#1677FF] hover:text-blue-700 font-semibold hover:underline"
        >
          {t("hotels.filters.clearAll")}
        </button>
      </div>

      {/* ── 2. Interactive Map Mini Card (Exact match with reference image) ── */}
      <Link
        to="/hotels?view=map"
        className="block relative rounded-2xl overflow-hidden group border border-blue-200/80 shadow-xs hover:shadow-md transition-all"
      >
        <div className="h-24 bg-gradient-to-r from-blue-100 via-sky-100 to-indigo-100 flex items-center justify-center relative overflow-hidden">
          {/* Map Grid Pattern */}
          <div
            className="absolute inset-0 opacity-30"
            style={{
              backgroundImage: "radial-gradient(#1677FF 1px, transparent 1px)",
              backgroundSize: "12px 12px",
            }}
          />
          <div className="relative z-10 flex flex-col items-center text-center p-2">
            <div className="w-8 h-8 rounded-full bg-[#1677FF] text-white flex items-center justify-center shadow-md mb-1 group-hover:scale-110 transition-transform">
              <MapPin className="w-4 h-4" />
            </div>
            <span className="text-xs font-bold text-slate-900">
              {t("hotels.filters.viewOnMap")}
            </span>
            <span className="text-[10px] text-slate-500 font-medium">
              {t("hotels.filters.hotelLocations")}
            </span>
          </div>
        </div>
      </Link>

      {/* ── 3. Khoảng giá / đêm ────────────────────────────────────────── */}
      <div className="pt-2">
        <div className="flex items-center justify-between mb-3">
          <h4 className="text-xs font-bold text-slate-900">
            {t("hotels.filters.pricePerNight")}
          </h4>
          <span className="text-[10px] font-bold text-blue-600 bg-blue-50 px-2 py-0.5 rounded">
            VND
          </span>
        </div>

        {/* Dual slider */}
        <div className="relative h-8 mb-2">
          <div className="absolute inset-x-0 top-1/2 h-2 -translate-y-1/2 bg-slate-200 rounded-full">
            <div
              className="absolute h-2 bg-[#1677FF] rounded-full"
              style={{
                left: `${activeMin}%`,
                width: `${Math.max(activeMax - activeMin, 0)}%`,
              }}
            />
          </div>

          <input
            type="range"
            min={PRICE_MIN}
            max={PRICE_MAX}
            step={PRICE_STEP}
            value={minPriceInput}
            onChange={(e) => handleMinPriceSlider(Number(e.target.value))}
            className="absolute inset-x-0 top-1/2 -translate-y-1/2 w-full appearance-none bg-transparent accent-[#1677FF] [&::-webkit-slider-thumb]:pointer-events-auto [&::-webkit-slider-runnable-track]:pointer-events-none"
            aria-label="Giá tối thiểu"
          />
          <input
            type="range"
            min={PRICE_MIN}
            max={PRICE_MAX}
            step={PRICE_STEP}
            value={maxPriceInput}
            onChange={(e) => handleMaxPriceSlider(Number(e.target.value))}
            className="absolute inset-x-0 top-1/2 -translate-y-1/2 w-full appearance-none bg-transparent accent-[#1677FF] [&::-webkit-slider-thumb]:pointer-events-auto [&::-webkit-slider-runnable-track]:pointer-events-none"
            aria-label="Giá tối đa"
          />
        </div>
        <div className="flex justify-between text-[10px] text-slate-400 mb-3">
          <span>{PRICE_MIN.toLocaleString(locale)} ₫</span>
          <span>{PRICE_MAX.toLocaleString(locale)} ₫</span>
        </div>

        {/* Min / Max Input Boxes */}
        <div className="grid grid-cols-2 gap-2">
          <div className="p-2 rounded-xl border border-slate-200 bg-slate-50/60">
            <span className="text-[9px] uppercase font-bold text-slate-400 block mb-0.5">
              {t("hotels.filters.min")}
            </span>
            <input
              type="text"
              value={minPriceInput.toLocaleString(locale) + "đ"}
              onChange={(e) => {
                const val = parseInt(e.target.value.replace(/\D/g, ""), 10) || 0;
                handlePriceApply(val, maxPriceInput);
              }}
              className="w-full text-xs font-bold text-slate-900 bg-transparent focus:outline-none"
            />
          </div>
          <div className="p-2 rounded-xl border border-slate-200 bg-slate-50/60">
            <span className="text-[9px] uppercase font-bold text-slate-400 block mb-0.5">
              {t("hotels.filters.max")}
            </span>
            <input
              type="text"
              value={maxPriceInput.toLocaleString(locale) + "đ"}
              onChange={(e) => {
                const val = parseInt(e.target.value.replace(/\D/g, ""), 10) || 10000000;
                handlePriceApply(minPriceInput, val);
              }}
              className="w-full text-xs font-bold text-slate-900 bg-transparent focus:outline-none"
            />
          </div>
        </div>
      </div>

      {/* ── 4. Hạng sao ────────────────────────────────────────────────── */}
      <div className="pt-4 border-t border-slate-100">
        <h4 className="text-xs font-bold text-slate-900 mb-2.5">
          {t("hotels.filters.starsTitle")}
        </h4>
        <div className="space-y-2">
          {STAR_ITEMS.map((item) => {
            const isChecked = filters.stars.includes(item.stars);
            return (
              <label
                key={item.stars}
                className="flex items-center justify-between text-xs text-slate-700 hover:text-slate-900 cursor-pointer select-none"
              >
                <div className="flex items-center gap-2.5">
                  <input
                    type="checkbox"
                    checked={isChecked}
                    onChange={() => handleStarToggle(item.stars)}
                    className="w-4 h-4 rounded text-[#1677FF] border-slate-300 focus:ring-blue-400 cursor-pointer"
                  />
                  <div className="flex items-center gap-0.5 text-amber-400">
                    {Array.from({ length: item.stars }).map((_, i) => (
                      <span key={i} className="text-xs">★</span>
                    ))}
                  </div>
                  <span className="text-xs text-slate-800 font-medium">{t("hotels.filters.starLabel", { stars: item.stars })}</span>
                </div>
                <span className="text-[11px] text-slate-400">({item.count})</span>
              </label>
            );
          })}
        </div>
      </div>

      {/* ── 5. Điểm đánh giá ────────────────────────────────────────────── */}
      <div className="pt-4 border-t border-slate-100">
        <h4 className="text-xs font-bold text-slate-900 mb-2.5">
          {t("hotels.filters.ratingTitle")}
        </h4>
        <div className="space-y-2">
          {RATING_ITEMS.map((item) => {
            const isChecked = filters.ratingThreshold === item.threshold;
            return (
              <label
                key={item.threshold}
                className="flex items-center justify-between text-xs text-slate-700 hover:text-slate-900 cursor-pointer select-none"
              >
                <div className="flex items-center gap-2.5">
                  <input
                    type="radio"
                    name="rating-radio"
                    checked={isChecked}
                    onChange={() => handleRatingSelect(item.threshold)}
                    className="w-4 h-4 text-[#1677FF] border-slate-300 focus:ring-blue-400 cursor-pointer"
                  />
                  <span className={`text-xs ${isChecked ? "font-bold text-[#1677FF]" : "text-slate-800"}`}>
                    {t(item.labelKey)}
                  </span>
                </div>
                <span className="text-[10px] font-bold text-blue-700 bg-blue-50 px-1.5 py-0.5 rounded">
                  {item.count}
                </span>
              </label>
            );
          })}
        </div>
      </div>

      {/* ── 6. Tiện nghi phổ biến ───────────────────────────────────────── */}
      <div className="pt-4 border-t border-slate-100">
        <h4 className="text-xs font-bold text-slate-900 mb-2.5">
          {t("hotels.filters.amenitiesTitle")}
        </h4>
        <div className="space-y-2">
          {AMENITY_ITEMS.map((item) => {
            const isChecked = filters.amenities.includes(item.value);
            return (
              <label
                key={item.value}
                className="flex items-center gap-2.5 text-xs text-slate-700 hover:text-slate-900 cursor-pointer select-none"
              >
                <input
                  type="checkbox"
                  checked={isChecked}
                  onChange={() => handleAmenityToggle(item.value)}
                  className="w-4 h-4 rounded text-[#1677FF] border-slate-300 focus:ring-blue-400 cursor-pointer"
                />
                <span className="text-sm shrink-0">{item.icon}</span>
                <span className={isChecked ? "font-semibold text-slate-900" : "text-slate-700"}>
                  {t(item.labelKey)}
                </span>
              </label>
            );
          })}
        </div>
      </div>

      {/* ── 7. Loại hình lưu trú ────────────────────────────────────────── */}
      <div className="pt-4 border-t border-slate-100">
        <h4 className="text-xs font-bold text-slate-900 mb-2.5">
          {t("hotels.filters.propertyTypeTitle")}
        </h4>
        <div className="space-y-2">
          {PROPERTY_TYPES_ITEMS.map((item) => {
            const isChecked = filters.propertyTypes.includes(item.value);
            return (
              <label
                key={item.value}
                className="flex items-center justify-between text-xs text-slate-700 hover:text-slate-900 cursor-pointer select-none"
              >
                <div className="flex items-center gap-2.5">
                  <input
                    type="checkbox"
                    checked={isChecked}
                    onChange={() => handlePropertyTypeToggle(item.value)}
                    className="w-4 h-4 rounded text-[#1677FF] border-slate-300 focus:ring-blue-400 cursor-pointer"
                  />
                  <span className={isChecked ? "font-semibold text-slate-900" : "text-slate-700"}>
                    {t(item.labelKey)}
                  </span>
                </div>
                <span className="text-[11px] text-slate-400">({item.count})</span>
              </label>
            );
          })}
        </div>
      </div>

      {/* ── 8. Khu vực / Bãi biển ───────────────────────────────────────── */}
      <div className="pt-4 border-t border-slate-100">
        <h4 className="text-xs font-bold text-slate-900 mb-2.5">
          {t("hotels.filters.areaTitle")}
        </h4>
        <div className="space-y-2">
          {LOCATION_AREAS.map((item, idx) => (
            <label
              key={idx}
              className="flex items-center justify-between text-xs text-slate-700 hover:text-slate-900 cursor-pointer select-none"
            >
              <div className="flex items-center gap-2.5">
                <input
                  type="checkbox"
                  defaultChecked={idx === 0}
                  className="w-4 h-4 rounded text-[#1677FF] border-slate-300 focus:ring-blue-400 cursor-pointer"
                />
                <span className="text-slate-700">{t(item.labelKey)}</span>
              </div>
              <span className="text-[11px] text-slate-400">{item.count}</span>
            </label>
          ))}
        </div>
      </div>

      {/* ── 9. Chính sách thanh toán ────────────────────────────────────── */}
      <div className="pt-4 border-t border-slate-100">
        <h4 className="text-xs font-bold text-slate-900 mb-2.5">
          {t("hotels.filters.policyTitle")}
        </h4>
        <div className="space-y-2">
          <label className="flex items-center gap-2.5 text-xs text-slate-700 hover:text-slate-900 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={filters.policies.includes("pay-at-hotel")}
              onChange={() => handlePolicyToggle("pay-at-hotel")}
              className="w-4 h-4 rounded text-[#1677FF] border-slate-300 focus:ring-blue-400 cursor-pointer"
            />
            <span>{t("hotels.filters.payAtHotel")}</span>
          </label>
          <label className="flex items-center gap-2.5 text-xs text-slate-700 hover:text-slate-900 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={filters.policies.includes("free-cancellation")}
              onChange={() => handlePolicyToggle("free-cancellation")}
              className="w-4 h-4 rounded text-[#1677FF] border-slate-300 focus:ring-blue-400 cursor-pointer"
            />
            <span>{t("hotels.filters.freeCancellation")}</span>
          </label>
        </div>
      </div>
    </div>
  );
};

export default HotelFilters;
