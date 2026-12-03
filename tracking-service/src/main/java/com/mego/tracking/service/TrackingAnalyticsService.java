package com.mego.tracking.service;


import com.mego.tracking.repository.*;
import com.mego.tracking.document.*;
import com.mego.tracking.dto.*;
import com.mego.tracking.document.EventType;
import com.mego.tracking.document.TrackingEventDocument;
import com.mego.tracking.repository.TrackingEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dịch vụ tổng hợp số liệu thống kê hành vi người dùng và xếp hạng độ phổ biến của khách sạn trên MongoDB.
 */
@Service
@RequiredArgsConstructor
public class TrackingAnalyticsService {

    private final TrackingEventRepository eventRepository;

    /**
     * Tính toán và trả về danh sách khách sạn có điểm phổ biến cao nhất trong khoảng N ngày gần đây.
     */
    public List<PopularHotelStatDto> getPopularHotels(int limit, int days) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        int safeDays = Math.max(1, Math.min(days, 365));
        Instant since = Instant.now().minus(safeDays, ChronoUnit.DAYS);

        List<TrackingEventDocument> events = eventRepository.findByTimestampGreaterThanEqual(since);
        return aggregatePopularHotels(events, safeLimit);
    }

    /**
     * Tổng hợp bức tranh toàn cảnh hoạt động hệ thống (tổng sự kiện, lượng user/khách ẩn danh duy nhất, top 5 khách sạn).
     */
    public TrackingOverviewDto getOverview(int days) {
        int safeDays = Math.max(1, Math.min(days, 365));
        Instant since = Instant.now().minus(safeDays, ChronoUnit.DAYS);

        List<TrackingEventDocument> events = eventRepository.findByTimestampGreaterThanEqual(since);

        Set<Long> uniqueUsers = new HashSet<>();
        Set<String> uniqueAnon = new HashSet<>();
        Map<EventType, Long> counts = new EnumMap<>(EventType.class);
        for (EventType type : EventType.values()) {
            counts.put(type, 0L);
        }

        for (TrackingEventDocument doc : events) {
            if (doc.getUserId() != null) {
                uniqueUsers.add(doc.getUserId());
            }
            if (doc.getAnonymousId() != null && !doc.getAnonymousId().isBlank()) {
                uniqueAnon.add(doc.getAnonymousId());
            }
            if (doc.getEventType() != null) {
                counts.merge(doc.getEventType(), 1L, Long::sum);
            }
        }

        Map<String, Long> eventsByType = new LinkedHashMap<>();
        counts.forEach((k, v) -> eventsByType.put(k.name(), v));

        return TrackingOverviewDto.builder()
                .days(safeDays)
                .totalEvents(events.size())
                .uniqueLoggedInUsers(uniqueUsers.size())
                .uniqueAnonymousVisitors(uniqueAnon.size())
                .eventsByType(eventsByType)
                .topHotels(aggregatePopularHotels(events, 5))
                .build();
    }

    /**
     * Gom nhóm sự kiện theo hotelId và tính điểm phổ biến theo trọng số: xem khách sạn (x1) + xem phòng (x2) + đặt thành công (x5).
     */
    private List<PopularHotelStatDto> aggregatePopularHotels(List<TrackingEventDocument> events, int limit) {
        Map<Long, HotelAccumulator> map = new HashMap<>();

        for (TrackingEventDocument doc : events) {
            if (doc.getHotelId() == null || doc.getEventType() == null) {
                continue;
            }
            HotelAccumulator acc = map.computeIfAbsent(doc.getHotelId(), HotelAccumulator::new);
            if (doc.getPayload() != null && doc.getPayload().get("hotelName") instanceof String name && !name.isBlank()) {
                acc.hotelName = name;
            }
            switch (doc.getEventType()) {
                case VIEW_HOTEL -> acc.hotelViews++;
                case VIEW_ROOM -> acc.roomViews++;
                case BOOKING_CONFIRMED -> acc.bookingsConfirmed++;
                default -> {
                }
            }
        }

        return map.values().stream()
                .map(acc -> {
                    long score = acc.hotelViews + (acc.roomViews * 2) + (acc.bookingsConfirmed * 5);
                    return PopularHotelStatDto.builder()
                            .hotelId(acc.hotelId)
                            .hotelName(acc.hotelName)
                            .hotelViews(acc.hotelViews)
                            .roomViews(acc.roomViews)
                            .bookingsConfirmed(acc.bookingsConfirmed)
                            .popularityScore(score)
                            .build();
                })
                .filter(dto -> dto.getPopularityScore() > 0)
                .sorted(Comparator.comparingLong(PopularHotelStatDto::getPopularityScore).reversed())
                .limit(limit)
                .toList();
    }

    private static class HotelAccumulator {
        final Long hotelId;
        String hotelName;
        long hotelViews;
        long roomViews;
        long bookingsConfirmed;

        /**
         * Khởi tạo bộ cộng dồn chỉ số tương tác cho một khách sạn theo hotelId.
         */
        HotelAccumulator(Long hotelId) {
            this.hotelId = hotelId;
        }
    }
}

