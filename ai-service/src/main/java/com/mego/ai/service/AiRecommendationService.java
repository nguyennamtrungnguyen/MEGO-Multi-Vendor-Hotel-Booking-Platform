package com.mego.ai.service;



import com.mego.ai.consumer.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.client.*;
import com.mego.ai.config.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Dịch vụ gợi ý khách sạn cá nhân hóa bằng AI (AI Recommendation) dựa trên ngữ cảnh sở thích hoặc điểm đến.
 */
@Service
@RequiredArgsConstructor
public class AiRecommendationService {

    private final HotelVectorSearchService vectorSearchService;

    /**
     * Trả về danh sách khách sạn gợi ý theo sở thích tìm kiếm hoặc mặc định khu nghỉ dưỡng cao cấp tại điểm đến.
     */
    public List<HotelSummaryDto> recommendForContext(String preferenceQuery, String city, int limit) {
        String effectiveQuery = (preferenceQuery != null && !preferenceQuery.isBlank())
                ? preferenceQuery
                : "khu nghỉ dưỡng 5 sao cao cấp hồ bơi vô cực gần biển " + (city != null ? city : "Đà Nẵng Phú Quốc");
        return vectorSearchService.searchByVector(effectiveQuery, limit > 0 ? limit : 6, 0.03);
    }
}

