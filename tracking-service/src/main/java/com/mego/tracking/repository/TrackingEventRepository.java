package com.mego.tracking.repository;


import com.mego.tracking.document.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repository Spring Data MongoDB truy vấn và lưu trữ tài liệu sự kiện hành vi (TrackingEventDocument).
 */
@Repository
public interface TrackingEventRepository extends MongoRepository<TrackingEventDocument, String> {

    /**
     * Kiểm tra xem mã sự kiện eventId đã tồn tại trong MongoDB hay chưa (phục vụ chống ghi trùng Idempotency).
     */
    boolean existsByEventId(String eventId);

    /**
     * Tìm chi tiết một bản ghi sự kiện theo mã định danh duy nhất eventId.
     */
    Optional<TrackingEventDocument> findByEventId(String eventId);

    /**
     * Truy vấn danh sách sự kiện của một người dùng lọc theo tập loại sự kiện (như VIEW_HOTEL, VIEW_ROOM), sắp xếp mới nhất trước.
     */
    List<TrackingEventDocument> findByUserIdAndEventTypeInOrderByTimestampDesc(
            Long userId,
            Collection<EventType> eventTypes,
            Pageable pageable
    );

    /**
     * Lấy toàn bộ các sự kiện phát sinh từ một mốc thời gian (since) trở lại đây để tính toán thống kê.
     */
    List<TrackingEventDocument> findByTimestampGreaterThanEqual(Instant since);
}

