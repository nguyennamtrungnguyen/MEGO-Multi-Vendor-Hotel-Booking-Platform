package com.mego.backend.review.internal.entity;

import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "review_reviews",
        indexes = {
                @Index(name = "idx_rev_hotel", columnList = "hotel_id"),
                @Index(name = "idx_rev_booking", columnList = "booking_id"),
                @Index(name = "idx_rev_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Review extends BaseEntity {

    @Column(name = "hotel_id", nullable = false)
    private Long hotelId;

    @Column(name = "booking_id")
    private Long bookingId;

    @Column(name = "booking_code", length = 64)
    private String bookingCode;

    @Column(name = "room_type_id")
    private Long roomTypeId;

    @Column(name = "room_type_name", length = 150)
    private String roomTypeName;

    @Column(name = "guest_name", length = 150)
    private String guestName;

    @Column(name = "member_tier", length = 50)
    private String memberTier;

    @Column(name = "travel_type", length = 50)
    private String travelType; // COUPLE, FAMILY, BUSINESS, SOLO, FRIENDS

    @Column(name = "stay_from")
    private LocalDate stayFrom;

    @Column(name = "stay_to")
    private LocalDate stayTo;

    @Column(name = "rating", nullable = false)
    private int rating;

    // Criteria: 1-5
    @Builder.Default
    @Column(name = "criteria_cleanliness", nullable = false)
    private int cleanliness = 5;

    @Builder.Default
    @Column(name = "criteria_service", nullable = false)
    private int service = 5;

    @Builder.Default
    @Column(name = "criteria_amenities", nullable = false)
    private int amenities = 5;

    @Builder.Default
    @Column(name = "criteria_location", nullable = false)
    private int location = 5;

    @Builder.Default
    @Column(name = "criteria_value", nullable = false)
    private int value = 5;

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Builder.Default
    @Column(name = "language", length = 10)
    private String language = "vi";

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "review_photos",
            joinColumns = @JoinColumn(name = "review_id")
    )
    @Column(name = "photo_url", length = 1000)
    @Builder.Default
    private List<String> photoUrls = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ReviewStatus status = ReviewStatus.VISIBLE;

    // Reply
    @Column(name = "reply_content", columnDefinition = "TEXT")
    private String replyContent;

    @Column(name = "replied_at")
    private LocalDateTime repliedAt;

    @Column(name = "replied_by", length = 150)
    private String repliedBy;

    // Report
    @Column(name = "report_reason", length = 50)
    private String reportReason;

    @Column(name = "report_note", columnDefinition = "TEXT")
    private String reportNote;

    @Column(name = "reported_at")
    private LocalDateTime reportedAt;
}

