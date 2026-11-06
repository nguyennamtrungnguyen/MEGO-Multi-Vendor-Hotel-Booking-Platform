package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketRequest {
    private Long hotelId;
    private String category;
    private String priority;
    private String subject;
    private String description;
    private List<String> relatedBookingCodes;
    private List<TicketAttachmentDto> attachments;
}

