package com.mego.tracking.repository;


import com.mego.tracking.document.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TrackingEventRepository extends MongoRepository<TrackingEventDocument, String> {

    boolean existsByEventId(String eventId);

    Optional<TrackingEventDocument> findByEventId(String eventId);

    List<TrackingEventDocument> findByUserIdAndEventTypeInOrderByTimestampDesc(
            Long userId,
            Collection<EventType> eventTypes,
            Pageable pageable
    );

    List<TrackingEventDocument> findByTimestampGreaterThanEqual(Instant since);
}

