package com.mego.ai.consumer;


import com.mego.ai.service.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.config.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Consumer RabbitMQ của `ai-service`:
 * - CHỈ xử lý sự kiện `HOTEL_CHANGED`.
 * - Đảm bảo Idempotency qua bảng `processed_events` (`event_id` unique).
 * - Khi nhận sự kiện, gọi REST nội bộ sang `core-business-service` (`GET /internal/api/hotels/{id}`)
 *   để lấy dữ liệu khách sạn mới nhất và cập nhật lại 4 vector chunks (có kiểm tra SHA-256 hash).
 * - Nếu lỗi không thể phục hồi hoặc Core lỗi, ném `AmqpRejectAndDontRequeueException` để đẩy vào DLQ `mego.ai.dlq`.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HotelChangedEventConsumer {

    private final ProcessedEventRepository processedEventRepository;
    private final HotelVectorSyncService hotelVectorSyncService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Lắng nghe sự kiện HOTEL_CHANGED từ RabbitMQ, kiểm tra chống trùng lặp (Idempotency) và cập nhật lại vector của khách sạn.
     */
    @RabbitListener(queues = "${ai.rabbitmq.hotel-changed-queue:mego.ai.hotel-changed.queue}")
    @Transactional
    public void onHotelChangedMessage(String rawMessage) {
        try {
            JsonNode root = objectMapper.readTree(rawMessage);
            String eventId = textOrNull(root, "eventId");
            String eventType = textOrNull(root, "eventType");
            Long hotelId = longOrNull(root, "hotelId");
            if (hotelId == null) {
                hotelId = longOrNull(root, "aggregateId");
            }
            String changeType = textOrNull(root, "changeType");

            if (eventId == null || eventId.isBlank()) {
                throw new IllegalArgumentException("Missing eventId in HOTEL_CHANGED payload");
            }

            if (eventType != null && !"HOTEL_CHANGED".equalsIgnoreCase(eventType)) {
                log.debug("[HotelChangedEventConsumer] Bỏ qua sự kiện không phải HOTEL_CHANGED: {}", eventType);
                return;
            }

            // Kiểm tra Idempotency qua bảng processed_events
            if (processedEventRepository.existsById(eventId)) {
                log.info("[HotelChangedEventConsumer] Bỏ qua sự kiện trùng lặp eventId={}", eventId);
                return;
            }

            if (hotelId == null) {
                throw new IllegalArgumentException("Missing hotelId in HOTEL_CHANGED payload for eventId=" + eventId);
            }

            hotelVectorSyncService.syncHotelByIdFromCore(hotelId, changeType);

            processedEventRepository.save(ProcessedEventEntity.builder()
                    .eventId(eventId)
                    .eventType("HOTEL_CHANGED")
                    .aggregateId(String.valueOf(hotelId))
                    .processedAt(Instant.now())
                    .build());

            log.info("[HotelChangedEventConsumer] Đã đồng bộ thành công HOTEL_CHANGED eventId={}, hotelId={}, changeType={}",
                    eventId, hotelId, changeType);
        } catch (Exception ex) {
            log.error("[HotelChangedEventConsumer] Lỗi xử lý message HOTEL_CHANGED, chuyển vào DLQ mego.ai.dlq: {}", ex.getMessage());
            throw new AmqpRejectAndDontRequeueException("Failed to process HOTEL_CHANGED message", ex);
        }
    }

    /**
     * Đọc an toàn một trường kiểu chuỗi từ JsonNode (trả về null nếu trường không tồn tại hoặc mang giá trị null).
     */
    private String textOrNull(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return (!v.isMissingNode() && !v.isNull()) ? v.asText() : null;
    }

    /**
     * Đọc an toàn một trường kiểu số nguyên Long từ JsonNode (hỗ trợ cả kiểu số lẫn chuỗi số).
     */
    private Long longOrNull(JsonNode node, String field) {
        JsonNode v = node.path(field);
        if (v.isMissingNode() || v.isNull()) return null;
        if (v.isNumber()) return v.asLong();
        try {
            return Long.parseLong(v.asText());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

