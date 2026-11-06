package com.mego.ai.recommendation;

import com.mego.ai.vectorsearch.HotelSummaryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/hotels/vector-search/recommendations")
@RequiredArgsConstructor
public class AiRecommendationController {

    private final AiRecommendationService recommendationService;

    @GetMapping
    public ResponseEntity<List<HotelSummaryDto>> getRecommendations(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "limit", required = false, defaultValue = "6") int limit
    ) {
        return ResponseEntity.ok(recommendationService.recommendForContext(q, city, limit));
    }
}

