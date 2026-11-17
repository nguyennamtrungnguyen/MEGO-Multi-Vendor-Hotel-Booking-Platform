import apiClient, { rethrowClientError } from "../../../services/apiClient";
import type { BookingQuote, BookingSelection, CustomerBooking, CustomerData, CustomerProfile, RoomSelection, SavedPaymentMethod, WishlistHotel } from "../types/customer.types";
import { importCustomerData, readCustomerData, updateCustomerData, exportCustomerData, resetCustomerData as resetStore } from "./customerStore";

const delay = () => new Promise<void>((resolve) => window.setTimeout(resolve, 200));
const read = async <T,>(select: (data: CustomerData) => T): Promise<T> => {
  await delay();
  return select(readCustomerData());
};

export interface BookingDraftPayload {
  bookingId: string; guestType: "PRIMARY_GUEST" | "OTHER_GUEST";
  contact: { fullName: string; email: string; phone: string; citizenId: string };
  stayingGuest: { fullName: string; phone: string; citizenId: string } | null;
  checkIn: string; checkOut: string; specialRequests: string[]; note: string;
  promotionCode: string | null; useMeGoPoints: boolean;
}
export interface CheckoutInput extends BookingSelection {
  fullName: string; email: string; phone: string; guestName: string; specialRequest: string; promoCode: string;
  useMeGoPoints?: boolean;
  hotelName?: string; hotelAddress?: string; hotelImageUrl?: string; roomName?: string; roomPricePerNight?: number;
}
export interface BookingQuoteInput extends BookingSelection {
  promoCode: string;
  useMeGoPoints?: boolean;
}

export const getRoomSelection = async (selection: Pick<BookingSelection, "hotelId" | "roomTypeId">): Promise<RoomSelection | null> => {
  try {
    const res = await apiClient.get<any>(`/hotels/${encodeURIComponent(selection.hotelId)}`);
    if (res.data) {
      const hotel = res.data;
      const room = hotel.rooms?.find((item: any) => item.id === selection.roomTypeId);
      if (room) {
        return {
          hotelId: hotel.id,
          hotelName: hotel.name,
          hotelAddress: hotel.address,
          hotelImageUrl: hotel.coverImage || (hotel.images && hotel.images[0]) || "",
          roomTypeId: room.id,
          roomName: room.name,
          pricePerNight: room.pricePerNight,
          availableRooms: room.availableRooms ?? 0,
          freeCancellation: room.freeCancellation,
          payAtHotel: hotel.policies?.payAtHotel ?? false,
          promotionCode: room.promotionCode,
        };
      }
    }
  } catch (e) {
    console.warn("[customerApi] Failed to load room selection:", e);
  }

  return null;
};

export const fetchBookingDraft = async (bookingId: string): Promise<BookingDraftPayload> => {
  void bookingId;
  const data = await read((value) => value);
  const old = (data as CustomerData & { booking?: { id: string; guestType?: "PRIMARY_GUEST" | "OTHER_GUEST"; contact?: BookingDraftPayload["contact"]; stayingGuest?: BookingDraftPayload["stayingGuest"]; checkIn: string; checkOut: string; specialRequests?: string[]; note?: string; promotionCode?: string | null } }).booking;
  return {
    bookingId: old?.id ?? "draft",
    guestType: old?.guestType ?? "PRIMARY_GUEST",
    contact: old?.contact ?? { fullName: data.customer.fullName, email: data.customer.email, phone: data.customer.phone, citizenId: "" },
    stayingGuest: old?.stayingGuest ?? null,
    checkIn: old?.checkIn ?? "",
    checkOut: old?.checkOut ?? "",
    specialRequests: old?.specialRequests ?? [],
    note: old?.note ?? "",
    promotionCode: old?.promotionCode ?? null,
    useMeGoPoints: false,
  };
};

export const updateBookingDraft = async (payload: BookingDraftPayload): Promise<BookingDraftPayload> => {
  await delay();
  updateCustomerData((data) => {
    data.bookingDraft = { hotelId: "", roomTypeId: "", checkIn: payload.checkIn, checkOut: payload.checkOut, rooms: 1, adults: 1, children: 0 };
  });
  return payload;
};

export const saveBookingSelection = async (selection: BookingSelection): Promise<void> => {
  updateCustomerData((data) => {
    data.bookingDraft = selection;
  });
};

