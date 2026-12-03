package com.mego.tracking.service;


import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.service.BookingTrackingService;
import com.mego.tracking.service.HotelTrackingService;
import com.mego.tracking.service.PageTrackingService;
import com.mego.tracking.service.SearchTrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dịch vụ trung tâm tiếp nhận sự kiện hành vi (đơn lẻ hoặc theo lô) và truy xuất lịch sử xem khách sạn gần đây của người dùng.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserActivityService {

    private static final int MAX_BATCH_SIZE = 50;
    private static final int MAX_PAYLOAD_KEYS = 30;
    private static final int MAX_PAYLOAD_CHARS = 8192;

    private final TrackingEventRepository eventRepository;
    private final PageTrackingService pageTrackingService;
    private final HotelTrackingService hotelTrackingService;
    private final SearchTrackingService searchTrackingService;
    private final BookingTrackingService bookingTrackingService;

    /**
     * Tiếp nhận sự kiện đơn hoặc batch.
     *
     * @param request         payload sự kiện đơn hoặc danh sách {@code events}
     * @param gatewayUserId   {@code userId} từ header {@code X-User-Id} do API Gateway xác thực (nullable với khách vãng lai)
     * @param headerAnonId    {@code anonymousId} từ header {@code X-Anonymous-Id} (nullable)
     * @param headerSessionId {@code sessionId} từ header {@code X-Session-Id} (nullable)
     */
    public TrackingEventResponse ingestEvents(TrackingEventIngestRequest request,
                                              Long gatewayUserId,
                                              String headerAnonId,
                                              String headerSessionId) {
        if (request == null) {
            throw new IllegalArgumentException("Payload sự kiện không được để trống");
        }

        List<TrackingEventItemRequest> items = resolveItems(request);
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Phải gửi ít nhất 1 sự kiện hợp lệ (eventType là bắt buộc)");
        }
        if (items.size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("Số lượng sự kiện trong 1 batch không được vượt quá " + MAX_BATCH_SIZE);
        }

        List<String> acceptedIds = new ArrayList<>(items.size());

        for (TrackingEventItemRequest item : items) {
            if (item.getEventType() == null) {
                throw new IllegalArgumentException("eventType không được để trống");
            }
            validatePayloadSize(item.getPayload());

            String resolvedAnonId = firstNonBlank(item.getAnonymousId(), headerAnonId, request.getAnonymousId());
            String resolvedSessionId = firstNonBlank(item.getSessionId(), headerSessionId, request.getSessionId());

            if (gatewayUserId == null
                    && (resolvedAnonId == null || resolvedAnonId.isBlank())
                    && (resolvedSessionId == null || resolvedSessionId.isBlank())) {
                throw new IllegalArgumentException(
                        "Người dùng chưa đăng nhập bắt buộc phải có anonymousId hoặc sessionId");
            }

            String eventId = (item.getEventId() != null && !item.getEventId().isBlank())
                    ? item.getEventId().trim()
                    : UUID.randomUUID().toString();

            // Đảm bảo tính Idempotent: nếu eventId đã tồn tại thì bỏ qua không lưu trùng
            if (eventRepository.existsByEventId(eventId)) {
                acceptedIds.add(eventId);
                continue;
            }

            TrackingEventDocument doc = TrackingEventDocument.builder()
                    .eventId(eventId)
                    .eventType(item.getEventType())
                    .userId(gatewayUserId)
                    .anonymousId(resolvedAnonId)
                    .sessionId(resolvedSessionId)
                    .timestamp(item.getTimestamp() != null ? item.getTimestamp() : Instant.now())
                    .source(firstNonBlank(item.getSource(), request.getSource(), "WEB"))
                    .hotelId(item.getHotelId() != null ? item.getHotelId() : request.getHotelId())
                    .payload(item.getPayload() != null ? new LinkedHashMap<>(item.getPayload()) : new LinkedHashMap<>())
                    .build();

            enrichByModule(doc);
            eventRepository.save(doc);
            acceptedIds.add(eventId);
        }

        return TrackingEventResponse.builder()
                .success(true)
                .acceptedCount(acceptedIds.size())
                .eventIds(acceptedIds)
                .build();
    }

    /**
     * Lấy danh sách các khách sạn/phòng mà người dùng vừa xem gần đây (đã khử trùng lặp theo từng hotelId).
     */
    public List<RecentHotelViewDto> getRecentViewsForUser(Long targetUserId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        List<TrackingEventDocument> docs = eventRepository.findByUserIdAndEventTypeInOrderByTimestampDesc(
                targetUserId,
                List.of(EventType.VIEW_HOTEL, EventType.VIEW_ROOM),
                PageRequest.of(0, safeLimit * 3)
        );

        Map<String, RecentHotelViewDto> deduplicated = new LinkedHashMap<>();
        for (TrackingEventDocument doc : docs) {
            String key = doc.getHotelId() != null
                    ? "hotel:" + doc.getHotelId()
                    : "event:" + doc.getEventId();
            deduplicated.putIfAbsent(key, RecentHotelViewDto.builder()
                    .eventId(doc.getEventId())
                    .eventType(doc.getEventType())
                    .userId(doc.getUserId())
                    .hotelId(doc.getHotelId())
                    .timestamp(doc.getTimestamp())
                    .payload(doc.getPayload())
                    .build());
            if (deduplicated.size() >= safeLimit) {
                break;
            }
        }
        return new ArrayList<>(deduplicated.values());
    }

    /**
     * Trích xuất danh sách sự kiện cần xử lý từ request (hỗ trợ cả mảng batch `events` lẫn sự kiện đơn lẻ).
     */
    private List<TrackingEventItemRequest> resolveItems(TrackingEventIngestRequest request) {
        if (request.getEvents() != null && !request.getEvents().isEmpty()) {
            return request.getEvents();
        }
        if (request.getEventType() != null) {
            return List.of(TrackingEventItemRequest.builder()
                    .eventId(request.getEventId())
                    .eventType(request.getEventType())
                    .anonymousId(request.getAnonymousId())
                    .sessionId(request.getSessionId())
                    .timestamp(request.getTimestamp())
                    .source(request.getSource())
                    .hotelId(request.getHotelId())
                    .payload(request.getPayload())
                    .build());
        }
        return List.of();
    }

    /**
     * Kiểm tra giới hạn số lượng trường và độ dài ký tự của map payload nhằm chống tấn công làm đầy dữ liệu.
     */
    private void validatePayloadSize(Map<String, Object> payload) {
        if (payload == null || payload.isEmpty()) {
            return;
        }
        if (payload.size() > MAX_PAYLOAD_KEYS) {
            throw new IllegalArgumentException(
                    "Payload vượt quá số lượng trường cho phép (tối đa " + MAX_PAYLOAD_KEYS + " trường)");
        }
        int totalChars = payload.toString().length();
        if (totalChars > MAX_PAYLOAD_CHARS) {
            throw new IllegalArgumentException(
                    "Kích thước payload vượt quá giới hạn cho phép (" + MAX_PAYLOAD_CHARS + " ký tự)");
        }
    }

    /**
     * Điều phối làm giàu và chuẩn hóa dữ liệu sự kiện sang service chuyên trách tương ứng với từng EventType.
     */
    private void enrichByModule(TrackingEventDocument doc) {
        switch (doc.getEventType()) {
            case PAGE_VIEW -> pageTrackingService.enrichPageView(doc);
            case VIEW_HOTEL, VIEW_ROOM -> hotelTrackingService.enrichHotelOrRoomView(doc);
            case SEARCH_HOTEL -> searchTrackingService.enrichSearchEvent(doc);
            case BOOKING_CONFIRMED, CANCEL_BOOKING -> bookingTrackingService.enrichBookingEvent(doc);
        }
    }

    /**
     * Trả về chuỗi đầu tiên khác null và không chỉ chứa khoảng trắng trong danh sách truyền vào.
     */
    private String firstNonBlank(String... candidates) {
        for (String c : candidates) {
            if (c != null && !c.isBlank()) {
                return c.trim();
            }
        }
        return null;
    }
}

