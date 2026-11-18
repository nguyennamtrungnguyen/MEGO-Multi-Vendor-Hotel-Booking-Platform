package com.mego.backend.payment.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.BookingInventoryService;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.domain.PaymentReportResolution;
import com.mego.backend.payment.internal.domain.PaymentReportStatus;
import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.payment.internal.dto.PaymentReportDto;
import com.mego.backend.payment.internal.dto.PaymentReportNoteDto;
import com.mego.backend.payment.internal.entity.PaymentReport;
import com.mego.backend.payment.internal.entity.PaymentReportNote;
import com.mego.backend.payment.internal.entity.PaymentRequest;
import com.mego.backend.payment.internal.repository.PaymentReportNoteRepository;
import com.mego.backend.payment.internal.repository.PaymentReportRepository;
import com.mego.backend.payment.internal.repository.PaymentRequestRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ConflictException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminPaymentReportService {

    private final PaymentReportRepository reportRepository;
    private final PaymentReportNoteRepository noteRepository;
    private final PaymentRequestRepository requestRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final BookingInventoryService bookingInventoryService;
    private final UnifiedNotificationService notificationService;

    private User getCurrentAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            throw new AuthenticationCredentialsNotFoundException("Vui lòng đăng nhập.");
        }
        if (auth.getDetails() instanceof Long userId) {
            Optional<User> byId = userRepository.findById(userId);
            if (byId.isPresent()) return byId.get();
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Tài khoản không tồn tại."));
    }

    @Transactional(readOnly = true)
    public List<PaymentReportDto> listReports(PaymentReportStatus status, Long hotelId) {
        List<PaymentReport> reports;
        if (status != null && hotelId != null) {
            reports = reportRepository.findByStatusAndHotelIdOrderByCreatedAtDesc(status, hotelId);
        } else if (status != null) {
            reports = reportRepository.findByStatusOrderByCreatedAtDesc(status);
        } else if (hotelId != null) {
            reports = reportRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);
        } else {
            reports = reportRepository.findAllByOrderByCreatedAtDesc();
        }

        List<Long> bookingIds = reports.stream().map(PaymentReport::getBookingId).distinct().toList();
        Map<Long, Booking> bookingMap = bookingIds.isEmpty()
                ? Map.of()
                : bookingRepository.findAllById(bookingIds).stream()
                        .collect(Collectors.toMap(Booking::getId, Function.identity()));

        List<Long> customerIds = reports.stream().map(PaymentReport::getCustomerId).distinct().toList();
        Map<Long, User> userMap = customerIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(customerIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        return reports.stream()
                .map(r -> toDto(r, bookingMap.get(r.getBookingId()), userMap.get(r.getCustomerId()), List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public PaymentReportDto getReportDetail(Long reportId) {
        PaymentReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo cáo khiếu nại."));
        Booking booking = bookingRepository.findById(report.getBookingId()).orElse(null);
        User customer = userRepository.findById(report.getCustomerId()).orElse(null);
        List<PaymentReportNoteDto> notes = loadNotes(report.getId());
        return toDto(report, booking, customer, notes);
    }

    @Transactional
    public PaymentReportNoteDto addNote(Long reportId, String noteText) {
        if (noteText == null || noteText.isBlank()) {
            throw new BadRequestException("Nội dung ghi chú không được để trống.");
        }
        User admin = getCurrentAdmin();
        PaymentReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo cáo khiếu nại."));

        PaymentReportNote saved = noteRepository.save(PaymentReportNote.builder()
                .reportId(report.getId())
                .adminId(admin.getId())
                .note(noteText.trim())
                .build());

        return PaymentReportNoteDto.builder()
                .id(saved.getId())
                .reportId(saved.getReportId())
                .adminId(admin.getId())
                .adminName(admin.getFullName())
                .note(saved.getNote())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Transactional
    public PaymentReportDto markInProgress(Long reportId) {
        User admin = getCurrentAdmin();
        PaymentReport report = reportRepository.findByIdForUpdate(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo cáo khiếu nại."));
        if (report.getStatus() == PaymentReportStatus.RESOLVED) {
            throw new ConflictException("Khiếu nại này đã được giải quyết.", report.getStatus().name());
        }
        report.setStatus(PaymentReportStatus.IN_PROGRESS);
        reportRepository.save(report);

        noteRepository.save(PaymentReportNote.builder()
                .reportId(report.getId())
                .adminId(admin.getId())
                .note("Quản trị viên đã tiếp nhận xử lý khiếu nại.")
                .build());

        return getReportDetail(reportId);
    }

    @Transactional
    public PaymentReportDto resolveReport(Long reportId, PaymentReportResolution resolution, String conclusion) {
        if (resolution == null || conclusion == null || conclusion.isBlank()) {
            throw new BadRequestException("Vui lòng chọn hướng xử lý và nhập kết luận.");
        }
        User admin = getCurrentAdmin();
        PaymentReport report = reportRepository.findByIdForUpdate(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo cáo khiếu nại."));
        if (report.getStatus() == PaymentReportStatus.RESOLVED) {
            throw new ConflictException("Khiếu nại này đã được giải quyết.", report.getStatus().name());
        }

        Booking booking = bookingRepository.findByIdForUpdate(report.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        LocalDateTime now = LocalDateTime.now();
        String cleanConclusion = conclusion.trim();

        List<PaymentRequest> pendingReqs = requestRepository.findByBookingIdAndStatusIn(
                booking.getId(), List.of(PaymentRequestStatus.PENDING));

        if (resolution == PaymentReportResolution.CONFIRM_BOOKING) {
            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setPaymentStatus("PAID");
            booking.setConfirmedAt(now);
            booking.setPaidAmount(booking.getTotal());
            bookingInventoryService.markSold(booking);
            bookingRepository.save(booking);

            for (PaymentRequest req : pendingReqs) {
                req.setStatus(PaymentRequestStatus.CONFIRMED);
                req.setRespondedAt(now);
                req.setRespondedBy(admin.getId());
                requestRepository.save(req);
            }

            notificationService.notify(
                    NotificationRole.CUSTOMER,
                    booking.getUserId(),
                    "REPORT_RESOLVED_CONFIRMED",
                    "Khiếu nại đã được giải quyết – Đặt phòng thành công",
                    "Quản trị viên đã xác nhận đơn " + booking.getBookingCode() + ". Kết luận: " + cleanConclusion,
                    booking.getId()
            );
            notificationService.notifyPartnerByHotelId(
                    report.getHotelId(),
                    "REPORT_RESOLVED_CONFIRMED",
                    "Khiếu nại đơn " + booking.getBookingCode() + " đã được xác nhận",
                    "Quản trị viên đã xử lý khiếu nại theo hướng xác nhận đặt phòng. Kết luận: " + cleanConclusion,
                    booking.getId()
            );
        } else {
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setPaymentStatus("REFUNDING");
            booking.setCancelReason(cleanConclusion);
            booking.setCancellationReason(cleanConclusion);
            booking.setCancellationRefund(booking.getTotal());
            bookingInventoryService.release(booking);
            bookingRepository.save(booking);

            for (PaymentRequest req : pendingReqs) {
                req.setStatus(PaymentRequestStatus.REJECTED);
                req.setRejectReason(cleanConclusion);
                req.setRespondedAt(now);
                req.setRespondedBy(admin.getId());
                requestRepository.save(req);
            }

            notificationService.notify(
                    NotificationRole.CUSTOMER,
                    booking.getUserId(),
                    "REPORT_RESOLVED_REFUND",
                    "Khiếu nại đã được giải quyết – Hủy đơn & hoàn tiền",
                    "Đơn " + booking.getBookingCode() + " đã được hủy và chuyển hoàn tiền. Kết luận: " + cleanConclusion,
                    booking.getId()
            );
            notificationService.notifyPartnerByHotelId(
                    report.getHotelId(),
                    "REPORT_RESOLVED_REFUND",
                    "Khiếu nại đơn " + booking.getBookingCode() + " đã hủy & hoàn tiền",
                    "Quản trị viên đã xử lý khiếu nại theo hướng hủy đơn & hoàn tiền. Kết luận: " + cleanConclusion,
                    booking.getId()
            );
        }

        report.setStatus(PaymentReportStatus.RESOLVED);
        report.setResolution(resolution);
        report.setConclusion(cleanConclusion);
        report.setResolvedAt(now);
        report.setResolvedBy(admin.getId());
        reportRepository.save(report);

        noteRepository.save(PaymentReportNote.builder()
                .reportId(report.getId())
                .adminId(admin.getId())
                .note("Đã giải quyết (" + resolution.name() + "): " + cleanConclusion)
                .build());

        return getReportDetail(reportId);
    }

    private List<PaymentReportNoteDto> loadNotes(Long reportId) {
        List<PaymentReportNote> notes = noteRepository.findByReportIdOrderByCreatedAtAsc(reportId);
        List<Long> adminIds = notes.stream().map(PaymentReportNote::getAdminId).distinct().toList();
        Map<Long, User> adminMap = adminIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(adminIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        return notes.stream().map(n -> {
            User a = adminMap.get(n.getAdminId());
            return PaymentReportNoteDto.builder()
                    .id(n.getId())
                    .reportId(n.getReportId())
                    .adminId(n.getAdminId())
                    .adminName(a != null ? a.getFullName() : "Admin")
                    .note(n.getNote())
                    .createdAt(n.getCreatedAt())
                    .build();
        }).toList();
    }

    private PaymentReportDto toDto(PaymentReport r, Booking b, User customer, List<PaymentReportNoteDto> notes) {
        return PaymentReportDto.builder()
                .id(r.getId())
                .bookingId(r.getBookingId())
                .bookingCode(b != null ? b.getBookingCode() : null)
                .hotelId(r.getHotelId())
                .hotelName(b != null ? b.getHotelName() : null)
                .customerId(r.getCustomerId())
                .customerName(customer != null ? customer.getFullName() : (b != null ? b.getGuestName() : null))
                .customerEmail(customer != null ? customer.getEmail() : (b != null ? b.getContactEmail() : null))
                .customerPhone(customer != null ? customer.getPhone() : (b != null ? b.getContactPhone() : null))
                .bookingStatus(b != null ? b.getStatus().name() : null)
                .paymentStatus(b != null ? b.getPaymentStatus() : null)
                .amount(b != null && b.getTotal() != null ? b.getTotal().longValue() : 0L)
                .description(r.getDescription())
                .evidenceUrl(r.getEvidenceUrl())
                .status(r.getStatus().name())
                .resolution(r.getResolution() != null ? r.getResolution().name() : null)
                .conclusion(r.getConclusion())
                .createdAt(r.getCreatedAt())
                .resolvedAt(r.getResolvedAt())
                .resolvedBy(r.getResolvedBy())
                .notes(notes)
                .build();
    }
}
