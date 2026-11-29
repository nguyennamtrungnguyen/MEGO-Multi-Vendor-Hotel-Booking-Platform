import React, { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { CircleMarker, MapContainer, Popup, TileLayer, Tooltip } from "react-leaflet";
import type { LatLngBoundsExpression, LatLngTuple } from "leaflet";
import "leaflet/dist/leaflet.css";
import { HotelsService } from "../../../../services/hotels.service";
import type { HotelItem } from "../../../../types/accommodation";

type ResolvedHotelPoint = {
  hotel: HotelItem;
  lat: number;
  lng: number;
  source: "address" | "stored";
};

const DEFAULT_CENTER: LatLngTuple = [16.047079, 108.20623];
const GEOCODE_CACHE = new Map<string, LatLngTuple | null>();

const hasValidCoords = (lat?: number, lng?: number) =>
  typeof lat === "number" &&
  typeof lng === "number" &&
  Number.isFinite(lat) &&
  Number.isFinite(lng) &&
  !(lat === 0 && lng === 0);

const formatPrice = (price: number) =>
  new Intl.NumberFormat("vi-VN").format(price) + "₫";

const geocodeAddress = async (query: string): Promise<LatLngTuple | null> => {
  const cached = GEOCODE_CACHE.get(query);
  if (cached !== undefined) return cached;

  try {
    const url = `https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&countrycodes=vn&q=${encodeURIComponent(query)}`;
    const res = await fetch(url, {
      headers: {
        Accept: "application/json",
      },
    });
    if (!res.ok) {
      GEOCODE_CACHE.set(query, null);
      return null;
    }
    const data = (await res.json()) as Array<{ lat: string; lon: string }>;
    if (!Array.isArray(data) || data.length === 0) {
      GEOCODE_CACHE.set(query, null);
      return null;
    }
    const lat = Number(data[0].lat);
    const lng = Number(data[0].lon);
    if (!hasValidCoords(lat, lng)) {
      GEOCODE_CACHE.set(query, null);
      return null;
    }
    const point: LatLngTuple = [lat, lng];
    GEOCODE_CACHE.set(query, point);
    return point;
  } catch {
    GEOCODE_CACHE.set(query, null);
    return null;
  }
};

const delay = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

export const MeGoRadarSection: React.FC = () => {
  const [hotels, setHotels] = useState<HotelItem[]>([]);
  const [points, setPoints] = useState<ResolvedHotelPoint[]>([]);
  const [loadingHotels, setLoadingHotels] = useState(true);
  const [resolving, setResolving] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setLoadingHotels(true);
    HotelsService.fetchFeaturedHotels()
      .then((data) => {
        if (cancelled) return;
        const list = Array.isArray(data) ? data.slice(0, 8) : [];
        setHotels(list);
      })
      .catch(() => {
        if (!cancelled) setHotels([]);
      })
      .finally(() => {
        if (!cancelled) setLoadingHotels(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    let cancelled = false;
    const resolvePoints = async () => {
      if (hotels.length === 0) {
        setPoints([]);
        return;
      }
      setResolving(true);
      const resolved: ResolvedHotelPoint[] = [];

      for (let i = 0; i < hotels.length; i++) {
        if (cancelled) return;
        const hotel = hotels[i];
        const queries = [
          [hotel.address, hotel.city, "Việt Nam"].filter(Boolean).join(", "),
          [hotel.name, hotel.address, hotel.city, "Việt Nam"].filter(Boolean).join(", "),
        ].filter((q, idx, arr) => q && arr.indexOf(q) === idx);

        let point: LatLngTuple | null = null;
        for (const q of queries) {
          point = await geocodeAddress(q);
          if (point) break;
          if (cancelled) return;
        }

        if (point) {
          resolved.push({ hotel, lat: point[0], lng: point[1], source: "address" });
        } else if (hasValidCoords(hotel.location?.lat, hotel.location?.lng)) {
          resolved.push({
            hotel,
            lat: hotel.location!.lat,
            lng: hotel.location!.lng,
            source: "stored",
          });
        }

        if (!cancelled) setPoints([...resolved]);
        if (i < hotels.length - 1) await delay(1100);
      }

      if (!cancelled) setResolving(false);
    };

    resolvePoints();
    return () => {
      cancelled = true;
    };
  }, [hotels]);

  const bounds = useMemo<LatLngBoundsExpression | undefined>(() => {
    if (points.length === 0) return undefined;
    const lats = points.map((p) => p.lat);
    const lngs = points.map((p) => p.lng);
    return [
      [Math.min(...lats), Math.min(...lngs)],
      [Math.max(...lats), Math.max(...lngs)],
    ];
  }, [points]);

  const addressCheckedCount = points.filter((p) => p.source === "address").length;

  return (
    <section
      aria-label="MeGo Radar bản đồ vị trí"
      className="py-12 sm:py-16 border-y transition-colors duration-200"
      style={{
        backgroundColor: "var(--bg-surface)",
        borderColor: "var(--border-default)",
      }}
    >
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-center">
          {/* Left Content */}
          <div className="lg:col-span-6 space-y-5">
            <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-teal-50 text-[#00A389] text-xs font-bold uppercase tracking-wider">
              <span className="w-2 h-2 rounded-full bg-[#00A389] animate-ping" />
              Công nghệ MeGo Radar
            </div>

            <h2 className="text-2xl sm:text-4xl font-extrabold text-gray-900 tracking-tight leading-snug">
              Tìm khách sạn gần bãi biển &amp; trung tâm thuận tiện
            </h2>

            <p className="text-sm sm:text-base text-gray-600 leading-relaxed">
              Bản đồ MeGo Radar hiển thị vị trí khách sạn dựa trên địa chỉ thực tế
              (từ dữ liệu khách sạn) và đối chiếu qua bản đồ để xác định tọa độ
              chính xác, giúp bạn hình dung khoảng cách và khu vực lưu trú rõ ràng hơn.
            </p>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-2">
              <div className="p-3.5 rounded-2xl bg-gray-50 border border-gray-100 flex items-start gap-3">
                <div className="w-8 h-8 rounded-xl bg-blue-100 text-[#1677FF] flex items-center justify-center shrink-0 text-sm font-bold">
                  📍
                </div>
                <div>
                  <h4 className="text-xs font-bold text-gray-900">Định vị theo địa chỉ</h4>
                  <p className="text-[11px] text-gray-500 mt-0.5">
                    Ưu tiên tọa độ được xác định từ địa chỉ khách sạn
                  </p>
                </div>
              </div>

              <div className="p-3.5 rounded-2xl bg-gray-50 border border-gray-100 flex items-start gap-3">
                <div className="w-8 h-8 rounded-xl bg-teal-100 text-[#00A389] flex items-center justify-center shrink-0 text-sm font-bold">
                  🗺️
                </div>
                <div>
                  <h4 className="text-xs font-bold text-gray-900">Bản đồ trực quan</h4>
                  <p className="text-[11px] text-gray-500 mt-0.5">
                    Xem vị trí và thông tin nhanh ngay trên bản đồ
                  </p>
                </div>
              </div>
            </div>

            <div className="text-xs text-gray-500">
              {loadingHotels && "Đang tải danh sách khách sạn..."}
              {!loadingHotels && resolving && "Đang xác định vị trí theo địa chỉ..."}
              {!loadingHotels && !resolving && points.length > 0 && (
                <>
                  Đã xác định {points.length} vị trí
                  {addressCheckedCount > 0 ? ` (${addressCheckedCount} vị trí theo địa chỉ)` : ""}.
                </>
              )}
              {!loadingHotels && !resolving && points.length === 0 && "Chưa có dữ liệu vị trí để hiển thị."}
            </div>
          </div>

          {/* Right Map */}
          <div className="lg:col-span-6 relative">
            <div className="relative rounded-3xl overflow-hidden border border-gray-200/80 shadow-lg bg-slate-100 aspect-[4/3]">
              <MapContainer
                center={points.length > 0 ? [points[0].lat, points[0].lng] : DEFAULT_CENTER}
                zoom={points.length > 0 ? 12 : 6}
                bounds={bounds}
                boundsOptions={{ padding: [28, 28] }}
                scrollWheelZoom={false}
                className="h-full w-full"
              >
                <TileLayer
                  attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
                  url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
                />

                {points.map((point, index) => {
                  const primary = index === 0;
                  return (
                    <CircleMarker
                      key={point.hotel.id}
                      center={[point.lat, point.lng]}
                      radius={primary ? 10 : 8}
                      pathOptions={{
                        color: primary ? "#1677FF" : "#00A389",
                        fillColor: primary ? "#1677FF" : "#00A389",
                        fillOpacity: 0.95,
                        weight: 2,
                      }}
                    >
                      <Tooltip direction="top" offset={[0, -8]} opacity={1}>
                        <div className="text-xs font-semibold">{point.hotel.name}</div>
                        <div className="text-[11px]">{point.hotel.city}</div>
                      </Tooltip>
                      <Popup>
                        <div className="space-y-1 min-w-[180px]">
                          <p className="font-semibold text-sm">{point.hotel.name}</p>
                          <p className="text-xs text-gray-700">{point.hotel.address}</p>
                          <p className="text-xs text-gray-600">
                            {point.hotel.city}
                            {point.hotel.ratingText ? ` • ${point.hotel.ratingText}` : ""}
                          </p>
                          {point.hotel.pricePerNight > 0 && (
                            <p className="text-xs font-bold text-[#1677FF]">
                              Từ {formatPrice(point.hotel.pricePerNight)}/đêm
                            </p>
                          )}
                          <p className="text-[11px] text-gray-500">
                            Vị trí: {point.source === "address" ? "xác định theo địa chỉ" : "theo tọa độ lưu trữ"}
                          </p>
                          <Link
                            to={`/hotels/${encodeURIComponent(point.hotel.slug || point.hotel.id)}`}
                            className="inline-block pt-1 text-xs font-semibold text-[#1677FF] hover:underline"
                          >
                            Xem khách sạn &rarr;
                          </Link>
                        </div>
                      </Popup>
                    </CircleMarker>
                  );
                })}
              </MapContainer>

              <div className="absolute top-3 left-3 right-3 z-[1000] pointer-events-none">
                <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-white/95 backdrop-blur text-xs font-semibold text-gray-800 shadow border border-gray-200">
                  <span className="w-2.5 h-2.5 rounded-full bg-green-500" />
                  <span>MeGo Radar</span>
                  <span className="text-gray-500">
                    {resolving ? "Đang đối chiếu địa chỉ..." : `Đã hiển thị ${points.length} khách sạn`}
                  </span>
                </div>
              </div>

              <div className="absolute bottom-3 left-3 right-3 z-[1000] pointer-events-none">
                <div className="flex items-center justify-between gap-2 px-3 py-2 rounded-xl bg-white/95 backdrop-blur text-xs shadow border border-gray-200">
                  <span className="text-gray-700">
                    Vị trí ưu tiên xác định theo địa chỉ trong dữ liệu khách sạn
                  </span>
                  <Link
                    to="/hotels"
                    className="font-bold text-[#1677FF] hover:underline pointer-events-auto shrink-0"
                  >
                    Xem tất cả &rarr;
                  </Link>
                </div>
              </div>

              {!loadingHotels && !resolving && points.length === 0 && (
                <div className="absolute inset-0 z-[900] flex items-center justify-center bg-white/70 backdrop-blur-[1px]">
                  <div className="px-4 py-3 rounded-xl bg-white shadow border border-gray-200 text-sm text-gray-700">
                    Không xác định được vị trí khách sạn từ địa chỉ hiện có.
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
};

export default MeGoRadarSection;
