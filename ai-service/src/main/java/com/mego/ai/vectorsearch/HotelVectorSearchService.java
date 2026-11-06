package com.mego.ai.vectorsearch;

import com.mego.ai.embedding.GeminiEmbeddingClient;
import com.mego.ai.embedding.HotelVectorSyncService;
import com.mego.ai.embedding.PgHotelVectorDao;
import com.mego.ai.rag.CoreBusinessClient;
import com.mego.ai.rag.CoreHotelDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ Tìm kiếm Ngữ nghĩa (Semantic Vector Search) bằng PostgreSQL `pgvector`.
 * Giữ nguyên 100% hợp đồng API với Frontend (`GET / POST /api/hotels/vector-search` và `/api/hotels/vector-search/sync`).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HotelVectorSearchService {

    private final GeminiEmbeddingClient embeddingClient;
    private final PgHotelVectorDao pgHotelVectorDao;
    private final HotelVectorSyncService hotelVectorSyncService;
    private final CoreBusinessClient coreBusinessClient;

    public int syncAllHotelVectors() {
        return hotelVectorSyncService.backfillAllHotelsFromCore();
    }

    public List<HotelSummaryDto> searchByVector(String query, int limit, Double minScore) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        double threshold = (minScore != null && minScore > 0) ? minScore : 0.05;
        int maxResults = (limit > 0) ? Math.min(limit, 30) : 10;

        // 1. Tạo vector 768 chiều cho truy vấn (ưu tiên đọc từ Redis cache)
        List<Double> queryVector = embeddingClient.embedQueryWithCache(query);

        // 2. Tìm kiếm Cosine Similarity trên bảng `hotel_vector_chunks` (pgvector)
        List<PgHotelVectorDao.VectorChunkSearchResult> searchResults =
                pgHotelVectorDao.searchSimilar(queryVector, maxResults * 4, threshold);

        if (searchResults.isEmpty() && pgHotelVectorDao.count() == 0) {
            log.info("[HotelVectorSearchService] Bảng `hotel_vector_chunks` rỗng, tiến hành đồng bộ có throttle từ Core...");
            hotelVectorSyncService.backfillAllHotelsFromCore();
            searchResults = pgHotelVectorDao.searchSimilar(queryVector, maxResults * 4, threshold);
        }

        if (searchResults.isEmpty()) {
            return List.of();
        }

        // 3. Gom nhóm theo hotel_id và lấy điểm tương đồng cao nhất
        Map<Long, Double> maxSimByHotel = new LinkedHashMap<>();
        Map<Long, List<PgHotelVectorDao.VectorChunkSearchResult>> chunksByHotel = new LinkedHashMap<>();

        for (PgHotelVectorDao.VectorChunkSearchResult r : searchResults) {
            double currentSim = maxSimByHotel.getOrDefault(r.hotelId(), 0.0);
            if (r.similarity() > currentSim) {
                maxSimByHotel.put(r.hotelId(), r.similarity());
            }
            chunksByHotel.computeIfAbsent(r.hotelId(), k -> new ArrayList<>()).add(r);
        }

        List<Map.Entry<Long, Double>> sortedHotels = new ArrayList<>(maxSimByHotel.entrySet());
        sortedHotels.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        // 4. Lấy thông tin chi tiết từ Core (có fallback an toàn sang metadata trong pgvector nếu Core chậm/lỗi)
        Map<Long, CoreHotelDto> coreHotelMap = coreBusinessClient.fetchAllHotels().stream()
                .filter(h -> h.getId() != null)
                .collect(Collectors.toMap(CoreHotelDto::getId, h -> h, (a, b) -> a));

        double topSim = sortedHotels.isEmpty() ? 1.0 : Math.max(0.01, sortedHotels.getFirst().getValue());

        List<HotelSummaryDto> results = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : sortedHotels) {
            if (results.size() >= maxResults) break;

            Long hotelId = entry.getKey();
            List<PgHotelVectorDao.VectorChunkSearchResult> matchedChunks =
                    chunksByHotel.getOrDefault(hotelId, List.of());
            CoreHotelDto coreHotel = coreHotelMap.get(hotelId);

            HotelSummaryDto dto = (coreHotel != null)
                    ? mapCoreHotelToSummaryDto(coreHotel)
                    : mapChunkMetadataToFallbackSummaryDto(hotelId, matchedChunks);

            double relativeRatio = entry.getValue() / topSim;
            double matchPercent = Math.round((70.0 + relativeRatio * 29.0) * 10.0) / 10.0;
            dto.setMatchScore(matchPercent);
            dto.setMatchReason(buildMatchReason(query, dto.getStars(), dto.getCity()));

            results.add(dto);
        }

        return results;
    }

    private HotelSummaryDto mapCoreHotelToSummaryDto(CoreHotelDto h) {
        String city = (h.getDestinationName() != null && !h.getDestinationName().isBlank())
                ? h.getDestinationName()
                : "Đà Nẵng";
        String slug = (h.getSlug() != null && !h.getSlug().isBlank()) ? h.getSlug() : "hotel-" + h.getId();

        BigDecimal pricePerNight = (h.getRooms() != null && !h.getRooms().isEmpty())
                ? h.getRooms().stream()
                        .map(CoreHotelDto.CoreRoomDto::getBasePrice)
                        .filter(Objects::nonNull)
                        .min(BigDecimal::compareTo)
                        .orElse(BigDecimal.valueOf(1450000))
                : BigDecimal.valueOf(1450000);
        BigDecimal originalPrice = pricePerNight.multiply(BigDecimal.valueOf(1.3)).setScale(0, RoundingMode.HALF_UP);

        BigDecimal rating = (h.getAvgRating() != null && h.getAvgRating().compareTo(BigDecimal.ZERO) > 0)
                ? h.getAvgRating()
                : BigDecimal.valueOf(9.2);

        String coverImage = getDefaultCoverImage(slug);
        List<String> amenities = (h.getAmenities() != null && !h.getAmenities().isEmpty())
                ? h.getAmenities()
                : List.of("Hồ bơi chân mây", "Ăn sáng buffet", "Đưa đón sân bay", "Wi-Fi miễn phí", "Spa & Gym");

        return HotelSummaryDto.builder()
                .id(slug)
                .name(h.getName())
                .slug(slug)
                .city(city)
                .district("Trung tâm")
                .address(h.getAddress())
                .propertyType("hotel")
                .stars(h.getStarRating() > 0 ? h.getStarRating() : 5)
                .rating(rating)
                .reviewCount(h.getReviewCount() > 0 ? h.getReviewCount() : 650)
                .ratingText(rating.compareTo(BigDecimal.valueOf(9.5)) >= 0 ? "Tuyệt hảo" : "Xuất sắc")
                .images(List.of(coverImage))
                .coverImage(coverImage)
                .amenities(amenities)
                .description(h.getDescription())
                .shortDescription(h.getDescription() != null && h.getDescription().length() > 80
                        ? h.getDescription().substring(0, 80) + "..."
                        : h.getDescription())
                .distanceToBeach(city.equalsIgnoreCase("Đà Lạt") ? "Gần hồ Tuyền Lâm" : "Mặt biển")
                .distanceToCenter(h.getDistanceToCenterKm() != null
                        ? "Cách trung tâm " + h.getDistanceToCenterKm() + "km"
                        : "Cách trung tâm 2.5km")
                .originalPrice(originalPrice)
                .pricePerNight(pricePerNight)
                .discountPercent(25)
                .isPopular(true)
                .badge("AI Gợi ý")
                .policies(HotelSummaryDto.HotelPolicyDto.builder()
                        .freeCancellation(Boolean.TRUE.equals(h.getRefundable()))
                        .payAtHotel(Boolean.TRUE.equals(h.getAllowPayAtHotel()))
                        .breakfastIncluded(true)
                        .checkInTime(h.getCheckInTime() != null ? h.getCheckInTime() : "14:00")
                        .checkOutTime(h.getCheckOutTime() != null ? h.getCheckOutTime() : "12:00")
                        .childPolicy(h.getChildPolicy())
                        .petPolicy(h.getPetPolicy())
                        .build())
                .location(HotelSummaryDto.LocationDto.builder()
                        .lat(BigDecimal.valueOf(16.0594))
                        .lng(BigDecimal.valueOf(108.2465))
                        .build())
                .build();
    }

    private HotelSummaryDto mapChunkMetadataToFallbackSummaryDto(
            Long hotelId,
            List<PgHotelVectorDao.VectorChunkSearchResult> chunks
    ) {
        PgHotelVectorDao.VectorChunkSearchResult first = chunks.getFirst();
        String slug = first.hotelSlug() != null ? first.hotelSlug() : "hotel-" + hotelId;
        String city = first.city() != null ? first.city() : "Đà Nẵng";
        BigDecimal price = first.minPrice() != null ? first.minPrice() : BigDecimal.valueOf(1450000);
        BigDecimal origPrice = price.multiply(BigDecimal.valueOf(1.3)).setScale(0, RoundingMode.HALF_UP);
        String coverImage = getDefaultCoverImage(slug);

        return HotelSummaryDto.builder()
                .id(slug)
                .name(first.hotelName() != null ? first.hotelName() : "Khách sạn MeGo #" + hotelId)
                .slug(slug)
                .city(city)
                .district("Trung tâm")
                .propertyType("hotel")
                .stars(first.starRating() > 0 ? first.starRating() : 5)
                .rating(BigDecimal.valueOf(9.3))
                .reviewCount(520)
                .ratingText("Xuất sắc")
                .images(List.of(coverImage))
                .coverImage(coverImage)
                .amenities(List.of("Hồ bơi chân mây", "Ăn sáng buffet", "Wi-Fi miễn phí"))
                .description(first.contentText())
                .shortDescription(first.contentText())
                .originalPrice(origPrice)
                .pricePerNight(price)
                .discountPercent(25)
                .isPopular(true)
                .badge("AI Gợi ý")
                .build();
    }

    private String buildMatchReason(String query, int stars, String city) {
        String q = query.toLowerCase(Locale.ROOT);
        List<String> highlights = new ArrayList<>();

        if (q.contains("biển") || q.contains("ocean") || q.contains("bãi biển")) {
            highlights.add("View biển & gần bãi biển");
        }
        if (q.contains("lãng mạn") || q.contains("cặp đôi") || q.contains("trăng mật") || q.contains("honeymoon")) {
            highlights.add("Không gian lãng mạn cho cặp đôi");
        }
        if (q.contains("gia đình") || q.contains("trẻ em") || q.contains("em bé") || q.contains("con nhỏ")) {
            highlights.add("Thích hợp cho gia đình & trẻ nhỏ");
        }
        if (q.contains("hồ bơi") || q.contains("bể bơi") || q.contains("vô cực")) {
            highlights.add("Hồ bơi chân mây thư giãn");
        }
        if (q.contains("yên tĩnh") || q.contains("thiên nhiên") || q.contains("nghỉ dưỡng")) {
            highlights.add("Khu nghỉ dưỡng yên tĩnh, thư thái");
        }
        if (q.contains("thú cưng") || q.contains("chó") || q.contains("mèo") || q.contains("pet")) {
            highlights.add("Chính sách thân thiện thú cưng");
        }
        if (q.contains("ăn sáng") || q.contains("buffet")) {
            highlights.add("Bữa sáng buffet phong phú");
        }
        if (q.contains("tiết kiệm") || q.contains("giá rẻ") || q.contains("bình dân")) {
            highlights.add("Mức giá hợp lý & ưu đãi tốt");
        }

        if (highlights.isEmpty()) {
            return "Khớp ngữ nghĩa với tiêu chuẩn " + stars + " sao tại " + (city != null ? city : "trung tâm");
        }
        return "Khớp ngữ nghĩa: " + String.join(" • ", highlights);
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
}

