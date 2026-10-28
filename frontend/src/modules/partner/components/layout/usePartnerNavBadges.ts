import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import { formatCompactVnd } from "../../utils/formatters";
import { useAppSelector } from "../../../../stores/store";
import partnerBookingApi from "../../services/partnerBookingApi";
import partnerFinanceApi from "../../services/partnerFinanceApi";
import partnerReviewApi from "../../services/partnerReviewApi";
import type { BookingStatsDto, ReviewSummaryDto } from "../../types/backend.types";
import { usePartnerHotel } from "./hotelContext";
import type { PartnerNavItem } from "./partnerNav";

/**
 * Badge menu lấy từ dữ liệu đặt phòng của khách sạn đang chọn (thay cho số cứng).
 * Tải lại khi đổi khách sạn hoặc chuyển trang, để số đếm theo kịp thao tác vừa làm.
 */
export const usePartnerNavBadges = (): Record<string, PartnerNavItem["badge"]> => {
  const { selectedHotel } = usePartnerHotel();
  const { pathname } = useLocation();
  const hotelId = selectedHotel?.id;
  const [stats, setStats] = useState<{ hotelId: number; data: BookingStatsDto } | null>(null);
  const isOwner = useAppSelector((state) => state.auth.user?.role) === "PARTNER";
  const [balance, setBalance] = useState<number | null>(null);

  // Số dư khả dụng: chỉ chủ cơ sở (quyền rút tiền không cấp cho nhân viên)
  useEffect(() => {
    if (!isOwner) return;
    let cancelled = false;
    partnerFinanceApi
      .getWallet()
      .then((wallet) => { if (!cancelled) setBalance(wallet.availableBalance); })
      .catch(() => undefined);
    return () => { cancelled = true; };
  }, [isOwner, pathname]);

  const [reviews, setReviews] = useState<{ hotelId: number; data: ReviewSummaryDto } | null>(null);

  useEffect(() => {
    if (!hotelId) return;
    let cancelled = false;
    partnerReviewApi
      .list(hotelId, { filter: "ALL", sort: "NEWEST" })
      .then((page) => { if (!cancelled) setReviews({ hotelId, data: page.summary }); })
      .catch(() => undefined);
    return () => { cancelled = true; };
  }, [hotelId, pathname]);

  useEffect(() => {
    if (!hotelId) return;
    let cancelled = false;
    partnerBookingApi
      .stats(hotelId)
      .then((data) => { if (!cancelled) setStats({ hotelId, data }); })
      .catch(() => undefined);
    return () => { cancelled = true; };
  }, [hotelId, pathname]);

  const review = reviews && reviews.hotelId === hotelId ? reviews.data : null;
  const badges: Record<string, PartnerNavItem["badge"]> = {
    "/partner/payouts": isOwner && balance !== null && balance > 0 ? { text: formatCompactVnd(balance).replace(" ₫", ""), tone: "green" } : undefined,
    // Chưa phản hồi thì nhắc số lượng; đã trả lời hết thì hiện điểm thật của khách sạn
    "/partner/reviews": !review ? undefined : review.unreplied
      ? { text: `${review.unreplied} mới`, tone: "blue" }
      : review.hotelAvgRating !== null ? { text: `${review.hotelAvgRating.toLocaleString("vi-VN", { maximumFractionDigits: 1 })}★`, tone: "slate" } : undefined,
  };
  if (!stats || stats.hotelId !== hotelId) return badges;
  const { arrivingToday, pendingCancellations, overdueArrivals } = stats.data;
  const needsAction = pendingCancellations + overdueArrivals;
  return {
    ...badges,
    "/partner/bookings": arrivingToday ? { text: `${arrivingToday} đến`, tone: "blue" } : undefined,
    "/partner/cancellations": needsAction ? { text: `${needsAction} chờ`, tone: "red" } : undefined,
  };
};

export default usePartnerNavBadges;
