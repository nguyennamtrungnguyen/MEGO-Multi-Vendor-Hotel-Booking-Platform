package com.mego.backend.hotel.internal.controller;

import com.mego.backend.hotel.internal.dto.HotelSummaryDto;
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
    public ResponseEntity<HotelSummaryDto> getHotelDetail(@PathVariable String idOrSlug) {
        return ResponseEntity.ok(hotelGuestService.getHotelDetail(idOrSlug));
    }

    @GetMapping("/{hotelId}/rooms/{roomId}")
    public ResponseEntity<Map<String, Object>> getRoomDetail(
            @PathVariable String hotelId,
            @PathVariable String roomId
    ) {
        return ResponseEntity.ok(hotelGuestService.getRoomDetail(hotelId, roomId));
    }

    @GetMapping("/{hotelId}/room/{roomId}")
    public ResponseEntity<Map<String, Object>> getRoomDetailAlt(
            @PathVariable String hotelId,
            @PathVariable String roomId
    ) {
        return ResponseEntity.ok(hotelGuestService.getRoomDetail(hotelId, roomId));
    }

    @GetMapping("/{hotelId}/reviews")
    public ResponseEntity<List<Map<String, Object>>> getHotelReviews(@PathVariable String hotelId) {
        // Trang khách gọi theo slug: tra slug trước (trước đây lấy chữ số trong slug làm id → slug không có số luôn rỗng,
        // "hotel-5-sao" ra nhầm khách sạn 5); id số thì dùng trực tiếp
        String key = hotelId == null ? "" : hotelId.trim();
        Long numericId = hotelRepository.findBySlug(key).map(Hotel::getId)
                .orElseGet(() -> key.matches("\\d{1,18}") ? Long.parseLong(key) : null);
        if (numericId == null) {
            return ResponseEntity.ok(List.of());
        }

        // Chỉ đánh giá đang hiển thị. Trước đây khách sạn chưa có đánh giá VISIBLE thì trả về TẤT CẢ (kể cả đã bị admin ẩn).
        List<Review> list = reviewRepository.findByHotelIdAndStatusOrderByCreatedAtDesc(numericId, ReviewStatus.VISIBLE);

        List<Map<String, Object>> dtos = list.stream().map(r -> {
            String stayDate = r.getStayFrom() != null
                    ? "Tháng " + r.getStayFrom().format(DateTimeFormatter.ofPattern("MM/yyyy"))
                    : (r.getCreatedAt() != null ? "Tháng " + r.getCreatedAt().format(DateTimeFormatter.ofPattern("MM/yyyy")) : "Gần đây");
            String ratingText = r.getRating() >= 9 ? "Tuyệt vời" : (r.getRating() >= 8 ? "Rất tốt" : "Hài lòng");

            return Map.<String, Object>of(
                    "id", String.valueOf(r.getId()),
                    "authorName", r.getGuestName() != null ? r.getGuestName() : "Khách hàng MeGo",
                    "authorAvatar", "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?auto=format&fit=crop&w=120&q=80",
                    "rating", r.getRating(),
                    "ratingText", ratingText,
                    "stayDate", stayDate,
                    "roomType", r.getRoomTypeName() != null ? r.getRoomTypeName() : "Phòng tiêu chuẩn",
                    "travelerType", r.getTravelType() != null ? r.getTravelType() : "Gia đình",
                    "comment", r.getContent() != null ? r.getContent() : "",
                    "likes", 12
            );
        }).collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }
}

