package com.mego.ai.controller;


import com.mego.ai.service.*;
import com.mego.ai.dto.*;
import com.mego.ai.entity.*;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller cung cấp API tìm kiếm ngữ nghĩa Vector Search trên `ai-service` (PostgreSQL pgvector).
 * Giữ nguyên hợp đồng API với Frontend:
 * - `GET /api/hotels/vector-search`
 * - `POST /api/hotels/vector-search`
 * - `POST /api/hotels/vector-search/sync`
 */
@RestController
@RequestMapping("/api/hotels/vector-search")
@RequiredArgsConstructor
public class HotelVectorSearchController {

    private final HotelVectorSearchService vectorSearchService;

    /**
     * Tìm kiếm khách sạn bằng ngữ nghĩa Vector Search thông qua query parameter (GET).
     */
    @GetMapping
    public ResponseEntity<List<HotelSummaryDto>> searchByVectorGet(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "limit", required = false, defaultValue = "10") int limit,
            @RequestParam(name = "minScore", required = false) Double minScore
    ) {
        String searchQuery = (q != null && !q.isBlank()) ? q : query;
        if (searchQuery == null || searchQuery.isBlank()) {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(vectorSearchService.searchByVector(searchQuery, limit, minScore));
    }

    /**
     * Tìm kiếm khách sạn bằng ngữ nghĩa Vector Search thông qua JSON request body (POST).
     */
    @PostMapping
    public ResponseEntity<List<HotelSummaryDto>> searchByVectorPost(
            @RequestBody(required = false) VectorSearchRequestDto body
    ) {
        if (body == null) {
            return ResponseEntity.ok(List.of());
        }
        String searchQuery = (body.getQuery() != null && !body.getQuery().isBlank()) ? body.getQuery() : body.getQ();
        if (searchQuery == null || searchQuery.isBlank()) {
            return ResponseEntity.ok(List.of());
        }
        int limit = body.getLimit() != null && body.getLimit() > 0 ? body.getLimit() : 10;
        return ResponseEntity.ok(vectorSearchService.searchByVector(searchQuery, limit, body.getMinScore()));
    }

    /**
     * Kích hoạt đồng bộ thủ công toàn bộ danh sách khách sạn đang hoạt động vào Vector Database (pgvector).
     */
    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> syncVectors() {
        int count = vectorSearchService.syncAllHotelVectors();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Đã đồng bộ thành công " + count + " khách sạn vào Vector Database PostgreSQL (pgvector).",
                "syncedCount", count
        ));
    }

    @Data
    public static class VectorSearchRequestDto {
        private String q;
        private String query;
        private Integer limit;
        private Double minScore;
    }
}

