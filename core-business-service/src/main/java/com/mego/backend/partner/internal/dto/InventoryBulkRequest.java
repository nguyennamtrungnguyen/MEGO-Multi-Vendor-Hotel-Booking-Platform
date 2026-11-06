package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryBulkRequest {
    private List<Long> roomTypeIds;
    private String from; // yyyy-MM-dd
    private String to;   // yyyy-MM-dd
    private List<Integer> weekdays; // 1-7
    private PriceAdjust price;
    private AllotmentAdjust allotment;
    private Boolean closed;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PriceAdjust {
        private String mode; // SET, PERCENT, AMOUNT, RESET
        private BigDecimal value;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AllotmentAdjust {
        private String mode; // SET, REDUCE
        private Integer value;
    }
}