export const getPricingConfig = async () => {
  try {
    const res = await apiClient.get<any>("/customer/pricing-config");
    if (res.data) return res.data;
  } catch (e) {
    console.warn("[customerApi] Fallback pricing config:", e);
  }
  return read((data) => data.pricingConfig ?? { taxRate: 0.1, serviceFeeRate: 0, holdMinutes: 10 });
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
      if (res.data) {
        updateCustomerData((data) => {
          Object.assign(data, res.data);
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback getData to local store:", e);
    }
    return read((data) => data);
  },

  getProfile: async (): Promise<CustomerProfile> => {
    try {
      const res = await apiClient.get<CustomerProfile>("/customer/profile");
      if (res.data && res.data.email) {
        updateCustomerData((d) => {
          d.customer = res.data;
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback getProfile to local store:", e);
    }
    return read((data) => data.customer);
  },

  updateProfile: async (profile: CustomerProfile): Promise<CustomerProfile> => {
    try {
      const res = await apiClient.put<CustomerProfile>("/customer/profile", profile);
      if (res.data) {
        updateCustomerData((data) => {
          data.customer = { ...data.customer, ...res.data };
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback updateProfile to local store:", e);
    }
    await delay();
    return updateCustomerData((data) => {
      data.customer = { ...data.customer, ...profile };
      return data.customer;
    });
  },

  changePassword: async (current: string, next: string): Promise<void> => {
    try {
      await apiClient.put("/customer/change-password", {
        currentPassword: current,
        newPassword: next,
      });
      return;
    } catch (e: any) {
      rethrowClientError(e);
      const msg = e.response?.data?.message || e.message;
      if (e.response?.status === 400 || (msg && !msg.includes("kết nối") && !msg.includes("Network"))) {
        throw new Error(msg || "Mật khẩu hiện tại chưa chính xác.");
      }
    }
    await delay();
    if (current !== "Mego@2026") throw new Error("Mật khẩu hiện tại chưa chính xác.");
    if (!next) throw new Error("Mật khẩu mới không hợp lệ.");
  },

  getBookings: async (): Promise<CustomerBooking[]> => {
    try {
      const res = await apiClient.get<CustomerBooking[]>("/customer/bookings");
      if (res.data && Array.isArray(res.data)) {
        updateCustomerData((d) => {
          d.bookings = res.data;
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback getBookings to local store:", e);
    }
    return read((data) => data.bookings);
  },

  getBooking: async (id: string): Promise<CustomerBooking | undefined> => {
    try {
      const res = await apiClient.get<CustomerBooking>(`/customer/bookings/${encodeURIComponent(id)}`);
      if (res.data) {
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback getBooking to local store:", e);
    }
    return read((data) => data.bookings.find((item) => item.id === id || item.bookingCode === id));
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
      const res = await apiClient.post<{ holdUntil?: string; redisHoldUntil?: string; ttlSeconds?: number }>(
        "/customer/bookings/hold",
        input,
      );
      if (res.data) return res.data;
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback holdRoomTemporarily:", e);
    }
    return {
      holdUntil: new Date(Date.now() + 10 * 60 * 1000).toISOString(),
      ttlSeconds: 600,
    };
  },

  createBooking: async (input: CheckoutInput): Promise<CustomerBooking> => {
    try {
      const res = await apiClient.post<CustomerBooking>("/customer/bookings", input);
      if (res.data) {
        updateCustomerData((data) => {
          data.bookings.unshift(res.data);
          data.bookingDraft = input;
        });
        return res.data;
      }
    } catch (e: any) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback createBooking to local store:", e);
    }

    await delay();
    const room = await getRoomSelection({ hotelId: input.hotelId, roomTypeId: input.roomTypeId });
    if (!room) throw new Error("Không tìm thấy loại phòng đã chọn.");
    const nights = Math.floor((Date.parse(input.checkOut) - Date.parse(input.checkIn)) / 86400000);
    if (nights < 1 || input.rooms > room.availableRooms) throw new Error("Phòng đã hết trong ngày bạn chọn. Vui lòng đổi ngày hoặc loại phòng.");
    return updateCustomerData((data) => {
      const occupied = data.bookings.filter((item) => item.hotelId === room.hotelId && item.roomName === room.roomName
        && (item.status === "CONFIRMED" || item.status === "CHECKED_IN" || item.status === "PENDING_PAYMENT" && Boolean(item.holdUntil) && Date.parse(item.holdUntil ?? "") > Date.now())
        && item.checkOut > input.checkIn && item.checkIn < input.checkOut).reduce((sum, item) => sum + item.numberOfRooms, 0);
      if (occupied + input.rooms > room.availableRooms) throw new Error("Phòng đã hết trong ngày bạn chọn. Vui lòng đổi ngày hoặc loại phòng.");
      const code = `MEGO-${new Date().getFullYear()}-${crypto.randomUUID().slice(0, 8).toUpperCase()}`;
      const subtotal = room.pricePerNight * nights * input.rooms;
      const tax = Math.round(subtotal * (data.pricingConfig?.taxRate ?? 0.1));
      const promoCode = input.promoCode.trim().toUpperCase();
      const promo = promoCode
        ? data.promoCodes.find((item) => item.code.toUpperCase() === promoCode)
        : undefined;
      if (promoCode && !promo) throw new Error("Mã khuyến mãi không tồn tại.");
      if (promo && promo.usesLeft < 1) throw new Error("Mã khuyến mãi đã hết lượt.");
      if (promo && Date.parse(promo.expiresAt) < Date.now()) throw new Error("Mã khuyến mãi đã hết hạn.");
      if (input.useMeGoPoints && data.loyalty.points < 500) throw new Error("Bạn không đủ 500 điểm MeGo Club.");
      if (promo) promo.usesLeft -= 1;
      const promoDiscount = Math.min(promo?.discount ?? 0, subtotal);
      const pointsDiscount = input.useMeGoPoints ? 50000 : 0;
      if (input.useMeGoPoints) {
        data.loyalty.points -= 500;
        data.loyalty.pointHistory.unshift({
          id: crypto.randomUUID(),
          date: new Date().toISOString().slice(0, 10),
          reason: "Sử dụng MeGo Club Points khi đặt phòng",
          points: -500,
          bookingCode: code,
        });
      }
      const totalDiscount = promoDiscount + pointsDiscount;
      const requestedHoldUntil = input.holdUntil ? Date.parse(input.holdUntil) : NaN;
      const holdUntil = Number.isFinite(requestedHoldUntil) && requestedHoldUntil > Date.now()
        ? input.holdUntil!
        : new Date(Date.now() + (data.pricingConfig?.holdMinutes ?? 10) * 60000).toISOString();
      const booking: CustomerBooking = {
        id: crypto.randomUUID(),
        bookingCode: code,
        status: "PENDING_PAYMENT",
        createdAt: new Date().toISOString(),
        checkIn: input.checkIn,
        checkOut: input.checkOut,
        numberOfNights: nights,
        numberOfRooms: input.rooms,
        numberOfGuests: input.adults + input.children,
        hotelId: room.hotelId,
        hotelName: room.hotelName,
        hotelAddress: room.hotelAddress,
        hotelImageUrl: room.hotelImageUrl,
        roomName: room.roomName,
        pricePerNight: room.pricePerNight,
        subtotal,
        taxes: tax,
        discount: totalDiscount,
        promotionDiscount: promoDiscount,
        pointsDiscount,
        total: Math.max(0, subtotal + tax - totalDiscount),
        paymentMethod: "Chưa chọn",
        paymentStatus: "UNPAID",
        cancellationPolicy: room.freeCancellation ? "Miễn phí hủy trước 3 ngày nhận phòng; sau đó áp dụng phí hủy." : "Áp dụng chính sách hủy của khách sạn.",
        holdUntil,
        reviewed: false,
        contactName: input.fullName,
        contactEmail: input.email,
        contactPhone: input.phone,
        guestName: input.guestName || input.fullName,
        specialRequest: input.specialRequest,
        payAtHotel: room.payAtHotel,
      };
      data.bookings.unshift(booking);
      data.bookingDraft = input;
      return booking;
    });
  },

  quoteBooking: async (input: BookingQuoteInput): Promise<BookingQuote> => {
    try {
      const res = await apiClient.post<BookingQuote>("/customer/bookings/quote", input);
      if (res.data) return res.data;
      throw new Error("Không nhận được báo giá đặt phòng.");
    } catch (e: any) {
      // Lỗi 4xx (mã sai, hết hạn, v.v.) → ném thẳng để UI hiển thị thông báo
      rethrowClientError(e);
      const serverMsg: string | undefined = e.response?.data?.message;
      if (serverMsg) throw new Error(serverMsg);
      // Lỗi mạng / server chưa khởi động → tính toán offline từ dữ liệu local
      console.warn("[customerApi] quoteBooking fallback to local calculation:", e.message);
      const data = readCustomerData();
      const room = await getRoomSelection({ hotelId: input.hotelId, roomTypeId: input.roomTypeId });
      if (!room) throw new Error("Không thể tính giá đặt phòng (không tìm thấy phòng).");
      const nights = Math.max(
        0,
        Math.floor((Date.parse(input.checkOut) - Date.parse(input.checkIn)) / 86400000),
      );
      const subtotal = room.pricePerNight * nights * (input.rooms ?? 1);
      const taxRate = data.pricingConfig?.taxRate ?? 0.1;
      const taxes = Math.round(subtotal * taxRate);
      const promoCode = input.promoCode?.trim().toUpperCase() ?? "";
      const promo = promoCode
        ? data.promoCodes.find((item) => item.code.toUpperCase() === promoCode)
        : undefined;
      if (promoCode && !promo) throw new Error("Mã khuyến mãi không tồn tại.");
      if (promo && promo.usesLeft < 1) throw new Error("Mã khuyến mãi đã hết lượt.");
      if (promo && Date.parse(promo.expiresAt) < Date.now()) throw new Error("Mã khuyến mãi đã hết hạn.");
      const promotionDiscount = Math.min(promo?.discount ?? 0, subtotal);
      const pointsDiscount = input.useMeGoPoints ? 50000 : 0;
      const discount = promotionDiscount + pointsDiscount;
      const total = Math.max(0, subtotal + taxes - discount);
      return { subtotal, taxes, promotionDiscount, pointsDiscount, discount, total };
    }
  },

  /** Đơn đã thanh toán / chờ xác nhận thanh toán: chỉ gửi yêu cầu hủy, khách sạn quyết định số tiền hoàn. */
  cancelBooking: async (id: string, reason?: string): Promise<CustomerBooking> => {
    try {
      const res = await apiClient.post<CustomerBooking>(`/customer/bookings/${encodeURIComponent(id)}/cancel`, { reason });
      if (res.data) {
        updateCustomerData((data) => {
          const item = data.bookings.find((b) => b.id === id || b.bookingCode === id);
          if (item) Object.assign(item, res.data);
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback cancelBooking to local store:", e);
    }
    await delay();
    return updateCustomerData((data) => {
      const item = data.bookings.find((booking) => booking.id === id || booking.bookingCode === id);
      if (!item) throw new Error("Không tìm thấy đơn đặt phòng.");
      if (!["PENDING_PAYMENT", "CONFIRMED"].includes(item.status)) throw new Error("Trạng thái đơn đã thay đổi, không thể hủy.");
      item.status = "CANCELLED";
      if (item.paymentStatus === "PAID") item.paymentStatus = "REFUNDED";
      return item;
    });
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
      updateCustomerData((data) => {
        const item = data.bookings.find((b) => b.id === id || b.bookingCode === id);
        if (item) Object.assign(item, res.data);
      });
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
      if (res.data) {
        updateCustomerData((data) => {
          const item = data.bookings.find((b) => b.id === id || b.bookingCode === id);
          if (item) Object.assign(item, res.data);
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback confirmPayment to local store:", e);
    }
    await delay();
    const result = updateCustomerData((data) => {
      const item = data.bookings.find((booking) => booking.id === id || booking.bookingCode === id);
      if (!item) throw new Error("Booking not found.");
      if (item.holdUntil && Date.parse(item.holdUntil) < Date.now()) {
        item.status = "CANCELLED";
        return { item, expired: true };
      }
      item.paymentMethod = method;
      const isPayAtHotel = method.toLowerCase().includes("kh");
      item.paymentStatus = isPayAtHotel ? "PENDING" : "AWAITING_CONFIRMATION";
      item.status = isPayAtHotel ? "CONFIRMED" : "PENDING_PAYMENT";
      return { item, expired: false };
    });
    if (result.expired) throw new Error("Booking hold has expired.");
    return result.item;
  },

  getPaymentMethods: async (): Promise<SavedPaymentMethod[]> => {
    try {
      const res = await apiClient.get<SavedPaymentMethod[]>("/customer/payment-methods");
      if (res.data && Array.isArray(res.data)) {
        updateCustomerData((d) => {
          d.savedPaymentMethods = res.data;
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback getPaymentMethods to local store:", e);
    }
    return read((data) => data.savedPaymentMethods);
  },

  addPaymentMethod: async (method: SavedPaymentMethod): Promise<void> => {
    try {
      await apiClient.post("/customer/payment-methods", method);
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback addPaymentMethod to local store:", e);
    }
    await delay();
    updateCustomerData((data) => {
      data.savedPaymentMethods.push(method);
    });
  },

  setDefaultPaymentMethod: async (id: string): Promise<void> => {
    try {
      await apiClient.put(`/customer/payment-methods/${encodeURIComponent(id)}/default`);
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback setDefaultPaymentMethod to local store:", e);
    }
    await delay();
    updateCustomerData((data) => {
      data.savedPaymentMethods = data.savedPaymentMethods.map((item) => ({ ...item, isDefault: item.id === id }));
    });
  },

  removePaymentMethod: async (id: string): Promise<void> => {
    try {
      await apiClient.delete(`/customer/payment-methods/${encodeURIComponent(id)}`);
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback removePaymentMethod to local store:", e);
    }
    await delay();
    updateCustomerData((data) => {
      const item = data.savedPaymentMethods.find((method) => method.id === id);
      if (item?.pendingBookingId) throw new Error("Phương thức đang được gắn với đơn chờ xử lý.");
      data.savedPaymentMethods = data.savedPaymentMethods.filter((method) => method.id !== id);
    });
  },

  getWishlist: async (): Promise<WishlistHotel[]> => {
    try {
      const res = await apiClient.get<WishlistHotel[]>("/customer/wishlist");
      if (res.data && Array.isArray(res.data)) {
        updateCustomerData((d) => {
          d.wishlist = res.data;
        });
        return res.data;
      }
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback getWishlist to local store:", e);
    }
    return read((data) => data.wishlist);
  },

  addWishlist: async (hotel: WishlistHotel): Promise<void> => {
    try {
      await apiClient.post("/customer/wishlist", hotel);
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback addWishlist to local store:", e);
    }
    await delay();
    updateCustomerData((data) => {
      if (!data.wishlist.some((item) => item.hotelId === hotel.hotelId)) {
        data.wishlist.push(hotel);
      }
    });
  },

  removeWishlist: async (id: string): Promise<WishlistHotel | undefined> => {
    try {
      await apiClient.delete(`/customer/wishlist/${encodeURIComponent(id)}`);
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback removeWishlist to local store:", e);
    }
    await delay();
    return updateCustomerData((data) => {
      const removed = data.wishlist.find((item) => item.id === id || item.hotelId === id);
      data.wishlist = data.wishlist.filter((item) => item.id !== id && item.hotelId !== id);
      return removed;
    });
  },

  restoreWishlist: async (hotel: WishlistHotel): Promise<void> => {
    try {
      await apiClient.post("/customer/wishlist", hotel);
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback restoreWishlist to local store:", e);
    }
    await delay();
    updateCustomerData((data) => {
      if (!data.wishlist.some((item) => item.id === hotel.id || item.hotelId === hotel.hotelId)) data.wishlist.push(hotel);
    });
  },

  redeemVoucher: async (id: string): Promise<void> => {
    try {
      await apiClient.post("/customer/loyalty/redeem", { voucherId: id });
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback redeemVoucher to local store:", e);
    }
    await delay();
    updateCustomerData((data) => {
      const voucher = data.vouchers.find((item) => item.id === id);
      if (!voucher || data.loyalty.points < voucher.points) throw new Error("Số điểm hiện tại không đủ.");
      data.loyalty.points -= voucher.points;
      data.myVouchers.unshift({
        code: `MEGO-${crypto.randomUUID().slice(0, 6).toUpperCase()}`,
        name: voucher.name,
        expiresAt: voucher.expiresAt,
        status: "ACTIVE",
      });
      data.loyalty.pointHistory.unshift({
        id: crypto.randomUUID(),
        date: new Date().toISOString().slice(0, 10),
        reason: `Đổi ${voucher.name}`,
        points: -voucher.points,
        bookingCode: "—",
      });
    });
  },

  submitReview: async (bookingId: string, rating: number, comment: string): Promise<any> => {
    try {
      const res = await apiClient.post(`/customer/bookings/${encodeURIComponent(bookingId)}/reviews`, {
        rating,
        comment,
      });
      return res.data;
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] submitReview error:", e);
      throw e;
    }
  },

  getNotifications: async (): Promise<any[]> => {
    try {
      const res = await apiClient.get<any[]>("/customer/notifications");
      if (res.data) return res.data;
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] Fallback getNotifications:", e);
    }
    return [];
  },

  markNotificationRead: async (id: string): Promise<void> => {
    try {
      await apiClient.put(`/customer/notifications/${encodeURIComponent(id)}/read`);
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] markNotificationRead error:", e);
    }
  },

  markAllNotificationsRead: async (): Promise<void> => {
    try {
      await apiClient.put("/customer/notifications/read-all");
    } catch (e) {
      rethrowClientError(e);
      console.warn("[customerApi] markAllNotificationsRead error:", e);
    }
  },

  exportCustomerData: () => exportCustomerData(),
  importCustomerData: (value: unknown) => importCustomerData(value),
  resetCustomerData: () => resetStore(),
};
