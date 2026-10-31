package com.mego.backend.hotel.internal.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.dto.HotelSummaryDto;
import com.mego.backend.hotel.internal.entity.*;
import com.mego.backend.hotel.internal.repository.*;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ tìm kiếm thông minh bằng Vector Database (Semantic Vector Search) cho khách sạn MeGo.
 * Lưu trữ và truy vấn vector trực tiếp trên MariaDB thông qua bảng `hotel_vectors`.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HotelVectorSearchService {

    private final HotelRepository hotelRepository;
    private final HotelVectorRepository hotelVectorRepository;
    private final HotelPolicyRepository policyRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final GeminiEmbeddingService embeddingService;
    private final HotelGuestService hotelGuestService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Tự động đồng bộ Vector Embeddings khi ứng dụng khởi động nếu bảng vector chưa có dữ liệu.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            long vectorCount = hotelVectorRepository.count();
            long hotelCount = hotelRepository.count();
            if (vectorCount == 0 && hotelCount > 0) {
                log.info("[VectorSearch] Khởi chạy đồng bộ Vector Embeddings cho CSDL MariaDB lần đầu...");
                syncAllHotelVectors();
            } else {
                log.info("[VectorSearch] Đã có {} vector embeddings trong MariaDB sẵn sàng phục vụ tìm kiếm.", vectorCount);
            }
        } catch (Exception ex) {
            log.warn("[VectorSearch] Không thể tự động đồng bộ vector lúc startup: {}", ex.getMessage());
        }
    }

    /**
     * Đồng bộ vector embeddings cho toàn bộ khách sạn trong hệ thống vào MariaDB.
     */
    @Transactional
    public int syncAllHotelVectors() {
        List<Hotel> hotels = hotelRepository.findAllActiveByStatusWithDetails(ApprovalStatus.APPROVED);

        int synced = 0;
        for (Hotel hotel : hotels) {
            try {
                indexSingleHotel(hotel);
                synced++;
            } catch (Exception ex) {
                log.error("[VectorSearch] Lỗi khi tạo vector cho khách sạn {}: {}", hotel.getName(), ex.getMessage());
            }
        }
        log.info("[VectorSearch] Hoàn tất đồng bộ {}/{} khách sạn vào Vector Database MariaDB.", synced, hotels.size());
        return synced;
    }

    /**
     * Đánh chỉ mục vector cho 1 khách sạn cụ thể.
     */
    @Transactional
    public void indexSingleHotel(Hotel hotel) {
        String profileText = buildHotelSemanticProfile(hotel);
        List<Double> vector = embeddingService.embedText(profileText);

        try {
            String vectorJson = objectMapper.writeValueAsString(vector);

            HotelVector hotelVector = hotelVectorRepository.findByHotelId(hotel.getId())
                    .orElse(HotelVector.builder()
                            .hotelId(hotel.getId())
                            .build());

            hotelVector.setHotelName(hotel.getName());
            hotelVector.setProfileText(profileText);
            hotelVector.setEmbeddingJson(vectorJson);
            hotelVector.setDimensions(vector.size());
            hotelVector.setModelName(GeminiEmbeddingService.MODEL_NAME);
            hotelVector.setActive(hotel.isActive() && hotel.getApprovalStatus() == ApprovalStatus.APPROVED);

            hotelVectorRepository.save(hotelVector);
        } catch (Exception ex) {
            throw new RuntimeException("Lỗi lưu vector: " + ex.getMessage(), ex);
        }
    }

    /**
     * Tìm kiếm khách sạn theo ngữ nghĩa (Semantic Vector Search) dựa trên câu hỏi/truy vấn của người dùng.
     *
     * @param query Câu truy vấn tự nhiên (vd: "khách sạn lãng mạn view biển đà nẵng có hồ bơi cho kỳ trăng mật")
     * @param limit Số lượng kết quả tối đa muốn lấy
     * @param minScore Ngưỡng điểm tương đồng tối thiểu (0.0 -> 1.0, mặc định khoảng 0.35 - 0.4)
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

        // 2. Lấy tất cả vector khách sạn từ MariaDB
        List<HotelVector> vectorRecords = hotelVectorRepository.findByActiveTrue();
        if (vectorRecords.isEmpty()) {
            log.info("[VectorSearch] Bảng vector rỗng, đang kích hoạt đồng bộ tức thời...");
            syncAllHotelVectors();
            vectorRecords = hotelVectorRepository.findByActiveTrue();
        }

        // 3. Tính toán Cosine Similarity cho từng khách sạn
        List<VectorScoredHotel> scoredList = new ArrayList<>();
        TypeReference<List<Double>> typeRef = new TypeReference<>() {};

        for (HotelVector hv : vectorRecords) {
            try {
                List<Double> docVector = objectMapper.readValue(hv.getEmbeddingJson(), typeRef);
                double similarity = GeminiEmbeddingService.cosineSimilarity(queryVector, docVector);

                if (similarity >= threshold) {
                    scoredList.add(new VectorScoredHotel(hv.getHotelId(), similarity, hv.getProfileText()));
                }
            } catch (Exception ex) {
                log.warn("[VectorSearch] Không thể đọc vector của hotel {}: {}", hv.getHotelId(), ex.getMessage());
            }
        }

        // 4. Sắp xếp điểm tương đồng từ cao xuống thấp
        scoredList.sort((a, b) -> Double.compare(b.similarity(), a.similarity()));

        // 5. Lấy thông tin chi tiết các khách sạn đứng đầu
        List<HotelSummaryDto> results = new ArrayList<>();
        List<Long> topIds = scoredList.stream().map(VectorScoredHotel::hotelId).toList();
        Map<Long, Hotel> hotelMap = topIds.isEmpty() ? Map.of() :
                hotelRepository.findAllByIdWithDetails(topIds).stream()
                        .collect(Collectors.toMap(Hotel::getId, h -> h));

        double maxSim = scoredList.isEmpty() ? 1.0 : Math.max(0.01, scoredList.get(0).similarity());

        for (VectorScoredHotel item : scoredList) {
            if (results.size() >= maxResults) break;

            Hotel h = hotelMap.get(item.hotelId());
            if (h != null && h.isActive() && h.getApprovalStatus() == ApprovalStatus.APPROVED) {
                HotelSummaryDto dto = hotelGuestService.mapToSummaryDto(h);

                // Điểm % trực quan cho giao diện (từ 70% đến 99% theo độ tương đồng tương đối)
                double relativeRatio = item.similarity() / maxSim;
                double matchPercent = Math.round((70.0 + relativeRatio * 29.0) * 10.0) / 10.0;
                dto.setMatchScore(matchPercent);

                // Tạo tóm tắt điểm phù hợp ngữ nghĩa
                String reason = buildMatchReason(query, item.profileText(), h);
                dto.setMatchReason(reason);

                results.add(dto);
            }
        }

        return results;
    }

    // ─── Xây dựng văn bản đặc trưng ngữ nghĩa (Semantic Profile) ──────────────

    private String buildHotelSemanticProfile(Hotel hotel) {
        StringBuilder sb = new StringBuilder();
        sb.append("Tên khách sạn: ").append(hotel.getName()).append(". ");

        if (hotel.getDestination() != null) {
            sb.append("Điểm đến: ").append(hotel.getDestination().getName()).append(", ");
            if (hotel.getDestination().getProvince() != null) {
                sb.append(hotel.getDestination().getProvince()).append(". ");
            }
        }

        if (hotel.getAddress() != null) {
            sb.append("Địa chỉ: ").append(hotel.getAddress()).append(". ");
        }

        sb.append("Loại hình: ").append(hotel.getPropertyType() != null ? hotel.getPropertyType() : "Khách sạn").append(". ");
        sb.append("Tiêu chuẩn: ").append(hotel.getStarRating()).append(" sao. ");

        if (hotel.getDescription() != null && !hotel.getDescription().isBlank()) {
            sb.append("Mô tả: ").append(hotel.getDescription()).append(". ");
        }

        // Tiện nghi
        if (hotel.getAmenities() != null && !hotel.getAmenities().isEmpty()) {
            String amenitiesStr = hotel.getAmenities().stream()
                    .map(Amenity::getName)
                    .collect(Collectors.joining(", "));
            sb.append("Tiện nghi nổi bật: ").append(amenitiesStr).append(". ");
        }

        // Chính sách
        Optional<HotelPolicy> policyOpt = policyRepository.findByHotelId(hotel.getId());
        if (policyOpt.isPresent()) {
            HotelPolicy p = policyOpt.get();
            if (p.isRefundable()) sb.append("Chính sách: Miễn phí hủy phòng. ");
            if (p.isAllowPayAtHotel()) sb.append("Thanh toán khi nhận phòng tại khách sạn. ");
            if (p.getChildPolicy() != null) sb.append("Trẻ em: ").append(p.getChildPolicy()).append(". ");
            if (p.getPetPolicy() != null) sb.append("Thú cưng: ").append(p.getPetPolicy()).append(". ");
        }

        // Các hạng phòng
        List<RoomType> roomTypes = roomTypeRepository.findByHotelIdAndActiveTrue(hotel.getId());
        if (!roomTypes.isEmpty()) {
            sb.append("Các hạng phòng: ");
            for (RoomType rt : roomTypes) {
                sb.append(rt.getName()).append(" (")
                        .append(rt.getBedType() != null ? rt.getBedType() : "giường đôi")
                        .append(", diện tích ").append(rt.getAreaM2() != null ? rt.getAreaM2() : 35).append("m2), ");
            }
        }

        return sb.toString();
    }

    private String buildMatchReason(String query, String profile, Hotel h) {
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

    private record VectorScoredHotel(Long hotelId, double similarity, String profileText) {}
}
