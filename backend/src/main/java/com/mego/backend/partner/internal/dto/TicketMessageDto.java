package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketMessageDto {
    private Long id;
    private String author; // PARTNER, MEGO
    private String authorName;
    private String content;
    private String createdAt;
    private List<TicketAttachmentDto> attachments;
}

