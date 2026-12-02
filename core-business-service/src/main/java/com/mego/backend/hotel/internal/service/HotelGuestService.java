package com.mego.backend.hotel.internal.service;

import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.domain.AmenityScope;
import com.mego.backend.hotel.internal.dto.*;
import com.mego.backend.hotel.internal.entity.*;
import com.mego.backend.hotel.internal.repository.*;
import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.entity.RoomTypeImage;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeImageRepository;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import com.mego.backend.review.ReviewRepository;
import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.shared.dto.PageResultDto;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class HotelGuestService {

    private record PromotionalRoomPrice(
            RoomType roomType, PromotionVoucher voucher, BigDecimal originalPrice, BigDecimal salePrice) {}

    private final HotelRepository hotelRepository;
    private final HotelPolicyRepository policyRepository;
    private final HotelImageRepository imageRepository;
    private final DestinationRepository destinationRepository;
    private final AmenityRepository amenityRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomTypeImageRepository roomTypeImageRepository;
    private final RoomInventoryRepository roomInventoryRepository;
    private final org.springframework.data.redis.core.StringRedisTemplate redisTemplate;
    private final PromotionVoucherRepository promotionVoucherRepository;
    private final ReviewRepository reviewRepository;

    @Transactional(readOnly = true)
    public PageResultDto<HotelSummaryDto> searchHotels(
            String keyword,
            String destination,
            String checkIn,
            String checkOut,
            Integer guests,
            Integer rooms,
            List<Integer> stars,
            List<String> propertyTypes,
            String priceRange,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            BigDecimal minRating,
            List<String> amenities,
            List<String> policies,
            String sort,
            int page,
            int limit
    ) {
        List<Hotel> allHotels = hotelRepository.findAll();

        // 1. Chỉ lấy khách sạn APPROVED và ACTIVE
        List<Hotel> filtered = allHotels.stream()
                .filter(h -> h.isActive() && h.getApprovalStatus() == ApprovalStatus.APPROVED)
                .collect(Collectors.toList());

        LocalDate searchIn = parseDateQuietly(checkIn);
        LocalDate searchOut = parseDateQuietly(checkOut);
        int reqRooms = (rooms != null && rooms > 0) ? rooms : 1;
        if (searchIn != null && searchOut != null && searchOut.isAfter(searchIn)) {
            filtered = filtered.stream().filter(h -> {
                List<RoomType> rts = roomTypeRepository.findByHotelIdAndActiveTrue(h.getId());
                return rts.stream().anyMatch(rt -> calculateEffectiveAvailableRooms(rt, searchIn, searchOut) >= reqRooms);
            }).collect(Collectors.toList());
        }

        // 2. Lọc theo từ khóa / điểm đến
        String query = (destination != null && !destination.isBlank()) ? destination.trim().toLowerCase() :
                       (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase() : "";

        if (!query.isEmpty()) {
            final String normQuery = query.replace(" ", "");
            List<Hotel> queryMatched = filtered.stream().filter(h -> {
                String name = h.getName().toLowerCase();
                String addr = (h.getAddress() != null) ? h.getAddress().toLowerCase() : "";
                String destName = (h.getDestination() != null) ? h.getDestination().getName().toLowerCase() : "";
                String destProvince = (h.getDestination() != null && h.getDestination().getProvince() != null) ?
                        h.getDestination().getProvince().toLowerCase() : "";
                String destNorm = destName.replace(" ", "");

                return name.contains(query) ||
                        destName.contains(query) ||
                        query.contains(destName) ||
                        destProvince.contains(query) ||
                        destNorm.contains(normQuery) ||
                        normQuery.contains(destNorm) ||
                        addr.contains(query);
            }).collect(Collectors.toList());

            if (!queryMatched.isEmpty()) {
                filtered = queryMatched;
            }
        }

        // 3. Lọc theo Property Type
        if (propertyTypes != null && !propertyTypes.isEmpty()) {
            filtered = filtered.stream().filter(h -> {
                String pt = (h.getPropertyType() != null) ? h.getPropertyType().toLowerCase() : "hotel";
                return propertyTypes.stream().anyMatch(t -> t.equalsIgnoreCase(pt));
            }).collect(Collectors.toList());
        }

        // 4. Lọc theo Số sao (Stars)
        if (stars != null && !stars.isEmpty()) {
            filtered = filtered.stream().filter(h -> stars.contains(h.getStarRating())).collect(Collectors.toList());
        }

        // Convert sang DTO để lọc theo giá và chính sách
        LocalDate inDate = parseDateQuietly(checkIn);
        LocalDate outDate = parseDateQuietly(checkOut);
        if (inDate == null) inDate = LocalDate.now();
        if (outDate == null || !outDate.isAfter(inDate)) outDate = inDate.plusDays(1);
        List<HotelSummaryDto> dtoList = mapToSummaryDtos(
                filtered,
                findValidPromotions(filtered.stream().map(Hotel::getId).collect(Collectors.toList())),
                inDate,
                outDate
        );

        // 5. Lọc theo Khoảng giá (Price range)
        if (priceRange != null && !priceRange.isBlank()) {
            switch (priceRange) {
                case "under-500k":
                    dtoList = dtoList.stream()
                            .filter(d -> d.getPricePerNight() != null && d.getPricePerNight().compareTo(BigDecimal.valueOf(500000)) < 0)
                            .collect(Collectors.toList());
                    break;
                case "500k-1m":
                    dtoList = dtoList.stream()
                            .filter(d -> d.getPricePerNight() != null &&
                                    d.getPricePerNight().compareTo(BigDecimal.valueOf(500000)) >= 0 &&
                                    d.getPricePerNight().compareTo(BigDecimal.valueOf(1000000)) <= 0)
                            .collect(Collectors.toList());
                    break;
                case "1m-2m":
                    dtoList = dtoList.stream()
                            .filter(d -> d.getPricePerNight() != null &&
                                    d.getPricePerNight().compareTo(BigDecimal.valueOf(1000000)) >= 0 &&
                                    d.getPricePerNight().compareTo(BigDecimal.valueOf(2000000)) <= 0)
                            .collect(Collectors.toList());
                    break;
                case "over-2m":
                    dtoList = dtoList.stream()
                            .filter(d -> d.getPricePerNight() != null && d.getPricePerNight().compareTo(BigDecimal.valueOf(2000000)) > 0)
                            .collect(Collectors.toList());
                    break;
            }
        } else {
            if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) > 0) {
                dtoList = dtoList.stream()
                        .filter(d -> d.getPricePerNight() != null && d.getPricePerNight().compareTo(minPrice) >= 0)
                        .collect(Collectors.toList());
            }
            if (maxPrice != null && maxPrice.compareTo(BigDecimal.valueOf(15000000)) < 0) {
                dtoList = dtoList.stream()
                        .filter(d -> d.getPricePerNight() != null && d.getPricePerNight().compareTo(maxPrice) <= 0)
                        .collect(Collectors.toList());
            }
        }

        // 5b. Lọc theo Điểm đánh giá (minRating)
        if (minRating != null && minRating.compareTo(BigDecimal.ZERO) > 0) {
            dtoList = dtoList.stream()
                    .filter(d -> d.getRating() != null && d.getRating().compareTo(minRating) >= 0)
                    .collect(Collectors.toList());
        }

        // 6. Lọc theo Tiện nghi (Amenities)
        if (amenities != null && !amenities.isEmpty()) {
            dtoList = dtoList.stream().filter(d -> {
                if (d.getAmenities() == null || d.getAmenities().isEmpty()) return false;
                List<String> hotelAm = d.getAmenities().stream().map(String::toLowerCase).collect(Collectors.toList());
                return amenities.stream().allMatch(reqAm ->
                        hotelAm.stream().anyMatch(hAm -> hAm.contains(reqAm.toLowerCase())));
            }).collect(Collectors.toList());
        }

        // 7. Lọc theo Chính sách (Policies)
        if (policies != null && !policies.isEmpty()) {
            dtoList = dtoList.stream().filter(d -> {
                HotelPolicyDto p = d.getPolicies();
                if (p == null) return false;
                for (String policyKey : policies) {
                    if ("free-cancellation".equalsIgnoreCase(policyKey) && !p.isFreeCancellation()) return false;
                    if ("pay-at-hotel".equalsIgnoreCase(policyKey) && !p.isPayAtHotel()) return false;
                    if ("breakfast".equalsIgnoreCase(policyKey) && !p.isBreakfastIncluded()) return false;
                }
                return true;
            }).collect(Collectors.toList());
        }

        // 8. Sắp xếp (Sorting)
        String sortOption = (sort != null) ? sort : "recommended";
        dtoList.sort((a, b) -> {
            switch (sortOption) {
                case "price-asc":
                    return a.getPricePerNight().compareTo(b.getPricePerNight());
                case "price-desc":
                    return b.getPricePerNight().compareTo(a.getPricePerNight());
                case "rating-desc":
                    return b.getRating().compareTo(a.getRating());
                case "stars-desc":
                    return Integer.compare(b.getStars(), a.getStars());
                case "recommended":
                default:
                    if (a.isPopular() && !b.isPopular()) return -1;
                    if (!a.isPopular() && b.isPopular()) return 1;
                    return b.getRating().compareTo(a.getRating());
            }
        });

        // 9. Phân trang (Pagination)
        long total = dtoList.size();
        int safeLimit = (limit > 0) ? limit : 6;
        int safePage = Math.max(1, page);
        int totalPages = (int) Math.ceil((double) total / safeLimit);
        if (totalPages == 0) totalPages = 1;

        int startIndex = (safePage - 1) * safeLimit;
        List<HotelSummaryDto> paginatedItems;
        if (startIndex >= total) {
            paginatedItems = Collections.emptyList();
        } else {
            paginatedItems = dtoList.subList(startIndex, Math.min(startIndex + safeLimit, (int) total));
        }

        return PageResultDto.<HotelSummaryDto>builder()
                .items(paginatedItems)
                .total(total)
                .page(safePage)
                .totalPages(totalPages)
                .limit(safeLimit)
                .build();
    }

    @Transactional(readOnly = true)
    public List<HotelSummaryDto> getFeaturedHotels(String city) {
        List<Hotel> hotels = hotelRepository.findAll().stream()
                .filter(h -> h.isActive() && h.getApprovalStatus() == ApprovalStatus.APPROVED)
                .collect(Collectors.toList());

        if (city != null && !city.isBlank() && !"Tất cả".equalsIgnoreCase(city)) {
            hotels = hotels.stream().filter(h -> {
                String cityName = (h.getDestination() != null) ? h.getDestination().getName() : "";
                return cityName.equalsIgnoreCase(city) ||
                        (h.getAddress() != null && h.getAddress().toLowerCase().contains(city.toLowerCase()));
            }).collect(Collectors.toList());
        }

        return mapToSummaryDtos(hotels);
    }

    @Transactional(readOnly = true)
    public HotelSummaryDto getHotelDetail(String idOrSlug) {
        return getHotelDetail(idOrSlug, null, null);
    }

    @Transactional(readOnly = true)
    public HotelSummaryDto getHotelDetail(String idOrSlug, String checkIn, String checkOut) {
        Hotel hotel = findHotelByIdOrSlug(idOrSlug);
        List<PromotionVoucher> validPromotions = findValidPromotions(List.of(hotel.getId()));
        LocalDate inDate = parseDateQuietly(checkIn);
        LocalDate outDate = parseDateQuietly(checkOut);
        if (inDate == null) inDate = LocalDate.now();
        if (outDate == null || !outDate.isAfter(inDate)) outDate = inDate.plusDays(1);

        HotelSummaryDto dto = mapToSummaryDtos(List.of(hotel), validPromotions, inDate, outDate).get(0);

        // Nạp chi tiết các loại phòng (rooms)
        List<RoomType> roomTypes = roomTypeRepository.findByHotelIdAndActiveTrue(hotel.getId());
        Map<Long, List<HotelRoomDto.RoomImageItemDto>> imagesByRoomTypeId = getRoomImagesByTypeId(roomTypes);
        Map<Long, List<Amenity>> amenitiesByRoomTypeId = getRoomAmenitiesByTypeId(roomTypes);
        final LocalDate finalIn = inDate;
        final LocalDate finalOut = outDate;
        List<HotelRoomDto> roomDtos = roomTypes.stream()
                .map(rt -> mapRoomTypeToDto(
                        hotel,
                        rt,
                        imagesByRoomTypeId.getOrDefault(rt.getId(), List.of()),
                        amenitiesByRoomTypeId.getOrDefault(rt.getId(), List.of()),
                        validPromotions,
                        finalIn,
                        finalOut
                ))
                .collect(Collectors.toList());

        dto.setRooms(roomDtos);
        return dto;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getRoomDetail(String hotelIdOrSlug, String roomId) {
        return getRoomDetail(hotelIdOrSlug, roomId, null, null);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getRoomDetail(String hotelIdOrSlug, String roomId, String checkIn, String checkOut) {
        Hotel hotel = findHotelByIdOrSlug(hotelIdOrSlug);
        List<PromotionVoucher> validPromotions = findValidPromotions(List.of(hotel.getId()));
        HotelSummaryDto hotelDto = mapToSummaryDtos(List.of(hotel), validPromotions).get(0);

        LocalDate inDate = parseDateQuietly(checkIn);
        LocalDate outDate = parseDateQuietly(checkOut);
        if (inDate == null) inDate = LocalDate.now();
        if (outDate == null || !outDate.isAfter(inDate)) outDate = inDate.plusDays(1);

        List<RoomType> roomTypes = roomTypeRepository.findByHotelIdAndActiveTrue(hotel.getId());
        if (roomTypes.isEmpty()) {
            throw new ResourceNotFoundException("Khách sạn hiện chưa có phòng khả dụng.");
        }

        // Nhận "5", "room-5", mã kiểu cũ, hoặc fallback sang hạng phòng đầu tiên của khách sạn nếu thẻ phòng từ AI fallback lệch ID
        RoomType matchedRoom = roomTypes.stream()
                .filter(rt -> rt.matchesPublicId(roomId))
                .findFirst()
                .orElseGet(() -> roomTypes.stream()
                        .min(Comparator.comparing(
                                rt -> rt.getBasePrice() != null ? rt.getBasePrice() : BigDecimal.ZERO
                        ))
                        .orElse(roomTypes.get(0)));

        Map<Long, List<HotelRoomDto.RoomImageItemDto>> roomImages =
                getRoomImagesByTypeId(List.of(matchedRoom));
        Map<Long, List<Amenity>> roomAmenities = getRoomAmenitiesByTypeId(List.of(matchedRoom));
        HotelRoomDto roomDto = mapRoomTypeToDto(
                hotel,
                matchedRoom,
                roomImages.getOrDefault(matchedRoom.getId(), List.of()),
                roomAmenities.getOrDefault(matchedRoom.getId(), List.of()),
                validPromotions,
                inDate,
                outDate
        );

        Map<String, Object> result = new HashMap<>();
        result.put("hotel", hotelDto);
        result.put("room", roomDto);
        return result;
    }

    private Hotel findHotelByIdOrSlug(String idOrSlug) {
        if (idOrSlug == null || idOrSlug.isBlank()) {
            List<Hotel> all = hotelRepository.findAll();
            if (!all.isEmpty()) return all.get(0);
            throw new IllegalArgumentException("Không tìm thấy thông tin khách sạn.");
        }

        // Kiểm tra xem có phải id số không
        try {
            Long numericId = Long.parseLong(idOrSlug);
            Optional<Hotel> byId = hotelRepository.findById(numericId);
            if (byId.isPresent()) return byId.get();
        } catch (NumberFormatException ignored) {}

        // Tìm theo slug
        Optional<Hotel> bySlug = hotelRepository.findBySlug(idOrSlug);
        if (bySlug.isPresent()) return bySlug.get();

        // Tìm kiếm gần đúng theo slug hoặc name
        return hotelRepository.findAll().stream()
                .filter(h -> h.getSlug().toLowerCase().contains(idOrSlug.toLowerCase()) ||
                        idOrSlug.toLowerCase().contains(h.getSlug().toLowerCase()) ||
                        h.getName().toLowerCase().contains(idOrSlug.toLowerCase()))
                .findFirst()
                .orElseGet(() -> hotelRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy khách sạn.")));
    }

    public HotelSummaryDto mapToSummaryDto(Hotel h) {
        return mapToSummaryDto(h, null, null);
    }

    public HotelSummaryDto mapToSummaryDto(Hotel h, LocalDate checkInDate, LocalDate checkOutDate) {
        String city = (h.getDestination() != null) ? h.getDestination().getName() : "Đà Nẵng";
        String district = "Trung tâm";
        if (h.getAddress() != null) {
            if (h.getAddress().contains("Sơn Trà")) district = "Sơn Trà";
            else if (h.getAddress().contains("Ngũ Hành Sơn")) district = "Ngũ Hành Sơn";
            else if (h.getAddress().contains("Hải Châu")) district = "Hải Châu";
            else if (h.getAddress().contains("An Thới") || h.getAddress().contains("Bãi Khem")) district = "An Thới";
            else if (h.getAddress().contains("Hòn Tre") || h.getAddress().contains("Vĩnh Nguyên")) district = "Hòn Tre";
            else if (h.getAddress().contains("Hồ Tuyền Lâm") || h.getAddress().contains("Phường 4")) district = "Hồ Tuyền Lâm";
            else if (h.getAddress().contains("Thắng Tam") || h.getAddress().contains("Bãi Sau")) district = "Bãi Sau";
            else if (h.getAddress().contains("Quận 1")) district = "Quận 1";
        }

        // Policy
        Optional<HotelPolicy> policyOpt = policyRepository.findByHotelId(h.getId());
        HotelPolicyDto policyDto;
        if (policyOpt.isPresent()) {
            HotelPolicy p = policyOpt.get();
            policyDto = HotelPolicyDto.builder()
                    .freeCancellation(p.isRefundable() && p.getFreeCancelBeforeHours() > 0)
                    .payAtHotel(p.isAllowPayAtHotel())
                    .breakfastIncluded(p.getOtherRules() != null && p.getOtherRules().toLowerCase().contains("sáng"))
                    .checkInTime((p.getCheckInFrom() != null) ? p.getCheckInFrom().toString().substring(0, 5) : h.getCheckInTime())
                    .checkOutTime((p.getCheckOutUntil() != null) ? p.getCheckOutUntil().toString().substring(0, 5) : h.getCheckOutTime())
                    .childPolicy(p.getChildPolicy())
                    .petPolicy(p.getPetPolicy())
                    .otherRules(p.getOtherRules())
                    .build();
        } else {
            policyDto = HotelPolicyDto.builder()
                    .freeCancellation(true)
                    .payAtHotel(true)
                    .breakfastIncluded(true)
                    .checkInTime(h.getCheckInTime() != null ? h.getCheckInTime() : "14:00")
                    .checkOutTime(h.getCheckOutTime() != null ? h.getCheckOutTime() : "12:00")
                    .build();
        }

        // Giá cơ bản theo ngày đã chọn từ room_inventory (fallback basePrice)
        List<RoomType> activeRooms = roomTypeRepository.findByHotelIdAndActiveTrue(h.getId());
        BigDecimal pricePerNight = activeRooms.stream()
                .map(rt -> resolveEffectiveNightlyPrice(rt, checkInDate, checkOutDate))
                .filter(Objects::nonNull)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.valueOf(1450000));
        // Images
        List<HotelImage> dbImages = imageRepository.findByHotelIdOrderBySortOrderAscIdAsc(h.getId());
        List<String> imageUrls = dbImages.stream().map(HotelImage::getUrl).collect(Collectors.toList());
        String coverImage = imageUrls.isEmpty() ? null : imageUrls.get(0);

        // Amenities
        List<String> amenities = h.getAmenities().stream()
                .map(Amenity::getName)
                .collect(Collectors.toList());
        if (amenities.isEmpty()) {
            amenities = List.of("Hồ bơi chân mây", "Ăn sáng buffet", "Đưa đón sân bay", "Wi-Fi miễn phí", "Bãi đỗ xe", "Phòng gym", "Gần biển");
        }

        ReviewRepository.HotelReviewSummary reviewSummary =
                reviewRepository.summarizeByHotelIdAndStatus(h.getId(), ReviewStatus.VISIBLE);
        long visibleReviewCount = reviewSummary.getReviewCount();
        int actualReviewCount = Math.toIntExact(visibleReviewCount);
        BigDecimal rating;
        if (visibleReviewCount > 0 && reviewSummary.getAverageRating() != null) {
            rating = BigDecimal.valueOf(reviewSummary.getAverageRating()).setScale(1, RoundingMode.HALF_UP);
        } else if (h.getAvgRating() != null && h.getAvgRating().compareTo(BigDecimal.ZERO) > 0) {
            rating = h.getAvgRating();
            actualReviewCount = h.getReviewCount();
        } else {
            rating = BigDecimal.ZERO;
            actualReviewCount = 0;
        }

        String ratingText = "Chưa có đánh giá";
        if (rating.compareTo(BigDecimal.valueOf(9.5)) >= 0) ratingText = "Tuyệt hảo";
        else if (rating.compareTo(BigDecimal.valueOf(9.0)) >= 0) ratingText = "Xuất sắc";
        else if (rating.compareTo(BigDecimal.valueOf(8.5)) >= 0) ratingText = "Tuyệt vời";
        else if (rating.compareTo(BigDecimal.valueOf(8.0)) >= 0) ratingText = "Rất tốt";
        else if (rating.compareTo(BigDecimal.valueOf(7.0)) >= 0) ratingText = "Tốt";
        else if (rating.compareTo(BigDecimal.valueOf(6.0)) >= 0) ratingText = "Hài lòng";
        else if (rating.compareTo(BigDecimal.ZERO) > 0) ratingText = "Trung bình";

        String distCenter = (h.getDistanceToCenterKm() != null)
                ? "Cách trung tâm " + h.getDistanceToCenterKm() + "km"
                : "Cách trung tâm 2.5km";

        return HotelSummaryDto.builder()
                .id(h.getSlug())
                .name(h.getName())
                .slug(h.getSlug())
                .city(city)
                .district(district)
                .address(h.getAddress())
                .propertyType(h.getPropertyType() != null ? h.getPropertyType() : "hotel")
                .stars(h.getStarRating())
                .rating(rating)
                .reviewCount(actualReviewCount)
                .ratingText(ratingText)
                .images(imageUrls)
                .coverImage(coverImage)
                .amenities(amenities)
                .description(h.getDescription())
                .shortDescription(h.getDescription() != null && h.getDescription().length() > 80
                        ? h.getDescription().substring(0, 80) + "..."
                        : h.getDescription())
                .distanceToBeach(city.equals("Đà Lạt") ? "Gần hồ Tuyền Lâm" : "Mặt biển Mỹ Khê")
                .distanceToCenter(distCenter)
                .pricePerNight(pricePerNight)
                .isPopular(true)
                .policies(policyDto)
                .location(HotelSummaryDto.LocationDto.builder()
                        .lat(h.getLatitude() != null ? h.getLatitude() : BigDecimal.valueOf(16.0594))
                        .lng(h.getLongitude() != null ? h.getLongitude() : BigDecimal.valueOf(108.2465))
                        .build())
                .build();
    }

    private List<HotelSummaryDto> mapToSummaryDtos(List<Hotel> hotels) {
        return mapToSummaryDtos(hotels, findValidPromotions(hotels.stream()
                .map(Hotel::getId)
                .collect(Collectors.toList())));
    }

    private List<HotelSummaryDto> mapToSummaryDtos(
            List<Hotel> hotels,
            List<PromotionVoucher> validVouchers
    ) {
        return mapToSummaryDtos(hotels, validVouchers, null, null);
    }

    private List<HotelSummaryDto> mapToSummaryDtos(
            List<Hotel> hotels,
            List<PromotionVoucher> validVouchers,
            LocalDate checkInDate,
            LocalDate checkOutDate
    ) {
        List<HotelSummaryDto> summaries = hotels.stream()
                .map(h -> mapToSummaryDto(h, checkInDate, checkOutDate))
                .collect(Collectors.toList());
        if (hotels.isEmpty()) {
            return summaries;
        }

        Map<Long, List<PromotionVoucher>> vouchersByHotelId = validVouchers.stream()
                .collect(Collectors.groupingBy(PromotionVoucher::getHotelId));

        for (int i = 0; i < hotels.size(); i++) {
            Hotel hotel = hotels.get(i);
            List<PromotionVoucher> hotelVouchers = vouchersByHotelId.get(hotel.getId());
            if (hotelVouchers == null || hotelVouchers.isEmpty()) {
                continue;
            }

            PromotionVoucher voucher = hotelVouchers.stream()
                    .max(promotionPriority())
                    .orElse(null);
            if (voucher == null) {
                continue;
            }
            HotelSummaryDto summary = summaries.get(i);
            summary.setBadge("Ưu đãi");
            summary.setPromotionCode(voucher.getCode());
            summary.setPromotionType(voucher.getType().name());
            summary.setPromotionValue(voucher.getValue());
            if (voucher.getType() == VoucherType.PERCENT) {
                summary.setDiscountPercent(voucher.getValue().intValue());
            }
            applyBestRoomSalePrice(summary, hotel, hotelVouchers, checkInDate, checkOutDate);
        }

        return summaries;
    }

    private List<PromotionVoucher> findValidPromotions(List<Long> hotelIds) {
        if (hotelIds.isEmpty()) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        return promotionVoucherRepository
                .findByHotelIdInAndActiveTrueAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        hotelIds, today, today)
                .stream()
                .filter(voucher -> voucher.getUsageLimit() == null
                        || voucher.getUsedCount() < voucher.getUsageLimit())
                .collect(Collectors.toList());
    }

    private static Comparator<PromotionVoucher> promotionPriority() {
        return Comparator
                .comparingInt((PromotionVoucher candidate) ->
                        candidate.getType() == VoucherType.PERCENT ? 1 : 0)
                .thenComparing(PromotionVoucher::getValue);
    }

    private void applyBestRoomSalePrice(
            HotelSummaryDto summary, Hotel hotel, List<PromotionVoucher> vouchers,
            LocalDate checkInDate, LocalDate checkOutDate) {
        PromotionalRoomPrice bestSale = roomTypeRepository.findByHotelIdAndActiveTrue(hotel.getId()).stream()
                .flatMap(roomType -> {
                    BigDecimal effectivePrice = resolveEffectiveNightlyPrice(roomType, checkInDate, checkOutDate);
                    return vouchers.stream()
                            .filter(voucher -> appliesToRoomType(voucher, roomType))
                            .map(voucher -> discountedNightlyPrice(roomType, effectivePrice, voucher))
                            .filter(Objects::nonNull);
                })
                .min(Comparator.comparing(PromotionalRoomPrice::salePrice))
                .orElse(null);
        if (bestSale == null || bestSale.salePrice().compareTo(summary.getPricePerNight()) >= 0) {
            return;
        }

        BigDecimal discount = bestSale.originalPrice().subtract(bestSale.salePrice());
        int discountPercent = discount.multiply(BigDecimal.valueOf(100))
                .divide(bestSale.originalPrice(), 0, java.math.RoundingMode.HALF_UP)
                .intValue();
        summary.setOriginalPrice(bestSale.originalPrice());
        summary.setPricePerNight(bestSale.salePrice());
        summary.setDiscountPercent(discountPercent);
        summary.setPromotionCode(bestSale.voucher().getCode());
        summary.setPromotionType(bestSale.voucher().getType().name());
        summary.setPromotionValue(bestSale.voucher().getValue());
    }

    private static boolean appliesToRoomType(PromotionVoucher voucher, RoomType roomType) {
        return voucher.getRoomTypeIds() == null
                || voucher.getRoomTypeIds().isEmpty()
                || voucher.getRoomTypeIds().contains(roomType.getId());
    }

    private static PromotionalRoomPrice discountedNightlyPrice(
            RoomType roomType, PromotionVoucher voucher) {
        return discountedNightlyPrice(roomType, roomType.getBasePrice(), voucher);
    }

    private static PromotionalRoomPrice discountedNightlyPrice(
            RoomType roomType, BigDecimal basePrice, PromotionVoucher voucher) {
        if (basePrice == null
                || voucher.getType() != VoucherType.PERCENT
                || voucher.getValue() == null
                || voucher.getValue().signum() <= 0
                || voucher.getMaxDiscount() != null
                || voucher.getMinNights() > 1
                || (voucher.getWeekdays() != null && !voucher.getWeekdays().isEmpty())) {
            return null;
        }
        BigDecimal discount = basePrice.multiply(voucher.getValue())
                .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                .min(basePrice);
        return new PromotionalRoomPrice(roomType, voucher, basePrice, basePrice.subtract(discount));
    }

    private BigDecimal resolveEffectiveNightlyPrice(RoomType rt, LocalDate checkIn, LocalDate checkOut) {
        BigDecimal fallback = rt.getBasePrice() != null ? rt.getBasePrice() : BigDecimal.ZERO;
        if (rt.getId() == null || checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            return fallback;
        }
        List<RoomInventory> nights = roomInventoryRepository.findByRoomTypeIdAndDateBetween(
                rt.getId(), checkIn, checkOut);
        Map<LocalDate, RoomInventory> inventoryByDate = new HashMap<>();
        for (RoomInventory night : nights) {
            inventoryByDate.put(night.getDate(), night);
        }
        BigDecimal total = BigDecimal.ZERO;
        long count = 0;
        for (LocalDate d = checkIn; d.isBefore(checkOut); d = d.plusDays(1)) {
            RoomInventory night = inventoryByDate.get(d);
            BigDecimal price = (night != null && night.getEffectivePrice() != null)
                    ? night.getEffectivePrice()
                    : fallback;
            total = total.add(price);
            count++;
        }
        if (count <= 0) {
            return fallback;
        }
        return total.divide(BigDecimal.valueOf(count), 0, java.math.RoundingMode.HALF_UP);
    }

    private Map<Long, List<HotelRoomDto.RoomImageItemDto>> getRoomImagesByTypeId(List<RoomType> roomTypes) {
        List<RoomType> validRoomTypes = roomTypes == null
                ? List.of()
                : roomTypes.stream().filter(Objects::nonNull).toList();
        List<Long> roomTypeIds = validRoomTypes.stream()
                .map(RoomType::getId)
                .filter(Objects::nonNull)
                .toList();
        if (roomTypeIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, String> roomNamesById = validRoomTypes.stream()
                .filter(rt -> rt.getId() != null)
                .collect(Collectors.toMap(
                        RoomType::getId,
                        rt -> Objects.toString(rt.getName(), ""),
                        (first, ignored) -> first
                ));
        Map<Long, List<HotelRoomDto.RoomImageItemDto>> imagesByRoomTypeId = new HashMap<>();
        for (RoomTypeImage image : roomTypeImageRepository.findOrderedByRoomTypeIds(roomTypeIds)) {
            if (image == null
                    || image.getRoomType() == null
                    || image.getRoomType().getId() == null
                    || image.getUrl() == null
                    || image.getUrl().isBlank()) {
                continue;
            }

            Long roomTypeId = image.getRoomType().getId();
            imagesByRoomTypeId.computeIfAbsent(roomTypeId, ignored -> new ArrayList<>())
                    .add(new HotelRoomDto.RoomImageItemDto(
                            image.getUrl(),
                            roomNamesById.getOrDefault(roomTypeId, "")
                    ));
        }
        return imagesByRoomTypeId;
    }

    private Map<Long, List<Amenity>> getRoomAmenitiesByTypeId(List<RoomType> roomTypes) {
        List<Long> roomTypeIds = roomTypes == null
                ? List.of()
                : roomTypes.stream()
                        .filter(Objects::nonNull)
                        .map(RoomType::getId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();
        if (roomTypeIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, Set<Long>> amenityIdsByRoomTypeId = new HashMap<>();
        Set<Long> amenityIds = new HashSet<>();
        for (Object[] row : roomTypeRepository.findAmenityIdsByRoomTypeIds(roomTypeIds)) {
            if (row == null || row.length < 2 || !(row[0] instanceof Number) || !(row[1] instanceof Number)) {
                continue;
            }
            Long roomTypeId = ((Number) row[0]).longValue();
            Long amenityId = ((Number) row[1]).longValue();
            amenityIdsByRoomTypeId.computeIfAbsent(roomTypeId, ignored -> new LinkedHashSet<>()).add(amenityId);
            amenityIds.add(amenityId);
        }
        if (amenityIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, Amenity> amenitiesById = amenityRepository
                .findByIdInAndScope(amenityIds, AmenityScope.ROOM)
                .stream()
                .collect(Collectors.toMap(Amenity::getId, amenity -> amenity));
        Map<Long, List<Amenity>> amenitiesByRoomTypeId = new HashMap<>();
        amenityIdsByRoomTypeId.forEach((roomTypeId, ids) -> {
            List<Amenity> amenities = ids.stream()
                    .map(amenitiesById::get)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
            if (!amenities.isEmpty()) {
                amenitiesByRoomTypeId.put(roomTypeId, amenities);
            }
        });
        return amenitiesByRoomTypeId;
    }

    /**
     * Mã hạng phòng trả cho trang khách: luôn {@code room-<id>} để form đặt phòng gửi lại được.
     * Trước đây dữ liệu mẫu trả mã dạng chữ lấy từ description (room-furama-deluxe-garden) → đặt phòng báo
     * "Hạng phòng không hợp lệ".
     */
    private String getPublicRoomId(RoomType rt) {
        return rt.publicId();
    }

    private HotelRoomDto mapRoomTypeToDto(
            Hotel hotel,
            RoomType rt,
            List<HotelRoomDto.RoomImageItemDto> roomImages,
            List<Amenity> roomAmenities,
            List<PromotionVoucher> validPromotions
    ) {
        return mapRoomTypeToDto(hotel, rt, roomImages, roomAmenities, validPromotions, null, null);
    }

    private HotelRoomDto mapRoomTypeToDto(
            Hotel hotel,
            RoomType rt,
            List<HotelRoomDto.RoomImageItemDto> roomImages,
            List<Amenity> roomAmenities,
            List<PromotionVoucher> validPromotions,
            LocalDate checkInDate,
            LocalDate checkOutDate
    ) {
        List<HotelRoomDto.RoomImageItemDto> safeRoomImages = roomImages == null
                ? List.of()
                : roomImages.stream()
                        .filter(Objects::nonNull)
                        .filter(image -> image.getUrl() != null && !image.getUrl().isBlank())
                        .collect(Collectors.toList());
        String imageUrl = safeRoomImages.isEmpty() ? "" : safeRoomImages.get(0).getUrl();

        List<Amenity> safeRoomAmenities = roomAmenities == null
                ? List.of()
                : roomAmenities.stream().filter(Objects::nonNull).toList();
        List<String> amenities = safeRoomAmenities.stream()
                .map(Amenity::getName)
                .filter(Objects::nonNull)
                .toList();
        Map<String, List<Amenity>> amenitiesByCategory = safeRoomAmenities.stream()
                .collect(Collectors.groupingBy(
                        amenity -> amenity.getCategory() == null || amenity.getCategory().isBlank()
                                ? "Tiện nghi phòng"
                                : amenity.getCategory(),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        List<HotelRoomDto.RoomAmenityGroupDto> amenityGroups = amenitiesByCategory.entrySet().stream()
                .map(entry -> new HotelRoomDto.RoomAmenityGroupDto(
                        entry.getKey(),
                        entry.getValue().get(0).getIcon(),
                        entry.getValue().stream().map(Amenity::getName).filter(Objects::nonNull).toList()
                ))
                .toList();

        BigDecimal effectiveNightlyPrice = resolveEffectiveNightlyPrice(rt, checkInDate, checkOutDate);

        List<PromotionVoucher> applicablePromotions = validPromotions.stream()
                .filter(candidate -> appliesToRoomType(candidate, rt))
                .toList();
        PromotionVoucher promotion = applicablePromotions.stream()
                .filter(candidate -> discountedNightlyPrice(rt, effectiveNightlyPrice, candidate) != null)
                .max(promotionPriority())
                .orElseGet(() -> applicablePromotions.stream().max(promotionPriority()).orElse(null));
        PromotionalRoomPrice promotionalPrice = promotion != null
        ? discountedNightlyPrice(rt, effectiveNightlyPrice, promotion)
        : null;

        BigDecimal salePrice = promotionalPrice != null
                ? promotionalPrice.salePrice()
                : null;
        Integer discountPercent = null;
        if (salePrice != null && effectiveNightlyPrice.compareTo(BigDecimal.ZERO) > 0) {
            discountPercent = effectiveNightlyPrice.subtract(salePrice).multiply(BigDecimal.valueOf(100))
                    .divide(effectiveNightlyPrice, 0, java.math.RoundingMode.HALF_UP).intValue();
        } else if (promotion != null && promotion.getType() == VoucherType.PERCENT && promotion.getValue() != null) {
            discountPercent = promotion.getValue().intValue();
        }
        int maxGuests = rt.getMaxAdults() + rt.getMaxChildren();

        return HotelRoomDto.builder()
                .id(getPublicRoomId(rt))
                .name(rt.getName())
                .bedType(rt.getBedType())
                .maxGuests(maxGuests)
                .maxAdults(rt.getMaxAdults())
                .maxChildren(rt.getMaxChildren())
                .areaM2(rt.getAreaM2())
                .originalPrice(salePrice != null ? effectiveNightlyPrice : null)
                .pricePerNight(salePrice != null ? salePrice : effectiveNightlyPrice)
                .discountPercent(discountPercent)
                .promotionCode(promotion != null ? promotion.getCode() : null)
                .promotionType(promotion != null ? promotion.getType().name() : null)
                .promotionValue(promotion != null ? promotion.getValue() : null)
                .imageUrl(imageUrl)
                .amenities(amenities)
                .freeCancellation(false)
                .breakfastIncluded(false)
                .availableRooms(calculateEffectiveAvailableRooms(rt, checkInDate, checkOutDate))
                .badge(promotion != null ? "Mã " + promotion.getCode() : null)
                .view(null)
                .rating(hotel.getAvgRating() != null ? hotel.getAvgRating().doubleValue() : null)
                .images(safeRoomImages)
                .amenityGroups(amenityGroups)
                .perks(List.of())
                .build();
    }

    public int calculateEffectiveAvailableRooms(RoomType rt, LocalDate checkIn, LocalDate checkOut) {
        if (rt == null || !rt.isActive()) return 0;
        int totalRooms = rt.getTotalRooms();
        if (totalRooms <= 0) return 0;

        LocalDate start = checkIn != null ? checkIn : LocalDate.now();
        LocalDate end = (checkOut != null && checkOut.isAfter(start)) ? checkOut : start.plusDays(1);

        List<RoomInventory> nights = roomInventoryRepository.findByRoomTypeIdAndDateBetween(rt.getId(), start, end);
        Map<LocalDate, RoomInventory> inventoryByDate = new HashMap<>();
        for (RoomInventory night : nights) {
            inventoryByDate.put(night.getDate(), night);
        }

        int minAvailable = totalRooms;
        for (LocalDate d = start; d.isBefore(end); d = d.plusDays(1)) {
            RoomInventory inv = inventoryByDate.get(d);
            int availableForNight;
            if (inv != null) {
                if (inv.isClosed()) {
                    return 0;
                }
                availableForNight = inv.getAvailableRooms();
            } else {
                availableForNight = totalRooms;
            }

            int redisHeld = getRedisHeldRooms(rt.getId(), d);
            availableForNight = Math.max(0, availableForNight - redisHeld);

            if (availableForNight < minAvailable) {
                minAvailable = availableForNight;
            }
        }
        return Math.max(0, minAvailable);
    }

    private int getRedisHeldRooms(Long roomTypeId, LocalDate date) {
        try {
            if (redisTemplate == null) return 0;
            String pattern = "hold:room:%d:date:%s:user:*".formatted(roomTypeId, date);
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys == null || keys.isEmpty()) return 0;
            int held = 0;
            for (String k : keys) {
                String val = redisTemplate.opsForValue().get(k);
                if (val != null) {
                    try {
                        held += Integer.parseInt(val.trim());
                    } catch (NumberFormatException ignored) {}
                }
            }
            return held;
        } catch (Exception ex) {
            return 0;
        }
    }

    private LocalDate parseDateQuietly(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            return LocalDate.parse(text.trim());
        } catch (Exception ex) {
            return null;
        }
    }
}
