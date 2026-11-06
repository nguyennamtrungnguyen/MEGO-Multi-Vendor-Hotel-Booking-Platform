package com.mego.tracking.useractivity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/**
 * Document MongoDB lưu trữ thống nhất các sự kiện hành vi người dùng (cả đã đăng nhập và khách vãng lai).
 *
 * <ul>
 *   <li>Index đơn trên {@code eventId} (unique), {@code userId}, {@code eventType}, {@code hotelId}, {@code anonymousId}.</li>
 *   <li>TTL Index trên {@code timestamp} (tự động dọn dẹp dữ liệu cũ sau 90 ngày).</li>
 *   <li>Compound Indexes tối ưu cho truy vấn {@code recent-views} theo user và thống kê {@code popular-hotels}.</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "tracking_events")
@CompoundIndexes({
        @CompoundIndex(name = "idx_user_event_time", def = "{'userId': 1, 'eventType': 1, 'timestamp': -1}"),
        @CompoundIndex(name = "idx_event_hotel_time", def = "{'eventType': 1, 'hotelId': 1, 'timestamp': -1}")
})
public class TrackingEventDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String eventId;

    @Indexed
    private EventType eventType;

    @Indexed
    private Long userId;

    @Indexed
    private String anonymousId;

    @Indexed
    private String sessionId;

    @Indexed(expireAfter = "90d")
    private Instant timestamp;

    private String source;

    @Indexed
    private Long hotelId;

    private Map<String, Object> payload;
}

