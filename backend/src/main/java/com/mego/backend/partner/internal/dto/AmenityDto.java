package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AmenityDto {
    private Long id;
    private String name;
    private String icon;
    private String scope;
    private String category;
}

