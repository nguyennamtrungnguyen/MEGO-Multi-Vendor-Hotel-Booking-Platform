package com.mego.backend.hotel.internal.service;

import com.mego.backend.hotel.HotelVectorSearchApi;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.dto.HotelSummaryDto;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelEmbeddingDao;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ tìm kiếm thông minh bằng Vector Database (Semantic Vector Search) cho khách sạn MeGo.
 * Sử dụng Native MariaDB Vector Storage và hàm khoảng cách SQL `VEC_DISTANCE_COSINE`.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HotelVectorSearchService implements HotelVectorSearchApi {

    private final HotelRepository hotelRepository;
    private final HotelEmbeddingDao hotelEmbeddingDao;
    private final HotelEmbeddingService hotelEmbeddingService;
    private final EmbeddingService embeddingService;
    private final HotelGuestService hotelGuestService;

    /**
     * Đồng bộ vector embeddings cho toàn bộ khách sạn vào CSDL MariaDB.
     */
    public int syncAllHotelVectors() {
        return hotelEmbeddingService.indexAllHotels();
    }

    /**
     * Tìm kiếm khách sạn theo ngữ nghĩa (Semantic Vector Search) dựa trên câu hỏi/truy vấn của người dùng.
     *
     * @param query Câu truy vấn tự nhiên (vd: "khách sạn lãng mạn view biển đà nẵng có hồ bơi")
     * @param limit Số lượng kết quả tối đa muốn lấy
     * @param minScore Ngưỡng điểm tương đồng tối thiểu (0.0 -> 1.0, mặc định 0.05)
     * @return Danh sách HotelSummaryDto kèm matchScore (%) và matchReason
     */
    @Transactional(readOnly = true)
    public List<HotelSummaryDto> searchByVector(String query, int limit, Double minScore) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        double threshold = (minScore != null && minScore > 0) ? minScore : 0.05;
        int maxResults = (limit > 0) ? Math.min(limit, 30) : 10;

        // 1. Chuyển câu truy vấn thành Vector 768 chiều
        List<Double> queryVector = embeddingService.embedText(query);

        // 2. Thực hiện Native MariaDB Vector Similarity Search trên bảng `hotel_embeddings`
        List<HotelEmbeddingDao.VectorSearchResult> searchResults =
                hotelEmbeddingDao.searchSimilar(queryVector, maxResults * 4, threshold);

        if (searchResults.isEmpty()) {
            long totalEmbeddings = hotelEmbeddingDao.count();
            if (totalEmbeddings == 0) {
                log.info("[VectorSearch] Bảng `hotel_embeddings` rỗng, tiến hành đồng bộ tức thời...");
                hotelEmbeddingService.indexAllHotels();
                searchResults = hotelEmbeddingDao.searchSimilar(queryVector, maxResults * 4, threshold);
            }
        }

        if (searchResults.isEmpty()) {
            return List.of();
        }

        // 3. Gom nhóm kết quả theo từng khách sạn và lấy điểm tương đồng cao nhất
        Map<Long, Double> maxSimByHotel = new LinkedHashMap<>();
        Map<Long, List<String>> matchedChunksByHotel = new LinkedHashMap<>();

        for (HotelEmbeddingDao.VectorSearchResult r : searchResults) {
            double currentSim = maxSimByHotel.getOrDefault(r.hotelId(), 0.0);
            if (r.similarity() > currentSim) {
                maxSimByHotel.put(r.hotelId(), r.similarity());
            }
            matchedChunksByHotel.computeIfAbsent(r.hotelId(), k -> new ArrayList<>()).add(r.content());
        }

        List<Map.Entry<Long, Double>> sortedHotels = new ArrayList<>(maxSimByHotel.entrySet());
        sortedHotels.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        List<Long> topIds = sortedHotels.stream().map(Map.Entry::getKey).toList();
        Map<Long, Hotel> hotelMap = hotelRepository.findAllByIdWithDetails(topIds).stream()
                .collect(Collectors.toMap(Hotel::getId, h -> h));

        double topSim = sortedHotels.isEmpty() ? 1.0 : Math.max(0.01, sortedHotels.get(0).getValue());

        List<HotelSummaryDto> results = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : sortedHotels) {
            if (results.size() >= maxResults) break;

            Long hotelId = entry.getKey();
            Hotel h = hotelMap.get(hotelId);
            if (h != null && h.isActive() && h.getApprovalStatus() == ApprovalStatus.APPROVED) {
                HotelSummaryDto dto = hotelGuestService.mapToSummaryDto(h);

                // Điểm % trực quan cho giao diện
                double relativeRatio = entry.getValue() / topSim;
                double matchPercent = Math.round((70.0 + relativeRatio * 29.0) * 10.0) / 10.0;
                dto.setMatchScore(matchPercent);

                List<String> matchedContents = matchedChunksByHotel.getOrDefault(hotelId, List.of());
                String combinedText = String.join(" ", matchedContents);
                dto.setMatchReason(buildMatchReason(query, combinedText, h));

                results.add(dto);
            }
        }

        return results;
    }

    /**
     * Trả về danh sách ID của các khách sạn phù hợp nhất cho RAG Chat Assistant.
     */
    @Transactional(readOnly = true)
    public List<Long> findTopHotelIdsForQuery(String query, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<Double> queryVector = embeddingService.embedText(query);
        List<HotelEmbeddingDao.VectorSearchResult> searchResults =
                hotelEmbeddingDao.searchSimilar(queryVector, Math.max(limit * 3, 10), 0.05);

        return searchResults.stream()
                .map(HotelEmbeddingDao.VectorSearchResult::hotelId)
                .distinct()
                .limit(limit)
                .toList();
    }

    private String buildMatchReason(String query, String content, Hotel h) {
        String q = query.toLowerCase();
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
            return "Khớp ngữ nghĩa với tiêu chuẩn " + h.getStarRating() + " sao tại " +
                    (h.getDestination() != null ? h.getDestination().getName() : "trung tâm");
        }

        return "Khớp ngữ nghĩa: " + String.join(" • ", highlights);
    }
}
