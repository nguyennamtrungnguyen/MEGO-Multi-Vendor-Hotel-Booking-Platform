package com.mego.backend.hotel.internal.service;

import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.domain.AmenityScope;
import com.mego.backend.hotel.internal.dto.*;
import com.mego.backend.hotel.internal.entity.*;
import com.mego.backend.hotel.internal.repository.*;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.entity.RoomTypeImage;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeImageRepository;
import com.mego.backend.shared.dto.PageResultDto;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class HotelGuestService {

    private final HotelRepository hotelRepository;
    private final HotelPolicyRepository policyRepository;
    private final HotelImageRepository imageRepository;
    private final DestinationRepository destinationRepository;
    private final AmenityRepository amenityRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomTypeImageRepository roomTypeImageRepository;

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
        List<HotelSummaryDto> dtoList = filtered.stream()
                .map(this::mapToSummaryDto)
                .collect(Collectors.toList());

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

        return hotels.stream()
                .map(this::mapToSummaryDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public HotelSummaryDto getHotelDetail(String idOrSlug) {
        Hotel hotel = findHotelByIdOrSlug(idOrSlug);
        HotelSummaryDto dto = mapToSummaryDto(hotel);

        // Nạp chi tiết các loại phòng (rooms)
        List<RoomType> roomTypes = roomTypeRepository.findByHotelIdAndActiveTrue(hotel.getId());
        Map<Long, List<HotelRoomDto.RoomImageItemDto>> imagesByRoomTypeId = getRoomImagesByTypeId(roomTypes);
        Map<Long, List<Amenity>> amenitiesByRoomTypeId = getRoomAmenitiesByTypeId(roomTypes);
        List<HotelRoomDto> roomDtos = roomTypes.stream()
                .map(rt -> mapRoomTypeToDto(
                        hotel,
                        rt,
                        imagesByRoomTypeId.getOrDefault(rt.getId(), List.of()),
                        amenitiesByRoomTypeId.getOrDefault(rt.getId(), List.of())
                ))
                .collect(Collectors.toList());

        dto.setRooms(roomDtos);
        return dto;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getRoomDetail(String hotelIdOrSlug, String roomId) {
        Hotel hotel = findHotelByIdOrSlug(hotelIdOrSlug);
        HotelSummaryDto hotelDto = mapToSummaryDto(hotel);

        List<RoomType> roomTypes = roomTypeRepository.findByHotelIdAndActiveTrue(hotel.getId());
        if (roomTypes.isEmpty()) {
            throw new ResourceNotFoundException("Khách sạn hiện chưa có phòng khả dụng.");
        }

        RoomType matchedRoom = roomTypes.stream()
                .filter(rt -> String.valueOf(rt.getId()).equals(roomId)
                        || getPublicRoomId(rt).equals(roomId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Loại phòng", "id", roomId));

        Map<Long, List<HotelRoomDto.RoomImageItemDto>> roomImages =
                getRoomImagesByTypeId(List.of(matchedRoom));
        Map<Long, List<Amenity>> roomAmenities = getRoomAmenitiesByTypeId(List.of(matchedRoom));
        HotelRoomDto roomDto = mapRoomTypeToDto(
                hotel,
                matchedRoom,
                roomImages.getOrDefault(matchedRoom.getId(), List.of()),
                roomAmenities.getOrDefault(matchedRoom.getId(), List.of())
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

        // Giá cơ bản và giá gốc từ room types
        Optional<RoomType> lowestRoomOpt = roomTypeRepository.findFirstByHotelIdAndActiveTrueOrderByBasePriceAsc(h.getId());
        BigDecimal pricePerNight = lowestRoomOpt.map(RoomType::getBasePrice).orElse(BigDecimal.valueOf(1450000));
        BigDecimal originalPrice = pricePerNight.multiply(BigDecimal.valueOf(1.3)).setScale(0, RoundingMode.HALF_UP);

        // Images
        List<HotelImage> dbImages = imageRepository.findByHotelIdOrderBySortOrderAscIdAsc(h.getId());
        List<String> imageUrls = dbImages.stream().map(HotelImage::getUrl).collect(Collectors.toList());
        String coverImage;
        if (!imageUrls.isEmpty()) {
            coverImage = imageUrls.get(0);
        } else {
            coverImage = getDefaultCoverImage(h.getSlug());
            imageUrls = getDefaultGalleryImages(h.getSlug());
        }

        // Amenities
        List<String> amenities = h.getAmenities().stream()
                .map(Amenity::getName)
                .collect(Collectors.toList());
        if (amenities.isEmpty()) {
            amenities = List.of("Hồ bơi chân mây", "Ăn sáng buffet", "Đưa đón sân bay", "Wi-Fi miễn phí", "Bãi đỗ xe", "Phòng gym", "Gần biển");
        }

        BigDecimal rating = (h.getAvgRating() != null && h.getAvgRating().compareTo(BigDecimal.ZERO) > 0)
                ? h.getAvgRating()
                : BigDecimal.valueOf(9.2);

        String ratingText = "Xuất sắc";
        if (rating.compareTo(BigDecimal.valueOf(9.5)) >= 0) ratingText = "Tuyệt hảo";
        else if (rating.compareTo(BigDecimal.valueOf(9.0)) >= 0) ratingText = "Xuất sắc";
        else if (rating.compareTo(BigDecimal.valueOf(8.5)) >= 0) ratingText = "Tuyệt vời";
        else if (rating.compareTo(BigDecimal.valueOf(8.0)) >= 0) ratingText = "Rất tốt";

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
                .reviewCount(h.getReviewCount() > 0 ? h.getReviewCount() : 650)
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
                .originalPrice(originalPrice)
                .pricePerNight(pricePerNight)
                .discountPercent(25)
                .isPopular(true)
                .badge("Ưu đãi hôm nay")
                .policies(policyDto)
                .location(HotelSummaryDto.LocationDto.builder()
                        .lat(h.getLatitude() != null ? h.getLatitude() : BigDecimal.valueOf(16.0594))
                        .lng(h.getLongitude() != null ? h.getLongitude() : BigDecimal.valueOf(108.2465))
                        .build())
                .build();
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

    private String getPublicRoomId(RoomType rt) {
        String description = rt.getDescription();
        if (description != null) {
            int separatorIndex = description.indexOf('|');
            if (separatorIndex > 0) {
                String publicId = description.substring(0, separatorIndex).trim();
                if (!publicId.isBlank()) {
                    return publicId;
                }
            }
        }
        return "room-" + rt.getId();
    }

    private HotelRoomDto mapRoomTypeToDto(
            Hotel hotel,
            RoomType rt,
            List<HotelRoomDto.RoomImageItemDto> roomImages,
            List<Amenity> roomAmenities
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

        return HotelRoomDto.builder()
                .id(getPublicRoomId(rt))
                .name(rt.getName())
                .bedType(rt.getBedType())
                .maxGuests(rt.getMaxAdults() + rt.getMaxChildren())
                .areaM2(rt.getAreaM2())
                .originalPrice(null)
                .pricePerNight(rt.getBasePrice())
                .imageUrl(imageUrl)
                .amenities(amenities)
                .freeCancellation(false)
                .breakfastIncluded(false)
                .availableRooms(rt.getTotalRooms())
                .badge(null)
                .view(null)
                .rating(hotel.getAvgRating() != null ? hotel.getAvgRating().doubleValue() : null)
                .images(safeRoomImages)
                .amenityGroups(amenityGroups)
                .perks(List.of())
                .build();
    }

    private String getDefaultCoverImage(String slug) {
        if ("furama-resort-da-nang".equals(slug)) {
            return "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=800&q=80";
        } else if ("intercontinental-danang-sun-peninsula".equals(slug)) {
            return "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=800&q=80";
        } else if ("jw-marriott-phu-quoc".equals(slug)) {
            return "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=800&q=80";
        } else if ("vinpearl-resort-spa-nha-trang".equals(slug)) {
            return "https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?auto=format&fit=crop&w=800&q=80";
        } else if ("dalat-edensee-lake-resort".equals(slug)) {
            return "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=800&q=80";
        } else if ("the-imperial-hotel-vung-tau".equals(slug)) {
            return "https://images.unsplash.com/photo-1571003123894-1f0594d2b5d9?auto=format&fit=crop&w=800&q=80";
        }
        return "https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=800&q=80";
    }

    private List<String> getDefaultGalleryImages(String slug) {
        return List.of(
                getDefaultCoverImage(slug),
                "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?auto=format&fit=crop&w=1200&q=80",
                "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=1200&q=80",
                "https://images.unsplash.com/photo-1571896349842-33c89424de2d?auto=format&fit=crop&w=1200&q=80"
        );
    }
}
