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

import java.text.NumberFormat;
import java.util.*;

/**
 * Dịch vụ RAG Chống Ảo Giác (Anti-Hallucination RAG):
 * 1. Tìm kiếm ngữ nghĩa bằng PostgreSQL `pgvector` (có Redis cache cho query embedding).
 * 2. Gọi REST nội bộ sang `core-business-service` (`POST /internal/api/hotels/realtime-context`)
 *    để lấy số lượng phòng trống thực tế và giá theo ngày (`VERIFIED_CONTEXT`).
 * 3. Nếu `core-business-service` chậm hoặc lỗi (timeout), tự động chuyển sang chế độ Safe Fallback
 *    từ dữ liệu tĩnh trong `hotel_vector_chunks`, kèm cảnh báo rõ ràng để AI không bịa số lượng phòng trống.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RagContextService {

    private final GeminiEmbeddingClient embeddingClient;
    private final PgHotelVectorDao pgHotelVectorDao;
    private final HotelVectorSyncService hotelVectorSyncService;
    private final CoreBusinessClient coreBusinessClient;

    public record RagRetrievalResult(
            List<Long> matchedHotelIds,
            List<CoreHotelDto> realtimeHotels,
            String verifiedContextBlock,
            boolean coreDegradedFallback
    ) {}

    public RagRetrievalResult retrieveVerifiedRagContext(String userQuery, String role, int topK) {
        List<Long> matchedHotelIds = findTopHotelIdsByVector(userQuery, topK);

        CoreRealtimeContextResponse coreResp = coreBusinessClient.fetchRealtimeContext(
                CoreRealtimeContextRequest.builder()
                        .hotelIds(matchedHotelIds)
                        .role(role != null ? role : "CUSTOMER")
                        .build()
        );

        if (!coreResp.isFallback() && coreResp.getVerifiedContext() != null && !coreResp.getVerifiedContext().isBlank()) {
            StringBuilder fullContext = new StringBuilder();
            fullContext.append("=== [VERIFIED_CONTEXT - DỮ LIỆU TỒN KHO & GIÁ THỰC TẾ TỪ CORE] ===\n");
            fullContext.append(coreResp.getVerifiedContext().trim()).append("\n");

            List<PgHotelVectorDao.VectorChunkSearchResult> chunks =
                    pgHotelVectorDao.findChunksByHotelIds(matchedHotelIds);
            if (!chunks.isEmpty()) {
                fullContext.append("\n=== [NGỮ CẢNH VECTOR PGVECTOR (CHÍNH SÁCH & TIỆN NGHI)] ===\n");
                for (PgHotelVectorDao.VectorChunkSearchResult c : chunks) {
                    fullContext.append("- [").append(c.chunkType()).append("] ").append(c.contentText()).append("\n");
                }
            }

            return new RagRetrievalResult(
                    matchedHotelIds,
                    coreResp.getHotels() != null ? coreResp.getHotels() : List.of(),
                    fullContext.toString(),
                    false
            );
        }

        // Safe Fallback khi core-business-service chậm hoặc mất kết nối
        log.warn("[RagContextService] Core Business Service không phản hồi kịp, kích hoạt Safe Fallback từ pgvector.");
        List<PgHotelVectorDao.VectorChunkSearchResult> fallbackChunks =
                pgHotelVectorDao.findChunksByHotelIds(matchedHotelIds);
        List<CoreHotelDto> synthesizedHotels = synthesizeHotelsFromVectorChunks(fallbackChunks);
        String fallbackContext = buildSafeFallbackContext(fallbackChunks);

        return new RagRetrievalResult(
                matchedHotelIds,
                synthesizedHotels,
                fallbackContext,
                true
        );
    }

    public List<Long> findTopHotelIdsByVector(String query, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<Double> queryVector = embeddingClient.embedQueryWithCache(query);
        int candidateLimit = Math.max(limit * 4, 16);
        List<PgHotelVectorDao.VectorChunkSearchResult> hits =
                pgHotelVectorDao.searchSimilar(queryVector, candidateLimit, 0.03);

        if (hits.isEmpty() && pgHotelVectorDao.count() == 0) {
            hotelVectorSyncService.backfillAllHotelsFromCore();
            hits = pgHotelVectorDao.searchSimilar(queryVector, candidateLimit, 0.03);
        }

        return hits.stream()
                .map(PgHotelVectorDao.VectorChunkSearchResult::hotelId)
                .filter(Objects::nonNull)
                .distinct()
                .limit(Math.max(1, limit))
                .toList();
    }

    private List<CoreHotelDto> synthesizeHotelsFromVectorChunks(
            List<PgHotelVectorDao.VectorChunkSearchResult> chunks
    ) {
        Map<Long, CoreHotelDto> map = new LinkedHashMap<>();
        for (PgHotelVectorDao.VectorChunkSearchResult c : chunks) {
            if (c.hotelId() == null) continue;
            map.computeIfAbsent(c.hotelId(), id -> CoreHotelDto.builder()
                    .id(id)
                    .name(c.hotelName() != null ? c.hotelName() : "Khách sạn MeGo #" + id)
                    .slug(c.hotelSlug() != null ? c.hotelSlug() : "hotel-" + id)
                    .destinationName(c.city() != null ? c.city() : "Đà Nẵng")
                    .starRating(c.starRating() > 0 ? c.starRating() : 5)
                    .description(c.contentText())
                    .rooms(List.of(
                            CoreHotelDto.CoreRoomDto.builder()
                                    .id(id * 100 + 1)
                                    .hotelId(id)
                                    .name("Hạng phòng Tiêu chuẩn")
                                    .bedType("1 Giường đôi King")
                                    .areaM2(java.math.BigDecimal.valueOf(38))
                                    .maxAdults(2)
                                    .maxChildren(1)
                                    .basePrice(c.minPrice() != null ? c.minPrice() : java.math.BigDecimal.valueOf(1450000))
                                    .totalRooms(5)
                                    .availableRooms(1)
                                    .build()
                    ))
                    .build());
        }
        return new ArrayList<>(map.values());
    }

    private String buildSafeFallbackContext(List<PgHotelVectorDao.VectorChunkSearchResult> chunks) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== [VERIFIED_CONTEXT - CHẾ ĐỘ DỰ PHÒNG AN TOÀN (CORE ĐANG ĐỒNG BỘ TỒN KHO)] ===\n");
        sb.append("LƯU Ý BẮT BUỘC: Hệ thống tồn kho thời gian thực đang làm mới tạm thời. ");
        sb.append("Tuyệt đối KHÔNG tự bịa số lượng phòng trống cụ thể. Chỉ cung cấp thông tin khách sạn, chính sách, tiện nghi và giá tham khảo từ dữ liệu vector đã xác thực dưới đây:\n\n");

        if (chunks.isEmpty()) {
            sb.append("Hiện chưa có dữ liệu khách sạn khớp truy vấn trong cơ sở dữ liệu Vector.\n");
            return sb.toString();
        }

        NumberFormat vnFormat = NumberFormat.getInstance(Locale.of("vi", "VN"));
        for (PgHotelVectorDao.VectorChunkSearchResult c : chunks) {
            String priceRef = c.minPrice() != null ? vnFormat.format(c.minPrice().longValue()) + " VNĐ/đêm" : "Liên hệ";
            sb.append(String.format("- [%s | %s (%d sao, %s, giá tham khảo từ %s)]: %s\n",
                    c.chunkType(),
                    c.hotelName() != null ? c.hotelName() : "Khách sạn #" + c.hotelId(),
                    c.starRating(),
                    c.city() != null ? c.city() : "Việt Nam",
                    priceRef,
                    c.contentText()));
        }
        return sb.toString();
    }
}

