package com.mego.backend.shared.outbox;

import com.mego.backend.shared.internalapi.InternalCoreApiController;
import com.mego.backend.shared.internalapi.ChatBookingRequestDto;
import com.mego.backend.shared.internalapi.ChatBookingResponseDto;
import com.mego.backend.shared.internalapi.InternalAdminChatContextResponse;
import com.mego.backend.shared.internalapi.InternalChatContextFilterRequest;
import com.mego.backend.shared.internalapi.InternalHotelDetailDto;
import com.mego.backend.shared.internalapi.InternalPartnerChatContextResponse;
import com.mego.backend.shared.internalapi.InternalRealtimeContextRequest;
import com.mego.backend.shared.internalapi.InternalRealtimeContextResponse;
import com.mego.backend.shared.internalapi.InternalCoreService;
import com.mego.backend.hotel.HotelChangedEvent;
import com.mego.backend.hotel.internal.service.HotelOutboxEventListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OutboxAndInternalApiTest {

    private OutboxEventRepository outboxEventRepository;
    private RabbitTemplate rabbitTemplate;
    private OutboxEventService outboxEventService;
    private OutboxPublisherScheduler publisherScheduler;
    private List<OutboxEvent> inMemoryOutbox;

    @BeforeEach
    void setUp() {
        inMemoryOutbox = new ArrayList<>();
        outboxEventRepository = mock(OutboxEventRepository.class);
        rabbitTemplate = mock(RabbitTemplate.class);

        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> {
            OutboxEvent ev = inv.getArgument(0);
            if (!inMemoryOutbox.contains(ev)) {
                inMemoryOutbox.add(ev);
            }
            return ev;
        });

        when(outboxEventRepository.findReadyToPublish(eq(OutboxStatus.PENDING), any(), any())).thenAnswer(inv ->
                inMemoryOutbox.stream()
                        .filter(e -> e.getStatus() == OutboxStatus.PENDING)
                        .toList()
        );

        outboxEventService = new OutboxEventService(outboxEventRepository);
        publisherScheduler = new OutboxPublisherScheduler(outboxEventRepository, rabbitTemplate);
        ReflectionTestUtils.setField(publisherScheduler, "exchangeName", "mego.events.exchange");
        ReflectionTestUtils.setField(publisherScheduler, "maxRetries", 3);
    }

    @Test
    void shouldRecordHotelChangedAndBookingEventsAndPublishToRabbitMq() {
        HotelOutboxEventListener listener = new HotelOutboxEventListener(outboxEventService);
        listener.onHotelChanged(new HotelChangedEvent(15L, HotelChangedEvent.ChangeType.UPDATED));

        outboxEventService.recordBookingConfirmed(
                100L, "MEGO-2026-TEST01", 42L, 15L, 200L, new BigDecimal("2500000")
        );

        assertThat(inMemoryOutbox).hasSize(2);
        assertThat(inMemoryOutbox.get(0).getEventType()).isEqualTo("HOTEL_CHANGED");
        assertThat(inMemoryOutbox.get(0).getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(inMemoryOutbox.get(1).getEventType()).isEqualTo("BOOKING_CONFIRMED");

        int published = publisherScheduler.publishPendingEvents();
        assertThat(published).isEqualTo(2);
        assertThat(inMemoryOutbox).allMatch(e -> e.getStatus() == OutboxStatus.PUBLISHED && e.getPublishedAt() != null);
        verify(rabbitTemplate, times(1)).send(eq("mego.events.exchange"), eq("HOTEL_CHANGED"), any(Message.class));
        verify(rabbitTemplate, times(1)).send(eq("mego.events.exchange"), eq("BOOKING_CONFIRMED"), any(Message.class));
    }

    @Test
    void shouldRetryWithBackoffAndMarkFailedAfterMaxRetries() {
        OutboxEvent ev = outboxEventService.recordBookingCancelled(
                101L, "MEGO-2026-CANCEL", 42L, 15L, "Customer changed plan"
        );

        doThrow(new RuntimeException("RabbitMQ connection refused"))
                .when(rabbitTemplate).send(any(String.class), any(String.class), any(Message.class));

        LocalDateTime beforeRetry = LocalDateTime.now();

        // Lần 1 lỗi -> retryCount = 1, status vẫn PENDING, nextRetryAt > now
        publisherScheduler.publishPendingEvents();
        assertThat(ev.getRetryCount()).isEqualTo(1);
        assertThat(ev.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(ev.getNextRetryAt()).isAfter(beforeRetry);

        // Lần 2 lỗi -> retryCount = 2, status vẫn PENDING
        publisherScheduler.publishPendingEvents();
        assertThat(ev.getRetryCount()).isEqualTo(2);
        assertThat(ev.getStatus()).isEqualTo(OutboxStatus.PENDING);

        // Lần 3 lỗi (= maxRetries) -> status chuyển sang FAILED
        publisherScheduler.publishPendingEvents();
        assertThat(ev.getRetryCount()).isEqualTo(3);
        assertThat(ev.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(ev.getLastError()).contains("RabbitMQ connection refused");
    }

    @Test
    void shouldServeInternalEndpointsAndRequireUserIdHeaderOnChatBook() {
        InternalCoreService internalCoreService = mock(InternalCoreService.class);
        when(internalCoreService.getInternalHotels()).thenReturn(List.of(
                InternalHotelDetailDto.builder().id(1L).name("Sunrise Resort").build()
        ));
        when(internalCoreService.getInternalHotelById(1L)).thenReturn(Optional.of(
                InternalHotelDetailDto.builder().id(1L).name("Sunrise Resort").build()
        ));
        when(internalCoreService.buildRealtimeContext(any())).thenReturn(
                InternalRealtimeContextResponse.builder()
                        .verifiedContext("VERIFIED_CONTEXT_BLOCK")
                        .hotels(List.of())
                        .build()
        );
        when(internalCoreService.createBookingFromChat(any(), eq(42L))).thenReturn(
                ChatBookingResponseDto.builder().success(true).bookingCode("MEGO-2026-AI42").build()
        );

        InternalCoreApiController controller = new InternalCoreApiController(internalCoreService);

        assertThat(controller.listHotels().getBody()).hasSize(1);
        assertThat(controller.getHotelById(1L).getBody()).isNotNull();
        assertThat(controller.getRealtimeContext(new InternalRealtimeContextRequest()).getBody().getVerifiedContext())
                .isEqualTo("VERIFIED_CONTEXT_BLOCK");

        // Gọi /internal/api/bookings/chat-book thiếu X-User-Id -> 401 Unauthorized
        ChatBookingRequestDto bookReq = ChatBookingRequestDto.builder()
                .hotelId("1").roomId("1").checkIn("2026-12-01").checkOut("2026-12-02")
                .rooms(1).adults(2).fullName("Test").email("t@mego.vn").phone("0900000000")
                .build();

        assertThatThrownBy(() -> controller.createBookingFromAiService(null, bookReq))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        // Có X-User-Id -> đặt phòng thành công
        var bookResp = controller.createBookingFromAiService(42L, bookReq);
        assertThat(bookResp.getBody()).isNotNull();
        assertThat(bookResp.getBody().getBookingCode()).isEqualTo("MEGO-2026-AI42");

        // Kiểm tra POST /internal/api/partners/{partnerId}/chat-context và POST /internal/api/admin/chat-context
        when(internalCoreService.buildPartnerChatContext(eq(10L), any())).thenReturn(
                InternalPartnerChatContextResponse.builder()
                        .partnerId(10L)
                        .businessName("Furama Da Nang Partner")
                        .totalRevenue(new BigDecimal("15000000"))
                        .verifiedContext("PARTNER_VERIFIED_CONTEXT")
                        .build()
        );
        when(internalCoreService.buildAdminChatContext(any())).thenReturn(
                InternalAdminChatContextResponse.builder()
                        .verifiedContext("ADMIN_VERIFIED_CONTEXT")
                        .build()
        );

        var partnerCtx = controller.getPartnerChatContext(10L, new InternalChatContextFilterRequest());
        assertThat(partnerCtx.getBody()).isNotNull();
        assertThat(partnerCtx.getBody().getPartnerId()).isEqualTo(10L);
        assertThat(partnerCtx.getBody().getVerifiedContext()).isEqualTo("PARTNER_VERIFIED_CONTEXT");

        var adminCtx = controller.getAdminChatContext(new InternalChatContextFilterRequest());
        assertThat(adminCtx.getBody()).isNotNull();
        assertThat(adminCtx.getBody().getVerifiedContext()).isEqualTo("ADMIN_VERIFIED_CONTEXT");
    }
}

