package com.mego.backend.shared.outbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository JPA quản lý bảng `outbox_events` phục vụ cơ chế Transactional Outbox Pattern.
 */
@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Tìm bản ghi sự kiện Outbox theo mã định danh duy nhất `eventId`.
     */
    Optional<OutboxEvent> findByEventId(String eventId);

    /**
     * Lấy danh sách các sự kiện đang ở trạng thái chờ gửi (PENDING) và đã đến thời điểm cho phép thử gửi tiếp theo.
     */
    @Query("""
            SELECT e FROM OutboxEvent e
            WHERE e.status = :status
              AND (e.nextRetryAt IS NULL OR e.nextRetryAt <= :now)
            ORDER BY e.createdAt ASC
            """)
    List<OutboxEvent> findReadyToPublish(
            @Param("status") OutboxStatus status,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );
}

