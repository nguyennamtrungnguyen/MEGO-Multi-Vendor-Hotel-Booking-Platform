package com.mego.backend.hotel.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

/**
 * Bản ghi Vector Embedding của khách sạn lưu trữ trực tiếp trong CSDL MariaDB.
 * Phục vụ cho tính năng Semantic Search (Vector Search) bằng mô hình Google Gemini Embedding.
 */
@Entity
@Table(
        name = "hotel_vectors",
        indexes = {
                @Index(name = "idx_hotel_vector_hotel_id", columnList = "hotel_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelVector extends BaseEntity {

    @NotNull
    @Column(name = "hotel_id", nullable = false, unique = true)
    private Long hotelId;

    @Column(name = "hotel_name", length = 255)
    private String hotelName;

    /** Nội dung văn bản mô tả đặc trưng tổng hợp của khách sạn (địa điểm, tiện nghi, phòng...) */
    @Column(name = "profile_text", columnDefinition = "LONGTEXT")
    private String profileText;

    /** Mảng số thực 768 chiều JSON [0.0123, -0.0456, ...] */
    @Column(name = "embedding_json", columnDefinition = "LONGTEXT", nullable = false)
    private String embeddingJson;

    /** Số chiều vector (mặc định 768 với Gemini text-embedding-004) */
    @Column(name = "dimensions", nullable = false)
    private int dimensions;

    /** Tên mô hình tạo embedding (ví dụ: text-embedding-004) */
    @Column(name = "model_name", length = 100)
    private String modelName;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;
}
