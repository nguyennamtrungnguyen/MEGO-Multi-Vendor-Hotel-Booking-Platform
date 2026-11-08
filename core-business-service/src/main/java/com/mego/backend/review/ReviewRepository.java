package com.mego.backend.review;

import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.review.internal.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByHotelIdOrderByCreatedAtDesc(Long hotelId);
    List<Review> findByHotelIdAndStatusOrderByCreatedAtDesc(Long hotelId, ReviewStatus status);

    /** Đánh giá đã bị đối tác báo cáo (đang chờ hoặc đã được admin xử lý), mới nhất trước. */
    List<Review> findByReportedAtIsNotNullOrderByReportedAtDesc();
}

