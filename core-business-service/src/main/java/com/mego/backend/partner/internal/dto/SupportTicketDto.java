package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportTicketDto {
    private Long id;
    private String code;
    private Long hotelId;
    private String category;
    private String priority;
    private String subject;
    private List<String> relatedBookingCodes;
    private String status;
    private String createdAt;
    private String updatedAt;
    private String slaDueAt;
    private String firstResponseAt;
    private String closedAt;
    private AssigneeInfo assignee;
    private List<TicketMessageDto> messages;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AssigneeInfo {
        private String name;
        private String team;
    }
}

