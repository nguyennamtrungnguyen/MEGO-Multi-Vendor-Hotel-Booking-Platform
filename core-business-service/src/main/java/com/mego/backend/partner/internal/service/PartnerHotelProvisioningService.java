package com.mego.backend.partner.internal.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.entity.HotelPolicy;
import com.mego.backend.hotel.internal.repository.DestinationRepository;
import com.mego.backend.hotel.internal.repository.HotelPolicyRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.partner.internal.entity.PartnerApplication;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Khi admin duyệt hồ sơ đăng ký, tạo khách sạn nháp cho đối tác để đối tác hoàn thiện thông tin, hạng phòng, giá.
 * Khách sạn ở trạng thái {@code PENDING} / {@code active = false} – chỉ hiện cho khách khi admin duyệt khách sạn.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerHotelProvisioningService {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HotelRepository hotelRepository;
    private final DestinationRepository destinationRepository;
    private final HotelPolicyRepository hotelPolicyRepository;

    /**
     * Tạo khách sạn nháp nếu đối tác chưa có khách sạn nào. Gọi lại nhiều lần không tạo trùng.
     *
     * @return khách sạn vừa tạo, hoặc empty nếu đối tác đã có khách sạn / không đủ dữ liệu
     */
    @Transactional
    public Optional<Hotel> provisionDraftHotel(PartnerApplication app, PartnerProfile profile) {
        if (profile == null || profile.getId() == null) return Optional.empty();
        if (!hotelRepository.findByPartnerProfileId(profile.getId()).isEmpty()) return Optional.empty();

        List<Destination> destinations = destinationRepository.findAll();
        if (destinations.isEmpty()) {
            log.warn("[PartnerHotelProvisioning] Chưa có điểm đến nào – không tạo được khách sạn nháp cho hồ sơ {}", app.getCode());
            return Optional.empty();
        }
        String address = profile.getAddress() != null ? profile.getAddress() : "";
        Destination destination = matchDestination(address, destinations);

        String name = app.getPropertyName() != null && !app.getPropertyName().isBlank() ? app.getPropertyName().trim() : profile.getBusinessName();
        Map<String, Object> snapshot = readSnapshot(app.getFormSnapshot());
        int stars = parseStars(snapshot.get("starRating"));

        Hotel hotel = Hotel.builder()
                .partnerProfileId(profile.getId())
                .destination(destination)
                .name(name)
                .slug(uniqueSlug(name))
                .address(address)
                .starRating(stars)
                .description("")
                .checkInTime("14:00")
                .checkOutTime("12:00")
                .propertyType(app.getHotelCategory() != null ? app.getHotelCategory().trim().toLowerCase() : "hotel")
                .approvalStatus(ApprovalStatus.PENDING)
                .active(false)
                .build();
        Hotel saved = hotelRepository.save(hotel);

        if (hotelPolicyRepository.findByHotelId(saved.getId()).isEmpty()) {
            hotelPolicyRepository.save(HotelPolicy.builder()
                    .hotel(saved)
                    .checkInFrom(LocalTime.of(14, 0))
                    .checkInUntil(LocalTime.of(23, 0))
                    .checkOutUntil(LocalTime.of(12, 0))
                    .freeCancelBeforeHours(72)
                    .cancellationFeePercent(new BigDecimal("100"))
                    .build());
        }
        log.info("[PartnerHotelProvisioning] Tạo khách sạn nháp #{} '{}' ({}) cho đối tác {}", saved.getId(), name, destination.getName(), profile.getId());
        return Optional.of(saved);
    }

    // ── Hàm thuần (có unit test) ───────────────────────────────────────────────

    /** Điểm đến có tên hoặc tỉnh xuất hiện trong địa chỉ (bỏ dấu); ưu tiên chuỗi dài nhất; không khớp → điểm đến đầu tiên. */
    static Destination matchDestination(String address, List<Destination> destinations) {
        String haystack = " " + normalize(address) + " ";
        return destinations.stream()
                .map(d -> Map.entry(d, bestMatchLength(haystack, d)))
                .filter(e -> e.getValue() > 0)
                .max(Comparator.comparingInt(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse(destinations.get(0));
    }

    private static int bestMatchLength(String haystack, Destination d) {
        int best = 0;
        for (String candidate : new String[]{d.getName(), d.getProvince()}) {
            String n = normalize(candidate);
            if (!n.isBlank() && haystack.contains(" " + n + " ")) best = Math.max(best, n.length());
        }
        return best;
    }

    /** "Khách sạn Đà Nẵng!" → "khach-san-da-nang". */
    static String slugify(String value) {
        String s = normalize(value).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return s.isBlank() ? "khach-san" : s;
    }

    private String uniqueSlug(String name) {
        String base = slugify(name);
        String slug = base;
        for (int i = 2; hotelRepository.existsBySlug(slug); i++) slug = base + "-" + i;
        return slug;
    }

    /** Bỏ dấu tiếng Việt, đ → d, chữ thường, gộp khoảng trắng / dấu câu thành 1 khoảng trắng. */
    static String normalize(String value) {
        if (value == null) return "";
        String s = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replace('đ', 'd').replace('Đ', 'D').toLowerCase();
        return s.replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static int parseStars(Object raw) {
        try {
            int v = Integer.parseInt(String.valueOf(raw).replaceAll("\\D", ""));
            return v >= 1 && v <= 5 ? v : 3;
        } catch (Exception e) {
            return 3;
        }
    }

    private static Map<String, Object> readSnapshot(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return JSON.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
