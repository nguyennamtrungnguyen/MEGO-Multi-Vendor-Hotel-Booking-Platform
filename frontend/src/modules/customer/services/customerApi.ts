import apiClient, { getApiErrorMessage, rethrowClientError } from "../../../services/apiClient";
import type {
  BookingQuote,
  BookingSelection,
  CustomerBooking,
  CustomerData,
  CustomerProfile,
  RoomSelection,
  SavedPaymentMethod,
  WishlistHotel,
} from "../types/customer.types";

const DRAFT_SELECTION_KEY = "mego-booking-selection";

interface HotelDetailApiResponse {
  id: string | number;
  name: string;
  address: string;
  coverImage?: string;
  images?: string[];
  policies?: { payAtHotel?: boolean };
  rooms?: Array<{
    id: string | number;
    name: string;
    pricePerNight: number;
    availableRooms?: number;
    freeCancellation: boolean;
    promotionCode?: string;
  }>;
}

export interface CustomerNotificationItem {
  id: string | number;
  title?: string;
  body?: string;
  message?: string;
  read?: boolean;
  createdAt?: string;
}

export interface BookingDraftPayload {
  bookingId: string;
  guestType: "PRIMARY_GUEST" | "OTHER_GUEST";
  contact: { fullName: string; email: string; phone: string; citizenId: string };
  stayingGuest: { fullName: string; phone: string; citizenId: string } | null;
  checkIn: string;
  checkOut: string;
  specialRequests: string[];
  note: string;
  promotionCode: string | null;
  useMeGoPoints: boolean;
}

export interface CheckoutInput extends BookingSelection {
  fullName: string;
  email: string;
  phone: string;
  guestName: string;
  specialRequest: string;
  promoCode: string;
  useMeGoPoints?: boolean;
  hotelName?: string;
  hotelAddress?: string;
  hotelImageUrl?: string;
  roomName?: string;
  roomPricePerNight?: number;
}
export interface BookingQuoteInput extends BookingSelection {
  promoCode: string;
  useMeGoPoints?: boolean;
}

export const getRoomSelection = async (
  selection: Pick<BookingSelection, "hotelId" | "roomTypeId">
): Promise<RoomSelection | null> => {
  try {
    const res = await apiClient.get<HotelDetailApiResponse>(
      `/hotels/${encodeURIComponent(selection.hotelId)}`
    );
    if (res.data) {
      const hotel = res.data;
      const room = hotel.rooms?.find(
        (item) => String(item.id) === String(selection.roomTypeId)
      );
      if (room) {
        return {
          hotelId: String(hotel.id),
          hotelName: hotel.name,
          hotelAddress: hotel.address,
          hotelImageUrl: hotel.coverImage || (hotel.images && hotel.images[0]) || "",
          roomTypeId: String(room.id),
          roomName: room.name,
          pricePerNight: room.pricePerNight,
          availableRooms: room.availableRooms ?? 0,
          freeCancellation: room.freeCancellation,
          payAtHotel: hotel.policies?.payAtHotel ?? false,
          promotionCode: room.promotionCode,
        };
      }
    }
  } catch {
    // Fallback to null if hotel fetch fails
  }
  return null;
};

export const fetchBookingDraft = async (bookingId: string): Promise<BookingDraftPayload> => {
  const raw = window.sessionStorage.getItem(DRAFT_SELECTION_KEY);
  const parsed = raw ? (JSON.parse(raw) as Partial<BookingSelection>) : {};
  return {
    bookingId: bookingId || "draft",
    guestType: "PRIMARY_GUEST",
    contact: { fullName: "", email: "", phone: "", citizenId: "" },
    stayingGuest: null,
    checkIn: parsed.checkIn ?? "",
    checkOut: parsed.checkOut ?? "",
    specialRequests: [],
    note: "",
    promotionCode: null,
    useMeGoPoints: false,
  };
};

export const updateBookingDraft = async (
  payload: BookingDraftPayload
): Promise<BookingDraftPayload> => {
  return payload;
};

export const saveBookingSelection = async (selection: BookingSelection): Promise<void> => {
  try {
    window.sessionStorage.setItem(DRAFT_SELECTION_KEY, JSON.stringify(selection));
  } catch {
    // Session storage unavailable
  }
};

export const getPricingConfig = async () => {
  const res = await apiClient.get<{ taxRate: number; serviceFeeRate: number; holdMinutes: number }>(
    "/customer/pricing-config"
  );
  return res.data;
};

