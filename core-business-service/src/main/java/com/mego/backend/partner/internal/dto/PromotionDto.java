package com.mego.backend.partner.internal.dto;

import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.domain.VoucherType;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromotionDto {
    private Long id;
    private Long hotelId;
    private VoucherScope scope;
    private String name;
    private String code;
    private VoucherType type;
    private BigDecimal value;
    private BigDecimal maxDiscount;
    private int minNights;
    private BigDecimal minOrderAmount;
    private List<Long> roomTypeIds;
    private String startDate; // yyyy-MM-dd
    private String endDate;   // yyyy-MM-dd
    private List<Integer> weekdays;
    private Integer usageLimit;
    private int usedCount;
    private boolean active;
    private String createdAt;
    private String status; // SCHEDULED, RUNNING, PAUSED, EXPIRED, EXHAUSTED
}

