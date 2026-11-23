package com.mego.backend.customer.internal.repository;

import com.mego.backend.customer.internal.entity.PointHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointHistoryRepository extends JpaRepository<PointHistory, Long> {

    List<PointHistory> findByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByUserIdAndBookingCodeAndPointsGreaterThan(Long userId, String bookingCode, int points);
}

