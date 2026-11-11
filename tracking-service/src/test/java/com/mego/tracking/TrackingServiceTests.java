package com.mego.tracking;


import com.mego.tracking.controller.*;
import com.mego.tracking.service.*;
import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.consumer.*;
import com.mego.tracking.config.*;
import com.mego.tracking.dto.PopularHotelStatDto;
import com.mego.tracking.controller.TrackingAnalyticsController;
import com.mego.tracking.service.TrackingAnalyticsService;
import com.mego.tracking.dto.TrackingOverviewDto;
import com.mego.tracking.consumer.BookingEventConsumer;
import com.mego.tracking.service.BookingTrackingService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import com.mego.tracking.service.HotelTrackingService;
import com.mego.tracking.service.PageTrackingService;
import com.mego.tracking.service.SearchTrackingService;
import com.mego.tracking.document.EventType;
import com.mego.tracking.dto.RecentHotelViewDto;
import com.mego.tracking.controller.TrackingEventController;
import com.mego.tracking.document.TrackingEventDocument;
import com.mego.tracking.dto.TrackingEventIngestRequest;
import com.mego.tracking.dto.TrackingEventItemRequest;
import com.mego.tracking.repository.TrackingEventRepository;
import com.mego.tracking.dto.TrackingEventResponse;
import com.mego.tracking.service.UserActivityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TrackingServiceTests {

    private TrackingEventRepository eventRepository;
    private List<TrackingEventDocument> inMemoryStore;
    private TrackingEventController eventController;
    private TrackingAnalyticsController analyticsController;

    @BeforeEach
    void setUp() {
        inMemoryStore = new ArrayList<>();
        eventRepository = mock(TrackingEventRepository.class);

        when(eventRepository.existsByEventId(any())).thenAnswer(inv -> {
            String eventId = inv.getArgument(0);
            return inMemoryStore.stream().anyMatch(d -> d.getEventId().equals(eventId));
        });

        when(eventRepository.save(any(TrackingEventDocument.class))).thenAnswer(inv -> {
            TrackingEventDocument doc = inv.getArgument(0);
            inMemoryStore.add(doc);
            return doc;
        });

        when(eventRepository.findByTimestampGreaterThanEqual(any(Instant.class))).thenAnswer(inv -> {
            Instant since = inv.getArgument(0);
            return inMemoryStore.stream()
                    .filter(d -> !d.getTimestamp().isBefore(since))
                    .toList();
        });

        when(eventRepository.findByUserIdAndEventTypeInOrderByTimestampDesc(any(), any(), any())).thenAnswer(inv -> {
            Long userId = inv.getArgument(0);
            @SuppressWarnings("unchecked")
            List<EventType> types = new ArrayList<>((java.util.Collection<EventType>) inv.getArgument(1));
            return inMemoryStore.stream()
                    .filter(d -> userId.equals(d.getUserId()) && types.contains(d.getEventType()))
                    .sorted(Comparator.comparing(TrackingEventDocument::getTimestamp).reversed())
                    .toList();
        });

        UserActivityService userActivityService = new UserActivityService(
                eventRepository,
                new PageTrackingService(),
                new HotelTrackingService(),
                new SearchTrackingService(),
                new BookingTrackingService()
        );
        TrackingAnalyticsService analyticsService = new TrackingAnalyticsService(eventRepository);

        eventController = new TrackingEventController(userActivityService);
        analyticsController = new TrackingAnalyticsController(analyticsService);
    }

    @Test
    void shouldIngestSingleAnonymousEventAndEnrichPayload() {
        TrackingEventIngestRequest req = TrackingEventIngestRequest.builder()
                .eventType(EventType.SEARCH_HOTEL)
                .anonymousId("anon-123")
                .sessionId("sess-456")
                .payload(Map.of("keyword", "  Da Nang Beach  "))
                .build();

        ResponseEntity<TrackingEventResponse> resp = eventController.ingestEvents(null, null, null, req);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getAcceptedCount()).isEqualTo(1);
        assertThat(inMemoryStore).hasSize(1);
        assertThat(inMemoryStore.getFirst().getUserId()).isNull();
        assertThat(inMemoryStore.getFirst().getAnonymousId()).isEqualTo("anon-123");
        assertThat(inMemoryStore.getFirst().getPayload().get("normalizedKeyword")).isEqualTo("da nang beach");
    }

    @Test
    void shouldIngestBatchForAuthenticatedUserAndDeduplicateEventId() {
        TrackingEventItemRequest item1 = TrackingEventItemRequest.builder()
                .eventId("evt-dup-1")
                .eventType(EventType.VIEW_HOTEL)
                .hotelId(10L)
                .payload(Map.of("hotelName", "Sunrise Resort"))
                .build();
        TrackingEventItemRequest item2Duplicate = TrackingEventItemRequest.builder()
                .eventId("evt-dup-1")
                .eventType(EventType.VIEW_HOTEL)
                .hotelId(10L)
                .build();
        TrackingEventItemRequest item3Room = TrackingEventItemRequest.builder()
                .eventId("evt-room-2")
                .eventType(EventType.VIEW_ROOM)
                .hotelId(10L)
                .payload(Map.of("roomId", 101L))
                .build();

        TrackingEventIngestRequest batchReq = TrackingEventIngestRequest.builder()
                .events(List.of(item1, item2Duplicate, item3Room))
                .build();

        ResponseEntity<TrackingEventResponse> resp = eventController.ingestEvents(42L, "anon-42", "sess-42", batchReq);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getAcceptedCount()).isEqualTo(3);
        // Lưu thực tế trong MongoDB chỉ có 2 bản ghi vì evt-dup-1 bị trùng
        assertThat(inMemoryStore).hasSize(2);
        assertThat(inMemoryStore.getFirst().getUserId()).isEqualTo(42L);
    }

    @Test
    void shouldRejectEventWithoutUserIdOrAnonymousId() {
        TrackingEventIngestRequest req = TrackingEventIngestRequest.builder()
                .eventType(EventType.PAGE_VIEW)
                .build();

        assertThatThrownBy(() -> eventController.ingestEvents(null, null, null, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("anonymousId");
    }

    @Test
    void shouldRejectOversizedPayloadMap() {
        Map<String, Object> hugePayload = new HashMap<>();
        for (int i = 0; i < 35; i++) {
            hugePayload.put("key_" + i, "val_" + i);
        }
        TrackingEventIngestRequest req = TrackingEventIngestRequest.builder()
                .eventType(EventType.PAGE_VIEW)
                .anonymousId("anon-1")
                .payload(hugePayload)
                .build();

        assertThatThrownBy(() -> eventController.ingestEvents(null, null, null, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tối đa 30 trường");
    }

    @Test
    void shouldEnforceOwnerOrAdminOnRecentViews() {
        eventController.ingestEvents(42L, null, null, TrackingEventIngestRequest.builder()
                .eventType(EventType.VIEW_HOTEL)
                .hotelId(5L)
                .payload(Map.of("hotelName", "Grand Hotel"))
                .build());

        // User 99 cố tình xem lịch sử của User 42 -> 403 Forbidden
        assertThatThrownBy(() -> eventController.getRecentViews(42L, 10, 99L, "CUSTOMER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // Chính chủ User 42 xem -> 200 OK
        ResponseEntity<List<RecentHotelViewDto>> ownerResp =
                eventController.getRecentViews(42L, 10, 42L, "CUSTOMER");
        assertThat(ownerResp.getBody()).hasSize(1);
        assertThat(ownerResp.getBody().getFirst().getHotelId()).isEqualTo(5L);

        // ADMIN xem lịch sử của User 42 -> 200 OK
        ResponseEntity<List<RecentHotelViewDto>> adminResp =
                eventController.getRecentViews(42L, 10, 1L, "ADMIN");
        assertThat(adminResp.getBody()).hasSize(1);
    }

    @Test
    void shouldComputePopularHotelsAndOverviewForAdminOnly() {
        eventController.ingestEvents(10L, "anon-1", "s1", TrackingEventIngestRequest.builder()
                .events(List.of(
                        TrackingEventItemRequest.builder().eventType(EventType.VIEW_HOTEL).hotelId(1L)
                                .payload(Map.of("hotelName", "Hotel One")).build(),
                        TrackingEventItemRequest.builder().eventType(EventType.VIEW_ROOM).hotelId(1L).build(),
                        TrackingEventItemRequest.builder().eventType(EventType.BOOKING_CONFIRMED).hotelId(1L).build(),
                        TrackingEventItemRequest.builder().eventType(EventType.VIEW_HOTEL).hotelId(2L)
                                .payload(Map.of("hotelName", "Hotel Two")).build()
                ))
                .build());

        // Non-admin bị chặn 403
        assertThatThrownBy(() -> analyticsController.getPopularHotels(10, 30, "CUSTOMER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // Admin lấy top khách sạn
        ResponseEntity<List<PopularHotelStatDto>> popResp =
                analyticsController.getPopularHotels(10, 30, "ADMIN");
        assertThat(popResp.getBody()).hasSize(2);
        assertThat(popResp.getBody().getFirst().getHotelId()).isEqualTo(1L);
        // Score Hotel 1 = 1 (view) + 2 (room view) + 5 (booking) = 8
        assertThat(popResp.getBody().getFirst().getPopularityScore()).isEqualTo(8L);

        // Admin lấy overview
        ResponseEntity<TrackingOverviewDto> overviewResp =
                analyticsController.getOverview(30, "ADMIN");
        assertThat(overviewResp.getBody()).isNotNull();
        assertThat(overviewResp.getBody().getTotalEvents()).isEqualTo(4L);
        assertThat(overviewResp.getBody().getUniqueLoggedInUsers()).isEqualTo(1L);
    }

    @Test
    void shouldConsumeRabbitMqBookingEventsIdempotentlyAndRouteInvalidMessagesToDlq() {
        BookingEventConsumer consumer = new BookingEventConsumer(
                eventRepository, new BookingTrackingService());

        String confirmedJson = """
                {
                  "eventId": "outbox-evt-001",
                  "eventType": "BOOKING_CONFIRMED",
                  "bookingCode": "MEGO-2026-RMQ01",
                  "userId": 42,
                  "hotelId": 10,
                  "totalAmount": 3500000,
                  "timestamp": "2026-11-06T07:00:00Z"
                }
                """;

        // Lần 1: lưu thành công
        consumer.consumeBookingEvent(confirmedJson, "outbox-evt-001");
        assertThat(inMemoryStore).hasSize(1);
        assertThat(inMemoryStore.getFirst().getEventType()).isEqualTo(EventType.BOOKING_CONFIRMED);
        assertThat(inMemoryStore.getFirst().getSource()).isEqualTo("RABBITMQ_OUTBOX");
        assertThat(inMemoryStore.getFirst().getHotelId()).isEqualTo(10L);

        // Lần 2 (trùng eventId): Idempotent -> không lưu thêm bản ghi thứ 2
        consumer.consumeBookingEvent(confirmedJson, "outbox-evt-001");
        assertThat(inMemoryStore).hasSize(1);

        // Message lỗi định dạng -> ném AmqpRejectAndDontRequeueException để chuyển vào DLQ
        assertThatThrownBy(() -> consumer.consumeBookingEvent("{invalid-json", null))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}

