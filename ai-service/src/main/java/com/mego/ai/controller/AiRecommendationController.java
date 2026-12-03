package com.mego.ai.controller;


import com.mego.ai.service.*;
import com.mego.ai.dto.*;
import com.mego.ai.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST Controller cung cấp API gợi ý khách sạn thông minh theo ngữ cảnh và thành phố.
 */
@RestController
@RequestMapping("/api/hotels/vector-search/recommendations")
@RequiredArgsConstructor
public class AiRecommendationController {

    private final AiRecommendationService recommendationService;

    /**
     * Trả về danh sách khách sạn gợi ý dựa trên từ khóa nhu cầu (q), thành phố (city) và giới hạn số lượng (limit).
     */
    @GetMapping
    public ResponseEntity<List<HotelSummaryDto>> getRecommendations(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "limit", required = false, defaultValue = "6") int limit
    ) {
        return ResponseEntity.ok(recommendationService.recommendForContext(q, city, limit));
    }
}

