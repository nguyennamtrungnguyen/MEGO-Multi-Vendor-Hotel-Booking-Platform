package com.mego.backend.hotel.internal.service;

import com.mego.backend.hotel.HotelChangedEvent;
import com.mego.backend.shared.outbox.OutboxEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lắng nghe đồng bộ {@link HotelChangedEvent} của Spring Modulith và ghi vào bảng {@code outbox_events}
 * trong CÙNG database transaction với nghiệp vụ thay đổi khách sạn/hạng phòng.
 */
@Component
@RequiredArgsConstructor
public class HotelOutboxEventListener {

    private final OutboxEventService outboxEventService;

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    public void onHotelChanged(HotelChangedEvent event) {
        if (event == null || event.hotelId() == null) {
            return;
        }
        String changeType = event.type() != null ? event.type().name() : "UPDATED";
        outboxEventService.recordHotelChanged(event.hotelId(), changeType);
    }
}

