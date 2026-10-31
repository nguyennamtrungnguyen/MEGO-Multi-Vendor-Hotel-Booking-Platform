package com.mego.backend.hotel.internal.controller;

import com.mego.backend.hotel.internal.dto.HotelSummaryDto;
import com.mego.backend.hotel.internal.service.HotelGuestService;
import com.mego.backend.shared.dto.PageResultDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/hotels")
@RequiredArgsConstructor
public class HotelGuestController {

    private final HotelGuestService hotelGuestService;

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
}

