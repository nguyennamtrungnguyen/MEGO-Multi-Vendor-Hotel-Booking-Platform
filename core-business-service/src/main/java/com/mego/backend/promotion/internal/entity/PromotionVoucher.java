package com.mego.backend.promotion.internal.entity;

import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "promotion_vouchers",
        indexes = {
                @Index(name = "idx_voucher_hotel", columnList = "hotel_id"),
                @Index(name = "idx_voucher_code", columnList = "code")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromotionVoucher extends BaseEntity {

    @Column(name = "hotel_id")
    private Long hotelId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 20)
    @Builder.Default
    private VoucherScope scope = VoucherScope.PARTNER;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private VoucherType type;

    @Column(name = "discount_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal value;

    @Column(name = "max_discount", precision = 15, scale = 2)
    private BigDecimal maxDiscount;

    @Builder.Default
    @Column(name = "min_nights")
    private int minNights = 1;

    @Column(name = "min_order_amount", precision = 15, scale = 2)
    private BigDecimal minOrderAmount;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "usage_limit")
    private Integer usageLimit;

    @Builder.Default
    @Column(name = "used_count", nullable = false)
    private int usedCount = 0;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "promotion_voucher_weekdays",
            joinColumns = @JoinColumn(name = "voucher_id")
    )
    @Column(name = "weekday")
    @Builder.Default
    private List<Integer> weekdays = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "promotion_voucher_room_types",
            joinColumns = @JoinColumn(name = "voucher_id")
    )
    @Column(name = "room_type_id")
    @Builder.Default
    private List<Long> roomTypeIds = new ArrayList<>();
}

