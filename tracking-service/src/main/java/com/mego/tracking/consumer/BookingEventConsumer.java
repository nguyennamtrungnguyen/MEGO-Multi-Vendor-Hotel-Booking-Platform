package com.mego.tracking.consumer;


import com.mego.tracking.service.*;
import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.config.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.tracking.document.EventType;
import com.mego.tracking.document.TrackingEventDocument;
import com.mego.tracking.repository.TrackingEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Consumer RabbitMQ nhận sự kiện {@code BOOKING_CONFIRMED} và {@code CANCEL_BOOKING} từ {@code core-business-service}:
 * <ul>
 *   <li>Đảm bảo tính <b>Idempotent</b> theo {@code eventId} (nhận trùng không lưu lại).</li>
 *   <li>Nếu message lỗi định dạng hoặc không hợp lệ -> ném {@link AmqpRejectAndDontRequeueException} để chuyển vào DLQ ({@code mego.tracking.booking.dlq}).</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingEventConsumer {

    private final TrackingEventRepository eventRepository;
    private final BookingTrackingService bookingTrackingService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Lắng nghe bản tin sự kiện đặt phòng/hủy phòng từ RabbitMQ, kiểm tra chống trùng lặp (Idempotency) và lưu vào MongoDB.
     */
    @RabbitListener(queues = BookingRabbitMqConfig.TRACKING_BOOKING_QUEUE)
    public void consumeBookingEvent(String rawMessage,
                                    @Header(value = "X-Event-Id", required = false) String headerEventId) {
        try {
            if (rawMessage == null || rawMessage.isBlank()) {
                throw new IllegalArgumentException("Empty RabbitMQ booking event payload");
            }

            Map<String, Object> payload = objectMapper.readValue(
                    rawMessage, new TypeReference<LinkedHashMap<String, Object>>() {});

            String eventId = firstNonBlank(
                    headerEventId,
                    payload.get("eventId") != null ? String.valueOf(payload.get("eventId")) : null
            );
            if (eventId == null) {
                throw new IllegalArgumentException("Missing eventId in RabbitMQ booking event");
            }

            // Idempotency check
            if (eventRepository.existsByEventId(eventId)) {
                log.info("[BookingEventConsumer] Bỏ qua sự kiện trùng lặp eventId={}", eventId);
                return;
            }

            String rawType = payload.get("eventType") != null ? String.valueOf(payload.get("eventType")) : "";
            EventType eventType;
            if ("BOOKING_CONFIRMED".equalsIgnoreCase(rawType)) {
                eventType = EventType.BOOKING_CONFIRMED;
            } else if ("CANCEL_BOOKING".equalsIgnoreCase(rawType)) {
                eventType = EventType.CANCEL_BOOKING;
            } else {
                throw new IllegalArgumentException("Unsupported booking eventType: " + rawType);
            }

            Long userId = parseLong(payload.get("userId"));
            Long hotelId = parseLong(payload.get("hotelId"));
            Instant timestamp = parseInstant(payload.get("timestamp"));

            TrackingEventDocument doc = TrackingEventDocument.builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .userId(userId)
                    .hotelId(hotelId)
                    .timestamp(timestamp)
                    .source("RABBITMQ_OUTBOX")
                    .payload(payload)
                    .build();

            bookingTrackingService.enrichBookingEvent(doc);
            eventRepository.save(doc);
            log.info("[BookingEventConsumer] Đã lưu sự kiện {} (eventId={}, hotelId={}, userId={})",
                    eventType, eventId, doc.getHotelId(), userId);

        } catch (Exception ex) {
            log.error("[BookingEventConsumer] Lỗi xử lý message RabbitMQ, đẩy vào DLQ: {}", ex.getMessage());
            throw new AmqpRejectAndDontRequeueException("Invalid booking event message: " + ex.getMessage(), ex);
        }
    }

    /**
     * Trả về chuỗi đầu tiên không rỗng trong danh sách các giá trị ứng viên truyền vào.
     */
    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    /**
     * Chuyển đổi an toàn một giá trị Object từ JSON sang kiểu số nguyên Long (trả về null nếu không hợp lệ).
     */
    private Long parseLong(Object val) {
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

    /**
     * Phân tích chuỗi thời gian chuẩn ISO-8601 sang kiểu Instant (mặc định lấy thời điểm hiện tại nếu lỗi).
     */
    private Instant parseInstant(Object val) {
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Instant.parse(s.trim());
            } catch (Exception ignored) {
            }
        }
        return Instant.now();
    }
}

