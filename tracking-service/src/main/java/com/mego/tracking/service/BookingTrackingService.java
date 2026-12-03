package com.mego.tracking.service;


import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.document.TrackingEventDocument;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Xử lý chuẩn hóa sự kiện {@code BOOKING_CONFIRMED} và {@code CANCEL_BOOKING}.
 */
@Service
public class BookingTrackingService {

    /**
     * Bổ sung và chuẩn hóa trường hotelId từ payload cho các sự kiện đặt phòng hoặc hủy phòng trước khi lưu MongoDB.
     */
    public void enrichBookingEvent(TrackingEventDocument doc) {
        Map<String, Object> payload = doc.getPayload() != null
                ? new HashMap<>(doc.getPayload())
                : new HashMap<>();

        if (doc.getHotelId() == null && payload.get("hotelId") != null) {
            Object rawHotelId = payload.get("hotelId");
            if (rawHotelId instanceof Number n) {
                doc.setHotelId(n.longValue());
            } else if (rawHotelId instanceof String s && !s.isBlank()) {
                try {
                    doc.setHotelId(Long.parseLong(s.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        doc.setPayload(payload);
    }
}

