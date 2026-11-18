import { useEffect, useState } from "react";
import { Star, Sparkles } from "../../../../components/common/Icons";
import type { HotelReview } from "../../../../types/accommodation";
import apiClient from "../../../../services/apiClient";

interface HotelReviewsProps {
  hotelId?: string | number;
}

export const HotelReviews = ({ hotelId }: HotelReviewsProps) => {
  const [reviewResponse, setReviewResponse] = useState<{
    hotelId: string;
    reviews: HotelReview[];
    error: string;
  } | null>(null);

  useEffect(() => {
    if (!hotelId) return;
    let active = true;
    const requestHotelId = String(hotelId);
    apiClient.get<HotelReview[]>(`/hotels/${encodeURIComponent(requestHotelId)}/reviews`)
      .then((res) => {
        if (active) {
          setReviewResponse({
            hotelId: requestHotelId,
            reviews: Array.isArray(res.data) ? res.data : [],
            error: "",
          });
        }
      })
      .catch(() => {
        if (active) {
          setReviewResponse({
            hotelId: requestHotelId,
            reviews: [],
            error: "Không thể tải đánh giá. Vui lòng thử lại sau.",
          });
        }
      })
    return () => {
      active = false;
    };
  }, [hotelId]);

  const currentResponse =
    hotelId && reviewResponse?.hotelId === String(hotelId) ? reviewResponse : null;
  const reviewList = currentResponse?.reviews ?? [];
  const loading = Boolean(hotelId) && currentResponse === null;
  const loadError = currentResponse?.error ?? "";
  const averageRating = reviewList.length
    ? reviewList.reduce((sum, review) => sum + review.rating, 0) / reviewList.length
    : null;
  const criteria = [
    { label: "Vị trí & Cảnh quan xung quanh", value: "location" as const },
    { label: "Vệ sinh & Độ sạch sẽ", value: "cleanliness" as const },
    { label: "Thái độ phục vụ của nhân viên", value: "service" as const },
    { label: "Tiện nghi & Dịch vụ đi kèm", value: "amenities" as const },
    { label: "Giá trị so với chi phí", value: "value" as const },
  ].map((item) => ({
    ...item,
    score: reviewList.length
      ? reviewList.reduce((sum, review) => sum + review[item.value], 0) / reviewList.length
      : 0,
  }));

  return (
    <section id="reviews-section" className="bg-white rounded-3xl border border-slate-200/90 p-6 sm:p-8 shadow-xs space-y-6">
      {/* ── Section Title ── */}
      <div>
        <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900 tracking-tight mb-2">
          Đánh giá từ khách hàng thực tế
        </h2>
        <div className="h-1 w-12 bg-[#1677FF] rounded-full" />
      </div>

      {/* ── Rating Score Breakdown Grid ── */}
      <div className="grid grid-cols-1 md:grid-cols-12 gap-6 items-center p-5 rounded-2xl bg-slate-50 border border-slate-100">
        {/* Overall Big Badge */}
        <div className="md:col-span-4 text-center md:text-left flex flex-col sm:flex-row md:flex-col items-center md:items-start gap-3">
          <div className="flex items-center gap-3">
            <span className="w-16 h-16 rounded-2xl bg-[#1677FF] text-white font-extrabold text-2xl flex items-center justify-center shadow-md shadow-blue-500/20">
              {averageRating === null ? "—" : averageRating.toFixed(1)}
            </span>
            <div>
              <p className="text-base font-extrabold text-slate-900">
                {averageRating === null ? "Chưa có đánh giá" : averageRating >= 4.5 ? "Tuyệt vời" : averageRating >= 4 ? "Rất tốt" : averageRating >= 3 ? "Hài lòng" : "Cần cải thiện"}
              </p>
              <p className="text-xs text-slate-500">
                Dựa trên {reviewList.length.toLocaleString("vi-VN")} lượt đánh giá
              </p>
            </div>
          </div>
          <span className="text-xs text-emerald-600 font-semibold flex items-center gap-1 bg-emerald-50 px-2.5 py-1 rounded-full border border-emerald-100">
            <Sparkles className="w-3.5 h-3.5" />
            Đánh giá được lưu trên hệ thống
          </span>
        </div>

        {/* Detailed Category Bars */}
        <div className="md:col-span-8 space-y-2.5 text-xs">
          {criteria.map((criterion) => (
            <div key={criterion.value}>
              <div className="flex justify-between font-semibold text-slate-700 mb-1">
                <span>{criterion.label}</span>
                <span className="text-[#1677FF]">
                  {reviewList.length ? `${criterion.score.toFixed(1)} / 5` : "—"}
                </span>
              </div>
              <div className="h-2 bg-slate-200 rounded-full overflow-hidden">
                <div
                  className="h-full bg-[#1677FF] rounded-full"
                  style={{ width: `${(criterion.score / 5) * 100}%` }}
                />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* ── Reviews Cards List ── */}
      <div className="space-y-4 pt-2">
        {loading ? (
          <p className="py-8 text-center text-sm text-slate-500">Đang tải đánh giá…</p>
        ) : loadError ? (
          <p role="alert" className="py-8 text-center text-sm text-red-600">{loadError}</p>
        ) : reviewList.length === 0 ? (
          <p className="py-8 text-center text-sm text-slate-500">Khách sạn chưa có đánh giá nào.</p>
        ) : (
          reviewList.map((rev) => (
            <div
              key={rev.id}
              className="p-5 rounded-2xl border border-slate-100 bg-white hover:border-slate-200 transition-all space-y-3"
            >
              {/* Author info + Score */}
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div
                    aria-hidden="true"
                    className="w-10 h-10 rounded-full border border-slate-200 bg-blue-50 text-[#1677FF] font-bold flex items-center justify-center"
                  >
                    {rev.authorName.trim().charAt(0).toUpperCase() || "M"}
                  </div>
                  <div>
                    <h4 className="text-sm font-bold text-slate-900">
                      {rev.authorName}
                    </h4>
                    <p className="text-[11px] text-slate-400">
                      Đã nghỉ dưỡng vào {rev.stayDate} • Hạng phòng: {rev.roomType}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-1 px-2.5 py-1 rounded-xl bg-blue-50 text-[#1677FF] font-extrabold text-xs">
                  <Star className="w-3.5 h-3.5 fill-[#1677FF]" />
                  <span>{rev.rating.toFixed(1)}</span>
                </div>
              </div>

              {/* Review Comment */}
              <p className="text-xs sm:text-sm text-slate-600 leading-relaxed">
                "{rev.comment}"
              </p>

              <div className="pt-2 border-t border-slate-50 text-xs">
                <span className="text-slate-400 text-[11px]">
                  Loại chuyến đi: {rev.travelerType}
                </span>
              </div>
            </div>
          ))
        )}
      </div>

      {reviewList.length > 0 && (
        <p className="text-center pt-2 text-slate-500 font-semibold text-xs sm:text-sm">
          Đang hiển thị {reviewList.length} đánh giá
        </p>
      )}
    </section>
  );
};
