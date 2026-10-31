package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryUpdateRequest {
    private BigDecimal price;
    private Integer availableRooms;
    private Boolean closed;
    private Long version;
}

