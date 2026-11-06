package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelImageDto {
    private Long id;
    private String url;
    private String caption;
    private boolean primary;
    private int sortOrder;
}

