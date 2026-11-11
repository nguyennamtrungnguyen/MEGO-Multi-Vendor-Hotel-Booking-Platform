package com.mego.tracking.dto;


import com.mego.tracking.document.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrackingEventItemRequest {

    @Size(max = 100, message = "eventId tối đa 100 ký tự")
    private String eventId;

    @NotNull(message = "eventType không được để trống")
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
}

