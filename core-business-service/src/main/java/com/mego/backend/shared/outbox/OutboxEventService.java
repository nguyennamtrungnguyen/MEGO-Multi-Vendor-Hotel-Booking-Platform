package com.mego.backend.shared.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ghi nhận sự kiện vào bảng {@code outbox_events} trong CÙNG database transaction với nghiệp vụ chính.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxEventService {

    public static final String EVENT_HOTEL_CHANGED = "HOTEL_CHANGED";
    public static final String EVENT_BOOKING_CONFIRMED = "BOOKING_CONFIRMED";
    public static final String EVENT_CANCEL_BOOKING = "CANCEL_BOOKING";

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Đóng gói dữ liệu sự kiện thành JSON và lưu bản ghi trạng thái PENDING vào bảng `outbox_events` cùng transaction nghiệp vụ.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordEvent(String eventType, String aggregateId, Map<String, Object> data) {
        String eventId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", eventType);
        envelope.put("aggregateId", aggregateId);
        envelope.put("timestamp", Instant.now().toString());
        if (data != null) {
            envelope.putAll(data);
        }

        String jsonPayload;
        try {
            jsonPayload = objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể serialize payload cho OutboxEvent: " + eventType, e);
        }

        OutboxEvent event = OutboxEvent.builder()
                .eventId(eventId)
                .eventType(eventType)
                .aggregateId(aggregateId)
                .payload(jsonPayload)
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .nextRetryAt(now)
                .createdAt(now)
                .build();

        OutboxEvent saved = outboxEventRepository.save(event);
        log.info("[OutboxEventService] Đã ghi OutboxEvent PENDING: type={}, aggregateId={}, eventId={}",
                eventType, aggregateId, eventId);
        return saved;
    }

    /**
     * Ghi nhận sự kiện `HOTEL_CHANGED` khi thông tin khách sạn được tạo mới, cập nhật, phê duyệt hoặc xóa để `ai-service` đồng bộ vector.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordHotelChanged(Long hotelId, String changeType) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("hotelId", hotelId);
        data.put("changeType", changeType);
        return recordEvent(EVENT_HOTEL_CHANGED, String.valueOf(hotelId), data);
    }

    /**
     * Ghi nhận sự kiện `BOOKING_CONFIRMED` khi đơn đặt phòng được xác nhận thành công để `tracking-service` thống kê.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordBookingConfirmed(Long bookingId,
                                              String bookingCode,
                                              Long userId,
                                              Long hotelId,
                                              Long roomTypeId,
                                              BigDecimal totalAmount) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bookingId", bookingId);
        data.put("bookingCode", bookingCode);
        data.put("userId", userId);
        data.put("hotelId", hotelId);
        data.put("roomTypeId", roomTypeId);
        data.put("totalAmount", totalAmount != null ? totalAmount : BigDecimal.ZERO);
        String aggId = bookingCode != null ? bookingCode : String.valueOf(bookingId);
        return recordEvent(EVENT_BOOKING_CONFIRMED, aggId, data);
    }

    /**
     * Ghi nhận sự kiện `CANCEL_BOOKING` khi đơn đặt phòng bị hủy để đồng bộ dữ liệu sang `tracking-service`.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordBookingCancelled(Long bookingId,
                                              String bookingCode,
                                              Long userId,
                                              Long hotelId,
                                              String reason) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bookingId", bookingId);
        data.put("bookingCode", bookingCode);
        data.put("userId", userId);
        data.put("hotelId", hotelId);
        data.put("reason", reason != null ? reason : "Cancelled");
        String aggId = bookingCode != null ? bookingCode : String.valueOf(bookingId);
        return recordEvent(EVENT_CANCEL_BOOKING, aggId, data);
    }
}

