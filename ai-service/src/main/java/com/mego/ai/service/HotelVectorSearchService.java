package com.mego.ai.service;



import com.mego.ai.consumer.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.client.*;
import com.mego.ai.config.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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

    /**
     * Đồng bộ toàn bộ danh sách khách sạn đang hoạt động từ Core sang cơ sở dữ liệu Vector (pgvector).
     */
    public int syncAllHotelVectors() {
        return hotelVectorSyncService.backfillAllHotelsFromCore();
    }

    /**
     * Thực hiện tìm kiếm ngữ nghĩa khách sạn bằng Vector 768 chiều, tính điểm phù hợp (%) và ghép thông tin từ Core.
     */
    public List<HotelSummaryDto> searchByVector(String query, int limit, Double minScore) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        double threshold = (minScore != null && minScore > 0) ? minScore : 0.05;
        int maxResults = (limit > 0) ? Math.min(limit, 30) : 10;

        // 1. Tạo vector 768 chiều cho truy vấn (ưu tiên đọc từ Redis cache)
        List<Double> queryVector = embeddingClient.embedQueryWithCache(query);

        // 2. Tìm kiếm Cosine Similarity trên bảng `hotel_vector_chunks` (pgvector), ưu tiên địa danh nếu có trong câu hỏi
        String targetCity = RagContextService.detectCityFromQuery(query);
        List<PgHotelVectorDao.VectorChunkSearchResult> searchResults = List.of();
        if (targetCity != null) {
            searchResults = pgHotelVectorDao.searchSimilarByCity(queryVector, targetCity, maxResults * 4, Math.min(threshold, 0.02));
        }
        if (searchResults.isEmpty()) {
            searchResults = pgHotelVectorDao.searchSimilar(queryVector, maxResults * 4, threshold);
        }

        if (searchResults.isEmpty() && pgHotelVectorDao.count() == 0) {
            log.info("[HotelVectorSearchService] Bảng `hotel_vector_chunks` rỗng, tiến hành đồng bộ từ Core...");
            hotelVectorSyncService.backfillAllHotelsFromCore();
            if (targetCity != null) {
                searchResults = pgHotelVectorDao.searchSimilarByCity(queryVector, targetCity, maxResults * 4, Math.min(threshold, 0.02));
            }
            if (searchResults.isEmpty()) {
                searchResults = pgHotelVectorDao.searchSimilar(queryVector, maxResults * 4, threshold);
            }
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

        // 4. Lấy thông tin chi tiết từ Core (chỉ trả khách sạn đang active & APPROVED; không trả bản ghi đã xóa/ẩn)
        Map<Long, CoreHotelDto> coreHotelMap = coreBusinessClient.fetchAllHotels().stream()
                .filter(h -> h.getId() != null)
                .collect(Collectors.toMap(CoreHotelDto::getId, h -> h, (a, b) -> a));
        boolean coreAvailable = !coreHotelMap.isEmpty();

        double topSim = sortedHotels.isEmpty() ? 1.0 : Math.max(0.01, sortedHotels.getFirst().getValue());

        List<HotelSummaryDto> results = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : sortedHotels) {
            if (results.size() >= maxResults) break;

            Long hotelId = entry.getKey();
            List<PgHotelVectorDao.VectorChunkSearchResult> matchedChunks =
                    chunksByHotel.getOrDefault(hotelId, List.of());
            CoreHotelDto coreHotel = coreHotelMap.get(hotelId);
            if (coreAvailable && coreHotel == null) {
                // Khách sạn đã bị xóa, khóa hoặc chưa duyệt trên Core -> bỏ qua và dọn vector cũ
                try {
                    pgHotelVectorDao.deleteByHotelId(hotelId);
                } catch (Exception ignored) {
                }
                continue;
            }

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

    /**
     * Chuyển đổi dữ liệu khách sạn đầy đủ từ Core sang DTO tóm tắt hiển thị trên trang kết quả tìm kiếm AI.
     */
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
        BigDecimal rating = (h.getAvgRating() != null && h.getAvgRating().compareTo(BigDecimal.ZERO) > 0)
                ? h.getAvgRating()
                : BigDecimal.valueOf(9.2);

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
                .amenities(amenities)
                .description(h.getDescription())
                .shortDescription(h.getDescription() != null && h.getDescription().length() > 80
                        ? h.getDescription().substring(0, 80) + "..."
                        : h.getDescription())
                .distanceToBeach(city.equalsIgnoreCase("Đà Lạt") ? "Gần hồ Tuyền Lâm" : "Mặt biển")
                .distanceToCenter(h.getDistanceToCenterKm() != null
                        ? "Cách trung tâm " + h.getDistanceToCenterKm() + "km"
                        : "Cách trung tâm 2.5km")
                .pricePerNight(pricePerNight)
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

    /**
     * Tạo DTO tóm tắt khách sạn dự phòng từ metadata của vector chunk trong trường hợp dịch vụ Core tạm ngưng.
     */
    private HotelSummaryDto mapChunkMetadataToFallbackSummaryDto(
            Long hotelId,
            List<PgHotelVectorDao.VectorChunkSearchResult> chunks
    ) {
        PgHotelVectorDao.VectorChunkSearchResult first = chunks.getFirst();
        String slug = first.hotelSlug() != null ? first.hotelSlug() : "hotel-" + hotelId;
        String city = first.city() != null ? first.city() : "Đà Nẵng";
        BigDecimal price = first.minPrice() != null ? first.minPrice() : BigDecimal.valueOf(1450000);

        return HotelSummaryDto.builder()
                .id(slug)
                .name(first.hotelName() != null ? first.hotelName() : "Khách sạn MeGo #" + hotelId)
                .slug(slug)
                .city(city)
                .district("Trung tâm")
                .address("Thông tin địa chỉ chưa được cập nhật")
                .propertyType("hotel")
                .stars(first.starRating() > 0 ? first.starRating() : 5)
                .rating(BigDecimal.valueOf(9.3))
                .reviewCount(520)
                .ratingText("Xuất sắc")
                .amenities(List.of("Hồ bơi chân mây", "Ăn sáng buffet", "Wi-Fi miễn phí"))
                .description(first.contentText())
                .shortDescription(first.contentText())
                .pricePerNight(price)
                .isPopular(true)
                .badge("AI Gợi ý")
                .policies(HotelSummaryDto.HotelPolicyDto.builder()
                        .freeCancellation(false)
                        .payAtHotel(false)
                        .breakfastIncluded(false)
                        .checkInTime("14:00")
                        .checkOutTime("12:00")
                        .build())
                .build();
    }

    /**
     * Tạo câu giải thích lý do phù hợp ngữ nghĩa (matchReason) hiển thị trên nhãn gợi ý AI của thẻ khách sạn.
     */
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

}

