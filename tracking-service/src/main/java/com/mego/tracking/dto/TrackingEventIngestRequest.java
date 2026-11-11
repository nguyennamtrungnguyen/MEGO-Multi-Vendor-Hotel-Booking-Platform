package com.mego.tracking.dto;


import com.mego.tracking.document.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Request linh hoạt cho {@code POST /api/tracking/events}:
 * Hỗ trợ gửi 1 sự kiện đơn lẻ HOẶC gửi theo lô (batch {@code events}, tối đa 50 sự kiện/lần).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrackingEventIngestRequest {

    @Size(max = 100, message = "eventId tối đa 100 ký tự")
    private String eventId;

    private EventType eventType;

    @Size(max = 100, message = "anonymousId tối đa 100 ký tự")
    private String anonymousId;

    @Size(max = 100, message = "sessionId tối đa 100 ký tự")
    private String sessionId;

    private Instant timestamp;

    @Size(max = 50, message = "source tối đa 50 ký tự")
    private String source;

    private Long hotelId;

    private Map<String, Object> payload;

    @Valid
    @Size(max = 50, message = "Batch tối đa 50 sự kiện mỗi lần gửi")
    private List<TrackingEventItemRequest> events;
}

