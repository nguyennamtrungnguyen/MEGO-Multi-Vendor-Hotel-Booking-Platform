package com.mego.tracking.service;


import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.document.TrackingEventDocument;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Xử lý chuẩn hóa sự kiện {@code PAGE_VIEW}.
 */
@Service
public class PageTrackingService {

    /**
     * Đảm bảo sự kiện xem trang (PAGE_VIEW) luôn có trường đường dẫn path (mặc định là "/") trong payload.
     */
    public void enrichPageView(TrackingEventDocument doc) {
        Map<String, Object> payload = doc.getPayload() != null
                ? new HashMap<>(doc.getPayload())
                : new HashMap<>();
        payload.putIfAbsent("path", "/");
        doc.setPayload(payload);
    }
}

