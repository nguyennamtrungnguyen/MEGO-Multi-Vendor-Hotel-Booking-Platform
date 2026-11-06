package com.mego.backend.partner.internal.dto;

import com.mego.backend.promotion.internal.domain.VoucherType;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromotionRequest {
    private String name;
    private String code;
    private VoucherType type;
    private BigDecimal value;
    private BigDecimal maxDiscount;
    private int minNights;
    private BigDecimal minOrderAmount;
    private List<Long> roomTypeIds;
    private String startDate;
    private String endDate;
    private List<Integer> weekdays;
    private Integer usageLimit;
}

