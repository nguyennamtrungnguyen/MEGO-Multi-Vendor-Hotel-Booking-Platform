package com.mego.backend.payment.internal.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDto {
    private Long id;
    private String role;
    private Long targetId;
    private String type;
    private String title;
    private String body;
    private Long bookingId;
    private boolean read;
    private LocalDateTime createdAt;
}
