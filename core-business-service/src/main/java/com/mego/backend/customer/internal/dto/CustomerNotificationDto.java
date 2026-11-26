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
    /** Frontend đọc trường "isRead" (Lombok/Jackson mặc định sẽ xuất "read"). */
    @com.fasterxml.jackson.annotation.JsonProperty("isRead")
    private boolean isRead;
    private String type;
    private String toUrl;
}

