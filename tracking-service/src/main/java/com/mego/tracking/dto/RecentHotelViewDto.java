package com.mego.tracking.dto;


import com.mego.tracking.document.*;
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
public class RecentHotelViewDto {
    private String eventId;
    private EventType eventType;
    private Long userId;
    private Long hotelId;
    private Instant timestamp;
    private Map<String, Object> payload;
}

