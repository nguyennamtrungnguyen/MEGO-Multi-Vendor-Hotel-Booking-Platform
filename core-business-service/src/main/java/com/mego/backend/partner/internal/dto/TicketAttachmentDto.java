package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketAttachmentDto {
    private String name;
    private long size;
    private String mimeType;
    private String url;
}

