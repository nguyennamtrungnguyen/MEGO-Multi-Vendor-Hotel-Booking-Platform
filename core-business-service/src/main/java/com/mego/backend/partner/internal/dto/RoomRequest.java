package com.mego.backend.partner.internal.dto;

import com.mego.backend.inventory.internal.domain.RoomStatus;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomRequest {
    private String roomNumber;
    private Integer floor;
    private RoomStatus status;
}

