package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomTypeImageDto {
    private Long id;
    private String url;
    private int sortOrder;
}

