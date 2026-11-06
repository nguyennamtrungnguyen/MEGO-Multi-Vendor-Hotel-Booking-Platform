package com.mego.backend.partner.internal.dto;

import com.mego.backend.inventory.internal.domain.RoomStatus;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomDto {
    private Long id;
    private Long roomTypeId;
    private String roomNumber;
    private Integer floor;
    private RoomStatus status;
}

