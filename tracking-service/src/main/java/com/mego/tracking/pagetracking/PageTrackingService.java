package com.mego.tracking.pagetracking;

import com.mego.tracking.useractivity.TrackingEventDocument;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Xử lý chuẩn hóa sự kiện {@code PAGE_VIEW}.
 */
@Service
public class PageTrackingService {

    public void enrichPageView(TrackingEventDocument doc) {
        Map<String, Object> payload = doc.getPayload() != null
                ? new HashMap<>(doc.getPayload())
                : new HashMap<>();
        payload.putIfAbsent("path", "/");
        doc.setPayload(payload);
    }
}

