package com.mego.backend.hotel.internal.controller;

import com.mego.backend.hotel.internal.dto.HotelSummaryDto;
import com.mego.backend.hotel.internal.service.HotelVectorSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Controller cung cấp API tìm kiếm ngữ nghĩa thông minh bằng Vector Database.
 */
@RestController
@RequestMapping("/api/hotels")
@RequiredArgsConstructor
public class HotelVectorSearchController {

    private final HotelVectorSearchService vectorSearchService;

    /**
     * Tìm kiếm khách sạn theo câu hỏi ngữ nghĩa tự nhiên.
     * Ví dụ: GET /api/hotels/vector-search?q=khách+sạn+lãng+mạn+view+biển+đà+nẵng
     */
    @GetMapping("/vector-search")
    public ResponseEntity<List<HotelSummaryDto>> searchByVector(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "limit", required = false, defaultValue = "10") int limit,
            @RequestParam(name = "minScore", required = false) Double minScore
    ) {
        String searchQuery = (q != null && !q.isBlank()) ? q : query;
        if (searchQuery == null || searchQuery.isBlank()) {
            return ResponseEntity.ok(List.of());
        }

        List<HotelSummaryDto> results = vectorSearchService.searchByVector(searchQuery, limit, minScore);
        return ResponseEntity.ok(results);
    }

    /**
     * Kích hoạt đồng bộ lại toàn bộ Vector Embeddings vào CSDL MariaDB.
     */
    @PostMapping("/vector-search/sync")
    public ResponseEntity<Map<String, Object>> syncVectors() {
        int count = vectorSearchService.syncAllHotelVectors();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Đã đồng bộ thành công " + count + " khách sạn vào Vector Database MariaDB.",
                "syncedCount", count
        ));
    }
}
