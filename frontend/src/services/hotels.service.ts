import apiClient from "./apiClient";
import type {
  HotelFilterState,
  HotelItem,
  HotelRoom,
  HotelSearchParams,
  PaginatedResult,
} from "../types/accommodation";

export const HotelsService = {
  async fetchHotels(
    params: HotelSearchParams,
    filters?: HotelFilterState,
  ): Promise<PaginatedResult<HotelItem>> {
    const queryParams: Record<string, string | number | undefined> = {
      keyword: params.keyword,
      destination: params.destination,
      checkIn: params.checkIn,
      checkOut: params.checkOut,
      guests: params.guests,
      rooms: params.rooms,
      sort: params.sort,
      page: params.page,
      limit: params.limit,
    };

    if (filters?.stars.length) {
      queryParams.stars = filters.stars.join(",");
    }
    if (filters?.propertyTypes.length) {
      queryParams.types = filters.propertyTypes.join(",");
    }
    if (filters?.amenities.length) {
      queryParams.amenities = filters.amenities.join(",");
    }
    if (filters?.policies.length) {
      queryParams.policies = filters.policies.join(",");
    }
    if (filters?.priceRange) {
      queryParams.priceRange = filters.priceRange;
    }
    if (typeof filters?.minPrice === "number") {
      queryParams.minPrice = filters.minPrice;
    }
    if (typeof filters?.maxPrice === "number") {
      queryParams.maxPrice = filters.maxPrice;
    }
    if (typeof filters?.ratingThreshold === "number" && filters.ratingThreshold > 0) {
      queryParams.minRating = filters.ratingThreshold;
    }

    const res = await apiClient.get<PaginatedResult<HotelItem>>("/hotels", {
      params: queryParams,
    });

    if (!res.data || !Array.isArray(res.data.items)) {
      throw new Error("Danh sách khách sạn trả về không hợp lệ.");
    }
    return res.data;
  },

  async fetchHotelById(
    id: string,
    params?: { checkIn?: string; checkOut?: string }
  ): Promise<HotelItem> {
    const res = await apiClient.get<HotelItem>(`/hotels/${encodeURIComponent(id)}`, {
      params,
    });
    if (!res.data?.id) {
      throw new Error("Không tìm thấy khách sạn.");
    }
    return res.data;
  },

  async fetchRoomById(
    hotelId: string,
    roomId: string,
    params?: { checkIn?: string; checkOut?: string }
  ): Promise<{ hotel: HotelItem; room: HotelRoom } | null> {
    const res = await apiClient.get<{ hotel: HotelItem; room: HotelRoom }>(
      `/hotels/${encodeURIComponent(hotelId)}/rooms/${encodeURIComponent(roomId)}`,
      { params }
    );
    if (!res.data?.hotel || !res.data.room) {
      return null;
    }
    return res.data;
  },

  async searchByVector(query: string, limit: number = 10): Promise<HotelItem[]> {
    const res = await apiClient.get<HotelItem[]>("/hotels/vector-search", {
      params: { q: query, limit },
    });
    if (!Array.isArray(res.data)) {
      throw new Error("Kết quả tìm kiếm AI trả về không hợp lệ.");
    }
    const settled = await Promise.allSettled(
      res.data.map(async (vectorHotel): Promise<HotelItem | null> => {
        const hotelKey = vectorHotel.slug || vectorHotel.id;
        const hotel = await HotelsService.fetchHotelById(hotelKey);
        const resolvedKeys = [hotel.id, hotel.slug]
          .filter(Boolean)
          .map((key) => key.toLowerCase());
        if (!resolvedKeys.includes(hotelKey.toLowerCase())) {
          return null;
        }
        return {
          ...hotel,
          matchScore: vectorHotel.matchScore,
          matchReason: vectorHotel.matchReason,
        };
      }),
    );
    return settled
      .filter(
        (result): result is PromiseFulfilledResult<HotelItem | null> =>
          result.status === "fulfilled" && result.value !== null,
      )
      .map((result) => result.value as HotelItem);
  },

  async fetchFeaturedHotels(city?: string): Promise<HotelItem[]> {
    const res = await apiClient.get<HotelItem[]>("/hotels/featured", {
      params: city && city !== "Tất cả" ? { city } : undefined,
    });
    return Array.isArray(res.data) ? res.data : [];
  },

  async fetchDestinations(): Promise<any[]> {
    try {
      const res = await apiClient.get("/destinations");
      return res.data;
    } catch {
      return [];
    }
  },
};
