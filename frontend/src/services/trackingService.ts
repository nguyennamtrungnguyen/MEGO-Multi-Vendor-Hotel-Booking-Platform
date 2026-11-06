/**
 * MeGo Lightweight User Behavior Tracking Client
 *
 * Gửi bất đồng bộ các sự kiện hành vi người dùng (PAGE_VIEW, VIEW_HOTEL, VIEW_ROOM, SEARCH_HOTEL)
 * tới tracking-service qua API Gateway (/api/tracking/events).
 * - Tự động tạo và lưu trữ anonymousId tại localStorage & sessionId tại sessionStorage.
 * - Mọi lỗi mạng/server đều được nuốt an toàn (non-blocking), tuyệt đối không ảnh hưởng tới UI.
 */

import apiClient, { AUTH_TOKEN_KEY } from "./apiClient";

export type TrackingEventType =
  | "PAGE_VIEW"
  | "VIEW_HOTEL"
  | "VIEW_ROOM"
  | "SEARCH_HOTEL"
  | "BOOKING_CONFIRMED"
  | "CANCEL_BOOKING";

const ANONYMOUS_ID_KEY = "mego_anonymous_id";
const SESSION_ID_KEY = "mego_session_id";

function generateUuid(): string {
  if (typeof crypto !== "undefined" && typeof crypto.randomUUID === "function") {
    return crypto.randomUUID();
  }
  return (
    "mego-" +
    Math.random().toString(36).substring(2, 11) +
    "-" +
    Date.now().toString(36)
  );
}

export function getOrCreateAnonymousId(): string {
  try {
    let anonId = localStorage.getItem(ANONYMOUS_ID_KEY);
    if (!anonId) {
      anonId = "anon-" + generateUuid();
      localStorage.setItem(ANONYMOUS_ID_KEY, anonId);
    }
    return anonId;
  } catch {
    return "anon-fallback";
  }
}

export function getOrCreateSessionId(): string {
  try {
    let sessionId = sessionStorage.getItem(SESSION_ID_KEY);
    if (!sessionId) {
      sessionId = "sess-" + generateUuid();
      sessionStorage.setItem(SESSION_ID_KEY, sessionId);
    }
    return sessionId;
  } catch {
    return "sess-fallback";
  }
}

function parseNumericHotelId(rawId?: number | string | null): number | undefined {
  if (typeof rawId === "number" && Number.isFinite(rawId)) {
    return rawId;
  }
  if (typeof rawId === "string" && /^\d+$/.test(rawId.trim())) {
    return Number.parseInt(rawId.trim(), 10);
  }
  return undefined;
}

export function sendTrackingEvent(
  eventType: TrackingEventType,
  payload: Record<string, unknown> = {},
  rawHotelId?: number | string | null
): void {
  try {
    const anonymousId = getOrCreateAnonymousId();
    const sessionId = getOrCreateSessionId();
    const hotelId = parseNumericHotelId(rawHotelId);

    const headers: Record<string, string> = {
      "X-Anonymous-Id": anonymousId,
      "X-Session-Id": sessionId,
    };
    try {
      const token = localStorage.getItem(AUTH_TOKEN_KEY);
      if (token) {
        headers.Authorization = `Bearer ${token}`;
      }
    } catch {
      // Ignore storage access errors
    }

    void apiClient
      .post(
        "/tracking/events",
        {
          eventId: generateUuid(),
          eventType,
          anonymousId,
          sessionId,
          source: "WEB",
          hotelId,
          payload,
        },
        {
          headers,
          timeout: 5000,
        }
      )
      .catch(() => {
        // Non-blocking: nuốt lỗi để không ảnh hưởng trải nghiệm người dùng
      });
  } catch {
    // Ignore synchronous errors
  }
}

export function trackPageView(path: string, title?: string): void {
  sendTrackingEvent("PAGE_VIEW", {
    path,
    title: title || (typeof document !== "undefined" ? document.title : ""),
  });
}

export function trackViewHotel(
  hotelId: number | string,
  hotelName?: string,
  city?: string
): void {
  sendTrackingEvent(
    "VIEW_HOTEL",
    {
      hotelSlugOrId: String(hotelId),
      hotelName: hotelName || "",
      city: city || "",
    },
    hotelId
  );
}

export function trackViewRoom(
  hotelId: number | string,
  roomId: number | string,
  roomName?: string,
  pricePerNight?: number
): void {
  sendTrackingEvent(
    "VIEW_ROOM",
    {
      hotelSlugOrId: String(hotelId),
      roomId: String(roomId),
      roomName: roomName || "",
      pricePerNight: pricePerNight ?? 0,
    },
    hotelId
  );
}

export function trackSearchHotel(params: Record<string, unknown>): void {
  sendTrackingEvent("SEARCH_HOTEL", params);
}
