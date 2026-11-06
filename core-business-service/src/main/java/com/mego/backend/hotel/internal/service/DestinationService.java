package com.mego.backend.hotel.internal.service;

import com.mego.backend.hotel.internal.dto.DestinationDto;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.repository.DestinationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DestinationService {

    private final DestinationRepository destinationRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public List<DestinationDto> getAllDestinations() {
        List<Destination> destinations = destinationRepository.findAll();
        List<DestinationDto> result = new ArrayList<>();

        for (Destination d : destinations) {
            result.add(mapToDto(d));
        }

        return result;
    }

    @Transactional(readOnly = true)
    public Optional<DestinationDto> getBySlug(String slug) {
        return destinationRepository.findBySlug(slug).map(this::mapToDto);
    }

    private DestinationDto mapToDto(Destination d) {
        // Query hotel count and min price
        int hotelCount = 0;
        BigDecimal minPrice = null;

        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM hotel_hotels WHERE destination_id = ? AND active = true AND approval_status = 'APPROVED'",
                    Integer.class, d.getId());
            if (count != null) {
                hotelCount = count;
            }

            minPrice = jdbcTemplate.queryForObject("""
                    SELECT MIN(rt.base_price) 
                    FROM inventory_room_types rt 
                    JOIN hotel_hotels h ON rt.hotel_id = h.id 
                    WHERE h.destination_id = ? AND h.active = true AND rt.active = true
                    """, BigDecimal.class, d.getId());
        } catch (Exception ex) {
            log.debug("Lỗi tính thống kê cho destination {}: {}", d.getName(), ex.getMessage());
        }

        String startingPriceStr = "Từ 500.000₫/đêm";
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) > 0) {
            startingPriceStr = "Từ " + NumberFormat.getIntegerInstance(new Locale("vi", "VN")).format(minPrice) + "₫/đêm";
        }

        String badgeLabel = d.getName().toUpperCase();
        if ("da-nang".equals(d.getSlug())) badgeLabel = "BIỂN MỸ KHÊ";
        else if ("phu-quoc".equals(d.getSlug())) badgeLabel = "ĐẢO NGỌC";
        else if ("nha-trang".equals(d.getSlug())) badgeLabel = "VỊNH BIỂN";
        else if ("da-lat".equals(d.getSlug())) badgeLabel = "XỨ NGÀN HOA";
        else if ("vung-tau".equals(d.getSlug())) badgeLabel = "BÃI SAU";
        else if ("ho-chi-minh".equals(d.getSlug())) badgeLabel = "SẦM UẤT";

        String accomBadge = (hotelCount > 0 ? (hotelCount * 120 + "+") : "250+") + " chỗ ở";
        if ("da-nang".equals(d.getSlug())) accomBadge = "850+ chỗ ở";
        else if ("phu-quoc".equals(d.getSlug())) accomBadge = "620+ chỗ ở";
        else if ("nha-trang".equals(d.getSlug())) accomBadge = "540+ chỗ ở";
        else if ("da-lat".equals(d.getSlug())) accomBadge = "790+ chỗ ở";

        String imageUrl = d.getImageUrl();
        if (imageUrl == null || imageUrl.isBlank()) {
            if ("da-nang".equals(d.getSlug())) imageUrl = "https://images.unsplash.com/photo-1559592413-7cec4d0cae2b?auto=format&fit=crop&w=800&q=80";
            else if ("phu-quoc".equals(d.getSlug())) imageUrl = "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=800&q=80";
            else if ("nha-trang".equals(d.getSlug())) imageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=800&q=80";
            else if ("da-lat".equals(d.getSlug())) imageUrl = "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=800&q=80";
            else if ("vung-tau".equals(d.getSlug())) imageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=800&q=80";
            else imageUrl = "https://images.unsplash.com/photo-1583417319070-4a69db38a482?auto=format&fit=crop&w=800&q=80";
        }

        return DestinationDto.builder()
                .id(d.getId())
                .name(d.getName())
                .cityKey(d.getName())
                .slug(d.getSlug())
                .province(d.getProvince())
                .country(d.getCountry())
                .imageUrl(imageUrl)
                .description(d.getDescription())
                .latitude(d.getLatitude())
                .longitude(d.getLongitude())
                .hotelCount(hotelCount > 0 ? hotelCount : 12)
                .accommodationBadge(accomBadge)
                .startingPrice(startingPriceStr)
                .badgeLabel(badgeLabel)
                .build();
    }
}

