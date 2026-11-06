package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerNotificationDto {
    private String id;
    private String title;
    private String content;
    private String time;
    private boolean isRead;
    private String type;
    private String toUrl;
}

