package com.mego.tracking.service;


import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.document.TrackingEventDocument;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Xử lý chuẩn hóa sự kiện {@code VIEW_HOTEL} và {@code VIEW_ROOM}.
 */
@Service
public class HotelTrackingService {

    public void enrichHotelOrRoomView(TrackingEventDocument doc) {
        Map<String, Object> payload = doc.getPayload() != null
                ? new HashMap<>(doc.getPayload())
                : new HashMap<>();

        if (doc.getHotelId() == null && payload.get("hotelId") != null) {
            Long parsed = tryParseLong(payload.get("hotelId"));
            if (parsed != null) {
                doc.setHotelId(parsed);
            }
        }
        if (doc.getHotelId() != null) {
            payload.putIfAbsent("hotelId", doc.getHotelId());
        }
        doc.setPayload(payload);
    }

    private Long tryParseLong(Object val) {
        if (val instanceof Number n) {
            return n.longValue();
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}

