package com.mego.backend.partner.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Part "data" khi trả lời ticket: { content, attachments } (attachments do server tự lập từ file thật). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketReplyRequest {
    private String content;
    private List<TicketAttachmentDto> attachments;
}
