export type PropertyType =
  | "hotel"
  | "resort"
  | "villa"
  | "apartment"
  | "homestay";

export type StarRating = 1 | 2 | 3 | 4 | 5;

export type SortCriteria =
  | "recommended"
  | "price-asc"
  | "price-desc"
  | "rating-desc"
  | "stars-desc";

export interface RoomImageItem {
  url: string;
  label: string;
}

export interface RoomAmenityGroup {
  groupTitle: string;
  iconName?: string;
  items: string[];
}

export interface HotelRoom {
  id: string;
  name: string;
  bedType: string | null;
  maxGuests: number;
  maxAdults?: number;
  maxChildren?: number;
  areaM2: number | null;
  originalPrice?: number | null;
  pricePerNight: number;
  /** Tổng tiền 1 phòng (chưa thuế, chưa giảm) cho đúng các đêm đã chọn, backend tính theo giá từng ngày */
  stayTotal?: number | null;
  stayNights?: number | null;
  discountPercent?: number | null;
  promotionCode?: string | null;
  promotionType?: "PERCENT" | "FIXED_AMOUNT" | null;
  promotionValue?: number | null;
  imageUrl: string;
  amenities: string[];
  freeCancellation: boolean;
  breakfastIncluded: boolean;
  availableRooms: number;
  subTitle?: string;
  badge?: string | null;
  view?: string | null;
  images?: RoomImageItem[];
  amenityGroups?: RoomAmenityGroup[];
  perks?: string[];
  rating?: number | null;
}

export interface HotelItem {
  id: string;
  name: string;
  slug: string;
  city: string;
  district: string;
  address: string;
  propertyType: PropertyType;
  stars: StarRating;
  rating: number;
  reviewCount: number;
  ratingText: string;
  images: string[];
  coverImage: string;
  amenities: string[];
  description: string;
  shortDescription: string;
  distanceToBeach?: string;
  distanceToCenter?: string;
  originalPrice?: number;
  pricePerNight: number;
  discountPercent?: number;
  promotionCode?: string;
  promotionType?: "PERCENT" | "FIXED_AMOUNT";
  promotionValue?: number;
  isPopular?: boolean;
  badge?: string;
  policies: {
    freeCancellation: boolean;
    payAtHotel: boolean;
    breakfastIncluded: boolean;
    checkInTime: string;
    checkOutTime: string;
  };
  rooms?: HotelRoom[];
  matchScore?: number;
  matchReason?: string;
  location?: {
    lat: number;
    lng: number;
  };
}

export interface HotelFilterState {
  minPrice?: number;
  maxPrice?: number;
  priceRange?: string;
  stars: number[];
  ratingThreshold?: number;
  amenities: string[];
  propertyTypes: PropertyType[];
  policies: string[];
}

export interface HotelSearchParams {
  destination?: string;
  keyword?: string;
  checkIn?: string;
  checkOut?: string;
  guests?: number;
  rooms?: number;
  sort?: SortCriteria;
  page?: number;
  limit?: number;
  view?: "list" | "map";
}

export interface PaginatedResult<T> {
  items: T[];
  total: number;
  page: number;
  totalPages: number;
  limit: number;
}

export interface HotelReview {
  id: string;
  authorName: string;
  rating: number;
  ratingText: string;
  stayDate: string;
  roomType: string;
  travelerType: string;
  comment: string;
  cleanliness: number;
  service: number;
  amenities: number;
  location: number;
  value: number;
}

export interface BookingGuestInfo {
  fullName: string;
  phoneNumber: string;
  email: string;
  specialRequests?: string;
}