export const PROOF_MAX_BYTES = 5 * 1024 * 1024;

/** Ảnh giao dịch phải là file ảnh, tối đa 5 MB. Trả về lỗi hiển thị cho khách, hoặc null nếu hợp lệ. */
export const validateProofImage = (file: File): string | null => {
  if (!file.type.startsWith("image/")) return "Vui lòng chọn file ảnh (JPG, PNG, WEBP...).";
  if (file.size > PROOF_MAX_BYTES) return "Ảnh giao dịch tối đa 5 MB.";
  return null;
};

export const customerApiMethods = {
  getData: async (): Promise<CustomerData> => {
    try {
      const res = await apiClient.get<CustomerData>("/customer/data");
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể tải dữ liệu khách hàng."), { cause: e });
    }
  },

  getProfile: async (): Promise<CustomerProfile> => {
    try {
      const res = await apiClient.get<CustomerProfile>("/customer/profile");
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể tải thông tin tài khoản."), { cause: e });
    }
  },

  updateProfile: async (profile: CustomerProfile): Promise<CustomerProfile> => {
    try {
      const res = await apiClient.put<CustomerProfile>("/customer/profile", profile);
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể cập nhật thông tin tài khoản."), {
        cause: e,
      });
    }
  },

  changePassword: async (current: string, next: string): Promise<void> => {
    try {
      await apiClient.put("/customer/change-password", {
        currentPassword: current,
        newPassword: next,
      });
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể đổi mật khẩu."), { cause: e });
    }
  },

  getBookings: async (): Promise<CustomerBooking[]> => {
    try {
      const res = await apiClient.get<CustomerBooking[]>("/customer/bookings");
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể tải danh sách đặt phòng."), { cause: e });
    }
  },

  getBooking: async (id: string): Promise<CustomerBooking | undefined> => {
    try {
      const res = await apiClient.get<CustomerBooking>(
        `/customer/bookings/${encodeURIComponent(id)}`
      );
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không tìm thấy đơn đặt phòng."), { cause: e });
    }
  },

  holdRoomTemporarily: async (input: {
    hotelId: string;
    roomTypeId: string;
    checkIn: string;
    checkOut: string;
    rooms: number;
    adults: number;
  }): Promise<{ holdUntil?: string; redisHoldUntil?: string; ttlSeconds?: number }> => {
    try {
      const res = await apiClient.post<{
        holdUntil?: string;
        redisHoldUntil?: string;
        ttlSeconds?: number;
      }>("/customer/bookings/hold", input);
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể giữ phòng tạm thời."), { cause: e });
    }
  },

  createBooking: async (input: CheckoutInput): Promise<CustomerBooking> => {
    try {
      const res = await apiClient.post<CustomerBooking>("/customer/bookings", input);
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể tạo đơn đặt phòng."), { cause: e });
    }
  },

  quoteBooking: async (input: BookingQuoteInput): Promise<BookingQuote> => {
    try {
      const res = await apiClient.post<BookingQuote>("/customer/bookings/quote", input);
      if (res.data) return res.data;
      throw new Error("Không nhận được báo giá đặt phòng.");
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể tính báo giá đặt phòng."), { cause: e });
    }
  },

  /** Đơn đã thanh toán / chờ xác nhận thanh toán: chỉ gửi yêu cầu hủy, khách sạn quyết định số tiền hoàn. */
  cancelBooking: async (id: string, reason?: string): Promise<CustomerBooking> => {
    try {
      const res = await apiClient.post<CustomerBooking>(`/customer/bookings/${encodeURIComponent(id)}/cancel`, { reason });
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể hủy đơn đặt phòng."), { cause: e });
    }
  },

  /** Tải ảnh giao dịch lên máy chủ, trả về đường dẫn ảnh. */
  uploadProofImage: async (file: File): Promise<string> => {
    const problem = validateProofImage(file);
    if (problem) throw new Error(problem);
    const formData = new FormData();
    formData.append("file", file);
    try {
      const res = await apiClient.post<{ url: string }>("/upload", formData, { headers: { "Content-Type": "multipart/form-data" } });
      if (!res.data?.url) throw new Error("Không nhận được đường dẫn ảnh.");
      return res.data.url;
    } catch (e) {
      rethrowClientError(e);
      throw new Error("Không tải được ảnh giao dịch. Vui lòng thử lại.", { cause: e });
    }
  },

  /** Thêm / thay ảnh giao dịch sau khi đã gửi thanh toán (không bắt buộc khi thanh toán). */
  addPaymentProof: async (id: string, url: string): Promise<CustomerBooking> => {
    try {
      const res = await apiClient.post<CustomerBooking>(`/customer/bookings/${encodeURIComponent(id)}/payment-proof`, { url });
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error("Không gửi được ảnh giao dịch. Vui lòng thử lại.", { cause: e });
    }
  },

  submitPaymentProof: async (id: string, file: File): Promise<CustomerBooking> => {
    const url = await customerApiMethods.uploadProofImage(file);
    return customerApiMethods.addPaymentProof(id, url);
  },

  /** Thanh toán trả trước: đơn chờ khách sạn xác nhận; `proofUrl` (ảnh giao dịch) không bắt buộc. */
  confirmPayment: async (id: string, method: string, proofUrl?: string): Promise<CustomerBooking> => {
    try {
      const res = await apiClient.post<CustomerBooking>(`/customer/bookings/${encodeURIComponent(id)}/confirm-payment`, {
        paymentMethod: method,
        proofUrl,
      });
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể xác nhận thanh toán."), { cause: e });
    }
  },

  getPaymentMethods: async (): Promise<SavedPaymentMethod[]> => {
    try {
      const res = await apiClient.get<SavedPaymentMethod[]>("/customer/payment-methods");
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể tải phương thức thanh toán."), { cause: e });
    }
  },

  addPaymentMethod: async (method: SavedPaymentMethod): Promise<void> => {
    try {
      await apiClient.post("/customer/payment-methods", method);
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể thêm phương thức thanh toán."), {
        cause: e,
      });
    }
  },

  setDefaultPaymentMethod: async (id: string): Promise<void> => {
    try {
      await apiClient.put(`/customer/payment-methods/${encodeURIComponent(id)}/default`);
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể cập nhật phương thức mặc định."), {
        cause: e,
      });
    }
  },

  removePaymentMethod: async (id: string): Promise<void> => {
    try {
      await apiClient.delete(`/customer/payment-methods/${encodeURIComponent(id)}`);
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể xóa phương thức thanh toán."), { cause: e });
    }
  },

  getWishlist: async (): Promise<WishlistHotel[]> => {
    try {
      const res = await apiClient.get<WishlistHotel[]>("/customer/wishlist");
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể tải danh sách yêu thích."), { cause: e });
    }
  },

  addWishlist: async (hotel: WishlistHotel): Promise<void> => {
    try {
      await apiClient.post("/customer/wishlist", hotel);
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể thêm vào danh sách yêu thích."), {
        cause: e,
      });
    }
  },

  removeWishlist: async (id: string): Promise<WishlistHotel | undefined> => {
    try {
      await apiClient.delete(`/customer/wishlist/${encodeURIComponent(id)}`);
      return undefined;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể xóa khỏi danh sách yêu thích."), {
        cause: e,
      });
    }
  },

  restoreWishlist: async (hotel: WishlistHotel): Promise<void> => {
    try {
      await apiClient.post("/customer/wishlist", hotel);
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể khôi phục danh sách yêu thích."), {
        cause: e,
      });
    }
  },

  redeemVoucher: async (id: string): Promise<void> => {
    try {
      await apiClient.post("/customer/loyalty/redeem", { voucherId: id });
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể đổi voucher."), { cause: e });
    }
  },

  submitReview: async (
    bookingId: string,
    rating: number,
    comment: string
  ): Promise<Record<string, unknown>> => {
    try {
      const res = await apiClient.post<Record<string, unknown>>(
        `/customer/bookings/${encodeURIComponent(bookingId)}/reviews`,
        { rating, comment }
      );
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      throw new Error(getApiErrorMessage(e, "Không thể gửi đánh giá."), { cause: e });
    }
  },

  getNotifications: async (): Promise<CustomerNotificationItem[]> => {
    try {
      const res = await apiClient.get<CustomerNotificationItem[]>("/customer/notifications");
      return res.data ?? [];
    } catch (e) {
      rethrowClientError(e);
      return [];
    }
  },

  markNotificationRead: async (id: string): Promise<void> => {
    try {
      await apiClient.put(`/customer/notifications/${encodeURIComponent(id)}/read`);
    } catch (e) {
      rethrowClientError(e);
    }
  },

  markAllNotificationsRead: async (): Promise<void> => {
    try {
      await apiClient.put("/customer/notifications/read-all");
    } catch (e) {
      rethrowClientError(e);
    }
  },
};
