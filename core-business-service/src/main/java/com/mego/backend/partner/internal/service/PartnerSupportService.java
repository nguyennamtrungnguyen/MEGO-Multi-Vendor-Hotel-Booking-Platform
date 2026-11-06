package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.SupportTicket;
import com.mego.backend.partner.internal.entity.TicketMessage;
import com.mego.backend.partner.internal.repository.SupportTicketRepository;
import com.mego.backend.partner.internal.repository.TicketMessageRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerSupportService {

    private final SupportTicketRepository ticketRepository;
    private final TicketMessageRepository messageRepository;
    private final PartnerAuthHelper authHelper;

    public SupportContactDto getContact() {
        return SupportContactDto.builder()
                .hotline("1900 888 999")
                .email("partner-support@mego.vn")
                .accountManager(SupportContactDto.AccountManagerInfo.builder()
                        .name("Hoàng Nam")
                        .phone("0908 123 456")
                        .workingHours("08:00 – 22:00 hằng ngày")
                        .online(true)
                        .build())
                .build();
    }

    @Transactional(readOnly = true)
    public List<SupportTicketDto> listTickets() {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        List<SupportTicket> tickets = ticketRepository.findByPartnerProfileIdOrderByUpdatedAtDesc(profile.getId());
        return tickets.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional
    public SupportTicketDto createTicket(TicketRequest req) {
        if (req.getHotelId() != null) authHelper.assertOwnsHotel(req.getHotelId());
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        String code = "TK-" + System.currentTimeMillis() % 1000000;

        SupportTicket t = SupportTicket.builder()
                .code(code)
                .partnerProfileId(profile.getId())
                .hotelId(req.getHotelId())
                .category(req.getCategory())
                .priority(req.getPriority())
                .subject(req.getSubject())
                .status("OPEN")
                .slaDueAt(LocalDateTime.now().plusHours(4))
                .relatedBookingCodes(req.getRelatedBookingCodes() != null ? new ArrayList<>(req.getRelatedBookingCodes()) : List.of())
                .build();

        SupportTicket saved = ticketRepository.save(t);

        if (req.getDescription() != null && !req.getDescription().isEmpty()) {
            TicketMessage msg = TicketMessage.builder()
                    .ticketId(saved.getId())
                    .author("PARTNER")
                    .authorName("Đối tác")
                    .content(req.getDescription())
                    .build();
            messageRepository.save(msg);
        }

        return toDto(saved);
    }

    @Transactional
    public SupportTicketDto addMessage(Long ticketId, String content, List<TicketAttachmentDto> attachments) {
        SupportTicket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "id", ticketId));
        authHelper.assertSameProfile(t.getPartnerProfileId());

        TicketMessage msg = TicketMessage.builder()
                .ticketId(t.getId())
                .author("PARTNER")
                .authorName("Đối tác")
                .content(content)
                .build();
        messageRepository.save(msg);

        if ("ANSWERED".equalsIgnoreCase(t.getStatus())) {
            t.setStatus("IN_PROGRESS");
            ticketRepository.save(t);
        }

        return toDto(t);
    }

    @Transactional
    public SupportTicketDto closeTicket(Long ticketId) {
        SupportTicket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "id", ticketId));
        authHelper.assertSameProfile(t.getPartnerProfileId());

        t.setStatus("CLOSED");
        t.setClosedAt(LocalDateTime.now());
        ticketRepository.save(t);
        return toDto(t);
    }

    @Transactional
    public SupportTicketDto reopenTicket(Long ticketId) {
        SupportTicket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "id", ticketId));
        authHelper.assertSameProfile(t.getPartnerProfileId());

        t.setStatus("IN_PROGRESS");
        t.setClosedAt(null);
        ticketRepository.save(t);
        return toDto(t);
    }

    private SupportTicketDto toDto(SupportTicket t) {
        List<TicketMessage> msgs = messageRepository.findByTicketIdOrderByIdAsc(t.getId());
        List<TicketMessageDto> msgDtos = msgs.stream().map(m -> TicketMessageDto.builder()
                .id(m.getId())
                .author(m.getAuthor())
                .authorName(m.getAuthorName())
                .content(m.getContent())
                .createdAt(m.getCreatedAt() != null ? m.getCreatedAt().toString() : LocalDateTime.now().toString())
                .attachments(List.of())
                .build()
        ).collect(Collectors.toList());

        SupportTicketDto.AssigneeInfo assignee = null;
        if (t.getAssigneeName() != null) {
            assignee = SupportTicketDto.AssigneeInfo.builder()
                    .name(t.getAssigneeName())
                    .team(t.getAssigneeTeam() != null ? t.getAssigneeTeam() : "Hỗ trợ vận hành")
                    .build();
        }

        return SupportTicketDto.builder()
                .id(t.getId())
                .code(t.getCode())
                .hotelId(t.getHotelId())
                .category(t.getCategory())
                .priority(t.getPriority())
                .subject(t.getSubject())
                .relatedBookingCodes(t.getRelatedBookingCodes() != null ? new ArrayList<>(t.getRelatedBookingCodes()) : List.of())
                .status(t.getStatus())
                .createdAt(t.getCreatedAt() != null ? t.getCreatedAt().toString() : LocalDateTime.now().toString())
                .updatedAt(t.getUpdatedAt() != null ? t.getUpdatedAt().toString() : LocalDateTime.now().toString())
                .slaDueAt(t.getSlaDueAt() != null ? t.getSlaDueAt().toString() : null)
                .firstResponseAt(t.getFirstResponseAt() != null ? t.getFirstResponseAt().toString() : null)
                .closedAt(t.getClosedAt() != null ? t.getClosedAt().toString() : null)
                .assignee(assignee)
                .messages(msgDtos)
                .build();
    }
}

