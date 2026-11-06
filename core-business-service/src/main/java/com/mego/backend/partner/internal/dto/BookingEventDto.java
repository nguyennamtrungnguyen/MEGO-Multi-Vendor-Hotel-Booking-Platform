package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingEventDto {
    private String at;
    private String actor;
    private String message;
}

