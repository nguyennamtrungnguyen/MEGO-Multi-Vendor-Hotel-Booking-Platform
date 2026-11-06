package com.mego.tracking.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrackingOverviewDto {
    private int days;
    private long totalEvents;
    private long uniqueLoggedInUsers;
    private long uniqueAnonymousVisitors;
    private Map<String, Long> eventsByType;
    private List<PopularHotelStatDto> topHotels;
}

