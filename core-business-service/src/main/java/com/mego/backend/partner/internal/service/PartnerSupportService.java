package com.mego.backend.partner.internal.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.SupportTicket;
import com.mego.backend.partner.internal.entity.TicketMessage;
import com.mego.backend.partner.internal.repository.SupportTicketRepository;
import com.mego.backend.partner.internal.repository.TicketMessageRepository;
import com.mego.backend.shared.dto.UploadResponseDto;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import com.mego.backend.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerSupportService {

    /** Thời hạn tiếp nhận theo mức ưu tiên (khớp PRIORITY_SLA_MINUTES ở frontend). */
    private static final Map<String, Integer> SLA_MINUTES = Map.of(
            "URGENT", 15, "HIGH", 60, "MEDIUM", 4 * 60, "LOW", 24 * 60);
    private static final int MAX_ATTACHMENTS = 5;
    private static final long MAX_ATTACHMENT_BYTES = 25L * 1024 * 1024;
    private static final Set<String> ATTACHMENT_EXTENSIONS = Set.of("png", "jpg", "jpeg", "pdf", "json", "log", "txt");
    private static final int REOPEN_DAYS = 7;
    private static final int MAX_BOOKING_CODES = 10;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final SupportTicketRepository ticketRepository;
    private final TicketMessageRepository messageRepository;
    private final PartnerAuthHelper authHelper;
    private final FileStorageService fileStorageService;
    private final BookingRepository bookingRepository;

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
    public SupportTicketDto createTicket(TicketRequest req, List<MultipartFile> files) {
        if (req.getHotelId() != null) authHelper.assertOwnsHotel(req.getHotelId());
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();

        String subject = trim(req.getSubject());
        String description = trim(req.getDescription());
        if (subject.length() < 10 || subject.length() > 150) throw new BadRequestException("Tiêu đề từ 10 đến 150 ký tự.");
        if (description.length() < 20 || description.length() > 3000) throw new BadRequestException("Nội dung từ 20 đến 3.000 ký tự.");
        if (req.getCategory() == null || req.getCategory().isBlank()) throw new BadRequestException("Vui lòng chọn chủ đề yêu cầu.");
        String priority = req.getPriority() == null ? "" : req.getPriority().trim().toUpperCase();
        if (!SLA_MINUTES.containsKey(priority)) throw new BadRequestException("Mức ưu tiên không hợp lệ.");
        List<String> bookingCodes = normalizeBookingCodes(req.getRelatedBookingCodes());
        assertBookingCodesOwned(bookingCodes, req.getHotelId());

        List<TicketAttachmentDto> attachments = storeAttachments(files);

        SupportTicket t = SupportTicket.builder()
                .code("TK-TMP-" + UUID.randomUUID())
                .partnerProfileId(profile.getId())
                .hotelId(req.getHotelId())
                .category(req.getCategory().trim())
                .priority(priority)
                .subject(subject)
                .status("OPEN")
                .slaDueAt(LocalDateTime.now().plusMinutes(SLA_MINUTES.get(priority)))
                .relatedBookingCodes(new ArrayList<>(bookingCodes))
                .build();
        SupportTicket saved = ticketRepository.save(t);
        // Mã ticket theo id → không trùng (trước đây millis % 1e6 có thể trùng)
        saved.setCode("TK-%d-%06d".formatted(LocalDateTime.now().getYear(), saved.getId()));
        ticketRepository.save(saved);

        messageRepository.save(TicketMessage.builder()
                .ticketId(saved.getId())
                .author("PARTNER")
                .authorName("Đối tác")
                .content(description)
                .attachmentsJson(toJson(attachments))
                .build());

        return toDto(saved);
    }

    @Transactional
    public SupportTicketDto addMessage(Long ticketId, String content, List<MultipartFile> files) {
        SupportTicket t = ownedTicket(ticketId);
        if ("CLOSED".equalsIgnoreCase(t.getStatus())) {
            throw new BadRequestException("Yêu cầu đã đóng, hãy mở lại trước khi trao đổi tiếp.");
        }
        String text = trim(content);
        if (text.length() < 2 || text.length() > 3000) throw new BadRequestException("Tin nhắn từ 2 đến 3.000 ký tự.");
        List<TicketAttachmentDto> attachments = storeAttachments(files);

        messageRepository.save(TicketMessage.builder()
                .ticketId(t.getId())
                .author("PARTNER")
                .authorName("Đối tác")
                .content(text)
                .attachmentsJson(toJson(attachments))
                .build());

        // Đối tác phản hồi câu trả lời của MeGo → quay về MeGo xử lý tiếp
        if ("ANSWERED".equalsIgnoreCase(t.getStatus())) {
            t.setStatus("IN_PROGRESS");
        }
        ticketRepository.save(t);
        return toDto(t);
    }

    @Transactional
    public SupportTicketDto closeTicket(Long ticketId) {
        SupportTicket t = ownedTicket(ticketId);
        if ("CLOSED".equalsIgnoreCase(t.getStatus())) {
            throw new BadRequestException("Yêu cầu đã được đóng trước đó.");
        }
        t.setStatus("CLOSED");
        t.setClosedAt(LocalDateTime.now());
        ticketRepository.save(t);
        return toDto(t);
    }

    @Transactional
    public SupportTicketDto reopenTicket(Long ticketId) {
        SupportTicket t = ownedTicket(ticketId);
        if (!"CLOSED".equalsIgnoreCase(t.getStatus())) {
            throw new BadRequestException("Chỉ mở lại được yêu cầu đã đóng.");
        }
        if (t.getClosedAt() != null && t.getClosedAt().isBefore(LocalDateTime.now().minusDays(REOPEN_DAYS))) {
            throw new BadRequestException("Chỉ mở lại được trong " + REOPEN_DAYS + " ngày sau khi đóng. Vui lòng tạo yêu cầu mới.");
        }
        t.setStatus("IN_PROGRESS");
        t.setClosedAt(null);
        ticketRepository.save(t);
        return toDto(t);
    }

    // ── Nội bộ ───────────────────────────────────────────────────────────────

    private SupportTicket ownedTicket(Long ticketId) {
        SupportTicket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "id", ticketId));
        authHelper.assertSameProfile(t.getPartnerProfileId());
        return t;
    }

    private List<TicketAttachmentDto> storeAttachments(List<MultipartFile> files) {
        List<MultipartFile> nonEmpty = files == null ? List.of()
                : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (nonEmpty.size() > MAX_ATTACHMENTS) throw new BadRequestException("Tối đa " + MAX_ATTACHMENTS + " tệp đính kèm.");
        List<TicketAttachmentDto> result = new ArrayList<>();
        for (MultipartFile f : nonEmpty) {
            UploadResponseDto stored = fileStorageService.store(f, ATTACHMENT_EXTENSIONS, MAX_ATTACHMENT_BYTES);
            result.add(TicketAttachmentDto.builder()
                    .name(stored.getOriginalName())
                    .size(stored.getSize())
                    .mimeType(stored.getContentType())
                    .url(stored.getUrl())
                    .build());
        }
        return result;
    }

    private static String toJson(List<TicketAttachmentDto> attachments) {
        if (attachments == null || attachments.isEmpty()) return null;
        try {
            return JSON.writeValueAsString(attachments);
        } catch (Exception e) {
            throw new IllegalArgumentException("Không ghi được danh sách tệp đính kèm", e);
        }
    }

    private static List<TicketAttachmentDto> fromJson(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new TypeReference<List<TicketAttachmentDto>>() {});
        } catch (Exception e) {
            log.warn("[PartnerSupportService] attachments_json không đọc được: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Mã đơn đính kèm phải là đơn của khách sạn thuộc đối tác (và đúng khách sạn của ticket nếu có chọn),
     * để ticket không trỏ tới đơn của đối tác khác.
     */
    private void assertBookingCodesOwned(List<String> codes, Long hotelId) {
        if (codes.isEmpty()) return;
        List<Hotel> hotels = authHelper.getPartnerHotels().stream()
                .filter(h -> hotelId == null || h.getId().equals(hotelId))
                .toList();
        Set<String> keys = hotels.stream()
                .flatMap(h -> PartnerAuthHelper.bookingHotelKeys(h).stream())
                .map(k -> k.toLowerCase())
                .collect(Collectors.toSet());
        for (String code : codes) {
            Booking booking = bookingRepository.findByBookingCode(code).orElse(null);
            if (booking == null || booking.getHotelId() == null || !keys.contains(booking.getHotelId().trim().toLowerCase())) {
                throw new BadRequestException("Không tìm thấy đơn " + code
                        + (hotelId != null ? " ở khách sạn đã chọn." : " thuộc khách sạn của bạn."));
            }
        }
    }

    private static List<String> normalizeBookingCodes(List<String> codes) {
        if (codes == null) return List.of();
        List<String> result = codes.stream()
                .filter(c -> c != null && !c.isBlank())
                .map(c -> c.trim().toUpperCase().replaceFirst("^#", ""))
                .distinct()
                .toList();
        if (result.size() > MAX_BOOKING_CODES) throw new BadRequestException("Tối đa " + MAX_BOOKING_CODES + " mã đơn liên quan.");
        return result;
    }

    private static String trim(String v) {
        return v == null ? "" : v.trim();
    }

    private SupportTicketDto toDto(SupportTicket t) {
        List<TicketMessage> msgs = messageRepository.findByTicketIdOrderByIdAsc(t.getId());
        List<TicketMessageDto> msgDtos = msgs.stream().map(m -> TicketMessageDto.builder()
                .id(m.getId())
                .author(m.getAuthor())
                .authorName(m.getAuthorName())
                .content(m.getContent())
                .createdAt(m.getCreatedAt() != null ? m.getCreatedAt().toString() : LocalDateTime.now().toString())
                .attachments(fromJson(m.getAttachmentsJson()))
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
