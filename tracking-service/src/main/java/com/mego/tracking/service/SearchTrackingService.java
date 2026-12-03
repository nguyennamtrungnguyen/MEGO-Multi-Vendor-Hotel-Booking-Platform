package com.mego.tracking.service;


import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.document.TrackingEventDocument;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Xử lý chuẩn hóa sự kiện {@code SEARCH_HOTEL}.
 */
@Service
public class SearchTrackingService {

    /**
     * Chuẩn hóa từ khóa tìm kiếm về chữ thường đã cắt khoảng trắng (normalizedKeyword) cho sự kiện SEARCH_HOTEL.
     */
    public void enrichSearchEvent(TrackingEventDocument doc) {
        Map<String, Object> payload = doc.getPayload() != null
                ? new HashMap<>(doc.getPayload())
                : new HashMap<>();

        Object queryObj = payload.getOrDefault("query", payload.get("keyword"));
        if (queryObj instanceof String q && !q.isBlank()) {
            payload.put("normalizedKeyword", q.trim().toLowerCase(Locale.ROOT));
        }
        doc.setPayload(payload);
    }
}

