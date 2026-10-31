package com.mego.backend.customer.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "customer_wishlists",
        indexes = {
                @Index(name = "idx_wishlist_user", columnList = "user_id"),
                @Index(name = "idx_wishlist_hotel", columnList = "hotel_id")
        },
        uniqueConstraints = @UniqueConstraint(name = "uq_user_hotel_wishlist", columnNames = {"user_id", "hotel_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerWishlist extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "hotel_id", nullable = false, length = 100)
    private String hotelId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "location", length = 255)
    private String location;

    @Column(name = "stars")
    private int stars;

    @Column(name = "rating", precision = 3, scale = 2)
    private BigDecimal rating;

    @Column(name = "price_from", precision = 15, scale = 2)
    private BigDecimal priceFrom;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;
}

