package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomTypeDto {
    private Long id;
    private Long hotelId;
    private String name;
    private String description;
    private BigDecimal areaM2;
    private int maxAdults;
    private int maxChildren;
    private String bedType;
    private BigDecimal basePrice;
    private int totalRooms;
    private boolean active;
    private List<Long> amenityIds;
    private List<RoomTypeImageDto> images;
}

