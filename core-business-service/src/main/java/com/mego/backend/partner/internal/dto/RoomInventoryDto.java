package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomInventoryDto {
    private Long id;
    private Long roomTypeId;
    private String date; // yyyy-MM-dd
    private int totalRooms;
    private int availableRooms;
    private int heldRooms;
    private BigDecimal price;
    private boolean closed;
    private Long version;
    private BigDecimal effectivePrice;
}

