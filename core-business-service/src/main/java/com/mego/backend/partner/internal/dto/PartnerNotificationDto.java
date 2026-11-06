package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerNotificationDto {
    private Long id;
    private String title;
    private String description;
    private String time;
    private boolean unread;
    private String to;
}

