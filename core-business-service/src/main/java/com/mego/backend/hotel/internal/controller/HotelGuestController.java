package com.mego.backend.hotel.internal.controller;

import com.mego.backend.hotel.internal.dto.HotelSummaryDto;
import com.mego.backend.hotel.internal.dto.HotelReviewDto;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.hotel.internal.service.HotelGuestService;
import com.mego.backend.review.ReviewRepository;
import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.review.internal.entity.Review;
import com.mego.backend.shared.dto.PageResultDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/hotels")
@RequiredArgsConstructor
public class HotelGuestController {

    private final HotelGuestService hotelGuestService;
    private final ReviewRepository reviewRepository;
    private final HotelRepository hotelRepository;

    @GetMapping
    public ResponseEntity<PageResultDto<HotelSummaryDto>> searchHotels(
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String checkIn,
            @RequestParam(required = false) String checkOut,
            @RequestParam(required = false, defaultValue = "2") Integer guests,
            @RequestParam(required = false, defaultValue = "1") Integer rooms,
            @RequestParam(required = false) String stars,
            @RequestParam(required = false) String types,
            @RequestParam(required = false) String propertyTypes,
            @RequestParam(required = false) String priceRange,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) BigDecimal minRating,
            @RequestParam(required = false) String amenities,
            @RequestParam(required = false) String policies,
            @RequestParam(required = false, defaultValue = "recommended") String sort,
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "6") int limit
    ) {
        List<Integer> starList = null;
        if (stars != null && !stars.isBlank()) {
            starList = Arrays.stream(stars.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(Integer::parseInt)
                    .collect(Collectors.toList());
        }

        List<String> typeList = null;
        String resolvedTypes = (types != null && !types.isBlank()) ? types : propertyTypes;
        if (resolvedTypes != null && !resolvedTypes.isBlank()) {
            typeList = Arrays.stream(resolvedTypes.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
        }

        List<String> amenityList = null;
        if (amenities != null && !amenities.isBlank()) {
            amenityList = Arrays.stream(amenities.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
        }

        List<String> policyList = null;
        if (policies != null && !policies.isBlank()) {
            policyList = Arrays.stream(policies.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
        }

        PageResultDto<HotelSummaryDto> result = hotelGuestService.searchHotels(
                keyword,
                destination,
                checkIn,
                checkOut,
                guests,
                rooms,
                starList,
                typeList,
                priceRange,
                minPrice,
                maxPrice,
                minRating,
                amenityList,
                policyList,
                sort,
                page,
                limit
        );

        return ResponseEntity.ok(result);
    }

    @GetMapping("/featured")
    public ResponseEntity<List<HotelSummaryDto>> getFeaturedHotels(
            @RequestParam(required = false) String city
    ) {
        return ResponseEntity.ok(hotelGuestService.getFeaturedHotels(city));
    }

    @GetMapping("/{idOrSlug}")
    public ResponseEntity<HotelSummaryDto> getHotelDetail(
            @PathVariable String idOrSlug,
            @RequestParam(required = false) String checkIn,
            @RequestParam(required = false) String checkOut
    ) {
        return ResponseEntity.ok(hotelGuestService.getHotelDetail(idOrSlug, checkIn, checkOut));
    }

    @GetMapping("/{hotelId}/rooms/{roomId}")
    public ResponseEntity<Map<String, Object>> getRoomDetail(
            @PathVariable String hotelId,
            @PathVariable String roomId,
            @RequestParam(required = false) String checkIn,
            @RequestParam(required = false) String checkOut
    ) {
        return ResponseEntity.ok(hotelGuestService.getRoomDetail(hotelId, roomId, checkIn, checkOut));
    }

    @GetMapping("/{hotelId}/room/{roomId}")
    public ResponseEntity<Map<String, Object>> getRoomDetailAlt(
            @PathVariable String hotelId,
            @PathVariable String roomId,
            @RequestParam(required = false) String checkIn,
            @RequestParam(required = false) String checkOut
    ) {
        return ResponseEntity.ok(hotelGuestService.getRoomDetail(hotelId, roomId, checkIn, checkOut));
    }

    @GetMapping("/{hotelId}/reviews")
    public ResponseEntity<List<HotelReviewDto>> getHotelReviews(@PathVariable String hotelId) {
        String key = hotelId == null ? "" : hotelId.trim();
        Long numericId = key.matches("\\d{1,18}")
                ? hotelRepository.findById(Long.parseLong(key)).map(Hotel::getId).orElse(null)
                : hotelRepository.findBySlug(key).map(Hotel::getId).orElse(null);

        if (numericId == null) {
            return ResponseEntity.ok(List.of());
        }

        // Lấy dữ liệu đánh giá từ bảng review_reviews (chỉ đánh giá VISIBLE)
        List<Review> list = reviewRepository.findByHotelIdAndStatusOrderByCreatedAtDesc(numericId, ReviewStatus.VISIBLE);

        List<HotelReviewDto> dtos = list.stream().map(r -> {
            String stayDate = r.getStayFrom() != null
                    ? "Tháng " + r.getStayFrom().format(DateTimeFormatter.ofPattern("MM/yyyy"))
                    : (r.getCreatedAt() != null ? "Tháng " + r.getCreatedAt().format(DateTimeFormatter.ofPattern("MM/yyyy")) : "Gần đây");
            String ratingText = r.getRating() >= 5 ? "Tuyệt vời" : (r.getRating() >= 4 ? "Rất tốt" : (r.getRating() >= 3 ? "Hài lòng" : "Cần cải thiện"));

            return HotelReviewDto.builder()
                    .id(String.valueOf(r.getId()))
                    .authorName(r.getGuestName() != null ? r.getGuestName() : "Khách hàng MeGo")
                    .rating(r.getRating())
                    .ratingText(ratingText)
                    .stayDate(stayDate)
                    .roomType(r.getRoomTypeName() != null ? r.getRoomTypeName() : "Phòng tiêu chuẩn")
                    .travelerType(r.getTravelType() != null ? r.getTravelType() : "Gia đình")
                    .comment(r.getContent() != null ? r.getContent() : "")
                    .cleanliness(r.getCleanliness())
                    .service(r.getService())
                    .amenities(r.getAmenities())
                    .location(r.getLocation())
                    .value(r.getValue())
                    .build();
        }).collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }
}

