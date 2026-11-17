import { useEffect, useState } from "react";

/**
 * Đếm ngược theo mốc thời gian do server trả về (holdExpiresAt / partnerRespondBy).
 * Nếu có serverTime thì tính độ lệch đồng hồ để F5 hoặc lệch giờ máy vẫn chính xác.
 */
export function useBookingHold(
  targetTimeIso: string | null | undefined,
  serverTimeIso?: string | null
) {
  const [clockOffsetMs, setClockOffsetMs] = useState(0);
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (!serverTimeIso) return;
    const srv = Date.parse(serverTimeIso);
    if (!Number.isFinite(srv)) return;
    const id = window.setTimeout(() => {
      setClockOffsetMs(srv - Date.now());
    }, 0);
    return () => window.clearTimeout(id);
  }, [serverTimeIso]);

  useEffect(() => {
    if (!targetTimeIso) return;
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [targetTimeIso]);

  const targetMs = targetTimeIso ? Date.parse(targetTimeIso) : NaN;
  const remainingSeconds = Number.isFinite(targetMs)
    ? Math.max(0, Math.ceil((targetMs - (now + clockOffsetMs)) / 1000))
    : 0;

  return {
    remainingSeconds,
    expired: Boolean(targetTimeIso) && Number.isFinite(targetMs) && remainingSeconds === 0,
  };
}
