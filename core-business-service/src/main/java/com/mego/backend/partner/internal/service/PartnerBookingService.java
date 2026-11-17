package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.booking.BookingDecisionEvent;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import org.springframework.context.ApplicationEventPublisher;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.entity.BookingEvent;
import com.mego.backend.booking.internal.entity.BookingSurcharge;
import com.mego.backend.booking.internal.repository.BookingEventRepository;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.booking.internal.repository.BookingSurchargeRepository;
import com.mego.backend.inventory.internal.domain.RoomStatus;
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerBookingService {

    private final BookingRepository bookingRepository;
    private final BookingSurchargeRepository surchargeRepository;
    private final BookingEventRepository eventRepository;
    private final RoomRepository roomRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final com.mego.backend.shared.outbox.OutboxEventService outboxEventService;
    private final PartnerAuthHelper authHelper;
    private final com.mego.backend.booking.BookingInventoryService bookingInventoryService;
    private final ApplicationEventPublisher eventPublisher;
    private final PromotionVoucherRepository promotionVoucherRepository;

    /** Đơn của khách sạn (đã kiểm quyền sở hữu), đọc cả đơn cũ lưu slug. */
    private List<Booking> hotelBookings(Long hotelId) {
        return bookingRepository.findByHotelIdInOrderByCreatedAtDesc(
                PartnerAuthHelper.bookingHotelKeys(authHelper.requireOwnedHotel(hotelId)));
    }

    /** Đơn thuộc khách sạn của đối tác đang đăng nhập, ngược lại 404. */
    private Booking ownedBooking(Long id) {
        Booking b = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));
        authHelper.assertOwnsHotelKey(b.getHotelId());
        return b;
    }

    @Transactional(readOnly = true)
    public PageDto<BookingSummaryDto> listBookings(
            Long hotelId, String status, String quick, String q, Long roomTypeId,
            String channel, String from, String to, int page, int size
    ) {
        authHelper.requirePermission(PartnerPermission.BOOKING_VIEW);
        List<Booking> all = hotelBookings(hotelId);
        String today = LocalDate.now().toString();

        List<Booking> filtered = all.stream().filter(b -> {
            if (status != null && !status.isEmpty() && !b.getStatus().name().equalsIgnoreCase(status)) return false;
            if (channel != null && !channel.isEmpty() && b.getChannel() != null && !b.getChannel().equalsIgnoreCase(channel)) return false;
            if (roomTypeId != null && !roomTypeId.equals(PartnerAuthHelper.parseNumericId(b.getRoomTypeId()))) return false;

            if (q != null && !q.trim().isEmpty()) {
                String keyword = q.trim().toLowerCase();
                boolean matchCode = b.getBookingCode() != null && b.getBookingCode().toLowerCase().contains(keyword);
                boolean matchName = b.getGuestName() != null && b.getGuestName().toLowerCase().contains(keyword);
                boolean matchPhone = b.getContactPhone() != null && b.getContactPhone().toLowerCase().contains(keyword);
                if (!matchCode && !matchName && !matchPhone) return false;
            }

            if (from != null && !from.isEmpty() && b.getCheckOutDate() != null) {
                if (b.getCheckOutDate().toString().compareTo(from) < 0) return false;
            }
            if (to != null && !to.isEmpty() && b.getCheckInDate() != null) {
                if (b.getCheckInDate().toString().compareTo(to) > 0) return false;
            }

            if (quick != null && !quick.isEmpty()) {
                switch (quick) {
                    case "ARRIVING_TODAY":
                        return b.getStatus() == BookingStatus.CONFIRMED && today.equals(b.getCheckInDate() != null ? b.getCheckInDate().toString() : "");
                    case "IN_HOUSE":
                        return b.getStatus() == BookingStatus.CHECKED_IN;
                    case "DEPARTING_TODAY":
                        return b.getStatus() == BookingStatus.CHECKED_IN && today.equals(b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : "");
                    case "NEEDS_ACTION":
                        return "PENDING".equalsIgnoreCase(b.getCancellationStatus());
                    case "AWAITING_PAYMENT":
                        return isAwaitingPayment(b);
                }
            }

            return true;
        }).collect(Collectors.toList());

        int totalElements = filtered.size();
        int fromIdx = Math.min(page * size, totalElements);
        int toIdx = Math.min(fromIdx + size, totalElements);
        List<BookingSummaryDto> content = filtered.subList(fromIdx, toIdx).stream().map(this::toSummaryDto).collect(Collectors.toList());

        return PageDto.<BookingSummaryDto>builder()
                .content(content)
                .totalElements(totalElements)
                .page(page)
                .size(size)
                .build();
    }

    @Transactional(readOnly = true)
    public BookingStatsDto getBookingStats(Long hotelId) {
        authHelper.requirePermission(PartnerPermission.BOOKING_VIEW);
        List<Booking> all = hotelBookings(hotelId);
        String today = LocalDate.now().toString();

        Map<String, Integer> byStatus = new HashMap<>();
        for (BookingStatus s : BookingStatus.values()) {
            byStatus.put(s.name(), 0);
        }

        int arrivingToday = 0;
        int inHouse = 0;
        int departingToday = 0;
        int pendingCancellations = 0;
        int awaitingPayments = 0;
        int overdueArrivals = 0;

        for (Booking b : all) {
            byStatus.put(b.getStatus().name(), byStatus.getOrDefault(b.getStatus().name(), 0) + 1);

            String inDate = b.getCheckInDate() != null ? b.getCheckInDate().toString() : "";
            String outDate = b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : "";

            if (b.getStatus() == BookingStatus.CONFIRMED && today.equals(inDate)) {
                arrivingToday++;
            }
            if (b.getStatus() == BookingStatus.CHECKED_IN) {
                inHouse++;
                if (today.equals(outDate)) departingToday++;
            }
            if ("PENDING".equalsIgnoreCase(b.getCancellationStatus())) {
                pendingCancellations++;
            }
            if (isAwaitingPayment(b)) {
                awaitingPayments++;
            }
            if (b.getStatus() == BookingStatus.CONFIRMED && inDate.compareTo(today) < 0) {
                overdueArrivals++;
            }
        }

        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(hotelId);
        int totalRooms = roomTypes.stream().mapToInt(RoomType::getTotalRooms).sum();

        return BookingStatsDto.builder()
                .byStatus(byStatus)
                .total(all.size())
                .arrivingToday(arrivingToday)
                .inHouse(inHouse)
                .totalRooms(totalRooms)
                .departingToday(departingToday)
                .pendingCancellations(pendingCancellations)
                .awaitingPayments(awaitingPayments)
                .overdueArrivals(overdueArrivals)
                .resolvedLast7Days(5)
                .build();
    }

    @Transactional(readOnly = true)
    public BookingActionQueueDto getActionQueue(Long hotelId) {
        authHelper.requirePermission(PartnerPermission.BOOKING_VIEW);
        List<Booking> all = hotelBookings(hotelId);
        String today = LocalDate.now().toString();

        List<BookingDto> pending = new ArrayList<>();
        List<BookingDto> awaiting = new ArrayList<>();
        List<BookingDto> overdue = new ArrayList<>();
        List<BookingDto> resolved = new ArrayList<>();

        for (Booking b : all) {
            String inDate = b.getCheckInDate() != null ? b.getCheckInDate().toString() : "";
            if (isAwaitingPayment(b)) {
                awaiting.add(toBookingDto(b));
            }
            if ("PENDING".equalsIgnoreCase(b.getCancellationStatus())) {
                pending.add(toBookingDto(b));
            } else if (b.getStatus() == BookingStatus.CONFIRMED && inDate.compareTo(today) < 0) {
                overdue.add(toBookingDto(b));
            } else if ("APPROVED".equalsIgnoreCase(b.getCancellationStatus()) ||
                       "REJECTED".equalsIgnoreCase(b.getCancellationStatus()) ||
                       b.getStatus() == BookingStatus.NO_SHOW) {
                resolved.add(toBookingDto(b));
            }
        }

        return BookingActionQueueDto.builder()
                .pendingCancellations(pending)
                .awaitingPayments(awaiting)
                .overdueArrivals(overdue)
                .resolved(resolved)
                .build();
    }

    @Transactional(readOnly = true)
    public BookingDto getBooking(Long id) {
        authHelper.requirePermission(PartnerPermission.BOOKING_VIEW);
        Booking b = ownedBooking(id);
        return toBookingDto(b);
    }

    @Transactional
    public BookingDto checkIn(Long id, Long roomId) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CHECKIN_CHECKOUT);
        Booking b = ownedBooking(id);

        if (b.getStatus() != BookingStatus.CONFIRMED) {
            throw new BadRequestException("Chỉ có thể check-in đơn ở trạng thái CONFIRMED.");
        }
        if ("PENDING".equalsIgnoreCase(b.getCancellationStatus())) {
            throw new BadRequestException("Đơn đang có yêu cầu hủy chờ duyệt, hãy xử lý yêu cầu trước.");
        }

        if (roomId == null) {
            throw new BadRequestException("Vui lòng chọn buồng phòng để nhận phòng.");
        }
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room", "id", roomId));
        // Buồng phải thuộc khách sạn của đối tác và đúng hạng phòng của đơn
        authHelper.assertOwnsHotel(room.getRoomType() != null ? room.getRoomType().getHotelId() : null);
        Long bookingRoomTypeId = PartnerAuthHelper.parseNumericId(b.getRoomTypeId());
        if (bookingRoomTypeId != null && room.getRoomType() != null && !bookingRoomTypeId.equals(room.getRoomType().getId())) {
            throw new BadRequestException("Buồng " + room.getRoomNumber() + " không thuộc hạng phòng của đơn.");
        }

        b.setStatus(BookingStatus.CHECKED_IN);
        b.setRoomId(room.getId());
        b.setRoomNumber(room.getRoomNumber());
        b.setCheckedInAt(LocalDateTime.now());

        room.setStatus(RoomStatus.OCCUPIED);
        roomRepository.save(room);

        bookingRepository.save(b);
        recordEvent(b.getId(), "Khách sạn", "Đã nhận phòng buồng " + room.getRoomNumber());
        return toBookingDto(b);
    }

    @Transactional
    public BookingDto checkOut(Long id, BigDecimal collectedAmount) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CHECKIN_CHECKOUT);
        Booking b = ownedBooking(id);

        if (b.getStatus() != BookingStatus.CHECKED_IN) {
            throw new BadRequestException("Chỉ có thể check-out đơn ở trạng thái CHECKED_IN.");
        }

        b.setStatus(BookingStatus.COMPLETED);
        b.setCheckedOutAt(LocalDateTime.now());
        if (collectedAmount != null && collectedAmount.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal paid = b.getPaidAmount() != null ? b.getPaidAmount() : BigDecimal.ZERO;
            b.setPaidAmount(paid.add(collectedAmount));
        }

        if (b.getRoomId() != null) {
            roomRepository.findById(b.getRoomId()).ifPresent(r -> {
                r.setStatus(RoomStatus.CLEANING);
                roomRepository.save(r);
            });
        }

        bookingRepository.save(b);
        recordEvent(b.getId(), "Khách sạn", "Khách đã trả phòng hoàn tất");
        return toBookingDto(b);
    }

    @Transactional
    public BookingDto addSurcharge(Long id, SurchargeDto req) {
        authHelper.requirePermission(PartnerPermission.BOOKING_SURCHARGE);
        Booking b = ownedBooking(id);

        BookingSurcharge s = BookingSurcharge.builder()
                .bookingId(b.getId())
                .type(req.getType())
                .description(req.getDescription())
                .amount(req.getAmount())
                .build();
        surchargeRepository.save(s);

        recordEvent(b.getId(), "Khách sạn", "Thêm phụ phí: " + req.getDescription() + " (" + req.getAmount() + " ₫)");
        return toBookingDto(b);
    }

    @Transactional
    public BookingDto deleteSurcharge(Long id, Long surchargeId) {
        authHelper.requirePermission(PartnerPermission.BOOKING_SURCHARGE);
        Booking b = ownedBooking(id);

        surchargeRepository.deleteById(surchargeId);
        recordEvent(b.getId(), "Khách sạn", "Xóa phụ phí");
        return toBookingDto(b);
    }

    @Transactional
    public BookingDto replySpecialRequest(Long id, String reply) {
        authHelper.requirePermission(PartnerPermission.BOOKING_GUEST_NOTES);
        Booking b = ownedBooking(id);

        b.setRequestReply(reply);
        bookingRepository.save(b);
        recordEvent(b.getId(), "Khách sạn", "Đã phản hồi yêu cầu đặc biệt của khách");
        return toBookingDto(b);
    }

    /** Đơn khách đã thanh toán, đang chờ khách sạn xác nhận đã nhận tiền. */
    static boolean isAwaitingPayment(Booking b) {
        return b.getStatus() == BookingStatus.PENDING_PAYMENT && "AWAITING_CONFIRMATION".equals(b.getPaymentStatus());
    }

    private static void requireAwaitingPayment(Booking b) {
        if (!isAwaitingPayment(b)) {
            throw new BadRequestException("Đơn không ở trạng thái chờ xác nhận thanh toán.");
        }
    }

    /** Số tiền khách đã trả. Đơn chờ xác nhận chưa ghi nhận tiền: tính theo tổng tiền đơn (khách báo đã thanh toán). */
    static BigDecimal amountPaid(Booking b) {
        if (b.getPaidAmount() != null && b.getPaidAmount().signum() > 0) return b.getPaidAmount();
        if ("AWAITING_CONFIRMATION".equals(b.getPaymentStatus()) && b.getTotal() != null) return b.getTotal();
        return BigDecimal.ZERO;
    }

    /** Số tiền hoàn do khách sạn nhập: số nguyên, 0…số khách đã thanh toán. */
    static BigDecimal validateRefund(BigDecimal refund, BigDecimal paid) {
        if (refund == null) throw new BadRequestException("Vui lòng nhập số tiền hoàn cho khách.");
        if (refund.signum() < 0 || refund.stripTrailingZeros().scale() > 0) {
            throw new BadRequestException("Số tiền hoàn phải là số nguyên ≥ 0.");
        }
        if (refund.compareTo(paid) > 0) {
            throw new BadRequestException("Số tiền hoàn không vượt quá số khách đã thanh toán (" + vnd(paid) + ").");
        }
        return refund;
    }

    private static String vnd(BigDecimal amount) {
        return java.text.NumberFormat.getInstance(Locale.forLanguageTag("vi-VN")).format(amount == null ? BigDecimal.ZERO : amount) + " ₫";
    }

    /**
     * Duyệt yêu cầu hủy: khách sạn nhập SỐ TIỀN HOÀN cho khách (0…số đã thanh toán). Phần còn lại khách sạn giữ,
     * lưu thành phí hủy để sổ doanh thu ghi nhận. Chỉ duyệt đơn đang có yêu cầu chờ và chưa nhận phòng.
     */
    @Transactional
    public BookingDto approveCancellation(Long id, BigDecimal refundAmount, String note) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CANCEL_NOSHOW);
        Booking b = ownedBooking(id);

        if (!"PENDING".equalsIgnoreCase(b.getCancellationStatus())) {
            throw new BadRequestException("Đơn không có yêu cầu hủy đang chờ duyệt.");
        }
        if (b.getStatus() != BookingStatus.CONFIRMED && b.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new BadRequestException("Chỉ duyệt hủy cho đơn chưa nhận phòng.");
        }
        BigDecimal paid = amountPaid(b);
        BigDecimal refund = validateRefund(refundAmount, paid);
        BigDecimal penalty = paid.subtract(refund);
        String cleanNote = note != null && !note.isBlank() ? note.trim() : null;

        b.setStatus(BookingStatus.CANCELLED);
        b.setCancellationStatus("APPROVED");
        b.setCancellationPenalty(penalty);
        b.setCancellationRefund(refund);
        b.setCancellationDecidedAt(LocalDateTime.now());
        b.setCancellationNote(cleanNote);
        if (paid.signum() > 0) {
            b.setPaymentStatus(refund.compareTo(paid) == 0 ? "REFUNDED" : refund.signum() > 0 ? "PARTIALLY_REFUNDED" : "PAID");
        }
        bookingInventoryService.release(b);

        bookingRepository.save(b);
        outboxEventService.recordBookingCancelled(
                b.getId(),
                b.getBookingCode(),
                b.getUserId(),
                authHelper.resolveHotelId(b.getHotelId()),
                cleanNote != null ? cleanNote : "Partner approved cancellation"
        );
        recordEvent(b.getId(), "Khách sạn", "Duyệt yêu cầu hủy phòng. Hoàn cho khách: " + vnd(refund)
                + (penalty.signum() > 0 ? " · Giữ lại: " + vnd(penalty) : ""));
        eventPublisher.publishEvent(new BookingDecisionEvent(
                b.getId(), b.getBookingCode(), b.getUserId(), BookingDecisionEvent.Type.CANCELLATION_APPROVED, refund, cleanNote));
        return toBookingDto(b);
    }

    @Transactional
    public BookingDto rejectCancellation(Long id, String note) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CANCEL_NOSHOW);
        Booking b = ownedBooking(id);

        if (!"PENDING".equalsIgnoreCase(b.getCancellationStatus())) {
            throw new BadRequestException("Đơn không có yêu cầu hủy đang chờ duyệt.");
        }
        String text = note == null ? "" : note.trim();
        if (text.length() < 5) throw new BadRequestException("Nhập lý do từ chối (ít nhất 5 ký tự) để gửi cho khách.");
        if (text.length() > 1000) throw new BadRequestException("Lý do tối đa 1.000 ký tự.");

        b.setCancellationStatus("REJECTED");
        b.setCancellationDecidedAt(LocalDateTime.now());
        b.setCancellationNote(text);

        bookingRepository.save(b);
        recordEvent(b.getId(), "Khách sạn", "Từ chối yêu cầu hủy phòng. Lý do: " + text);
        eventPublisher.publishEvent(new BookingDecisionEvent(
                b.getId(), b.getBookingCode(), b.getUserId(), BookingDecisionEvent.Type.CANCELLATION_REJECTED, null, text));
        return toBookingDto(b);
    }

    /**
     * Khách sạn xác nhận đã nhận tiền: đơn chờ xác nhận → CONFIRMED + PAID, chuyển phòng giữ thành đã bán.
     * Xác nhận được cả khi khách chưa tải ảnh giao dịch (khách sạn tự đối chiếu sao kê).
     */
    @Transactional
    public BookingDto confirmPayment(Long id) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CANCEL_NOSHOW);
        Booking b = ownedBooking(id);
        requireAwaitingPayment(b);

        b.setPaymentStatus("PAID");
        b.setPaidAmount(b.getTotal() != null ? b.getTotal() : BigDecimal.ZERO);
        b.setPaymentNote(null);
        b.setStatus(BookingStatus.CONFIRMED);
        b.setHoldUntil(null);
        bookingInventoryService.markSold(b);
        consumeVoucher(b);

        bookingRepository.save(b);
        outboxEventService.recordBookingConfirmed(
                b.getId(),
                b.getBookingCode(),
                b.getUserId(),
                authHelper.resolveHotelId(b.getHotelId()),
                PartnerAuthHelper.parseNumericId(b.getRoomTypeId()),
                b.getTotal()
        );
        recordEvent(b.getId(), "Khách sạn", "Đã xác nhận nhận thanh toán " + vnd(b.getTotal()));
        eventPublisher.publishEvent(new BookingDecisionEvent(
                b.getId(), b.getBookingCode(), b.getUserId(), BookingDecisionEvent.Type.PAYMENT_CONFIRMED, b.getTotal(), null));
        return toBookingDto(b);
    }

    /** Khách sạn chưa nhận được tiền / ảnh không khớp: từ chối kèm lý do, khách tải lại ảnh trong thời gian giữ phòng. */
    @Transactional
    public BookingDto rejectPayment(Long id, String reason) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CANCEL_NOSHOW);
        Booking b = ownedBooking(id);
        requireAwaitingPayment(b);
        String text = reason == null ? "" : reason.trim();
        if (text.length() < 5) throw new BadRequestException("Nhập lý do từ chối (ít nhất 5 ký tự) để gửi cho khách.");
        if (text.length() > 500) throw new BadRequestException("Lý do tối đa 500 ký tự.");

        b.setPaymentStatus("REJECTED");
        b.setPaymentNote(text);
        bookingRepository.save(b);
        recordEvent(b.getId(), "Khách sạn", "Từ chối xác nhận thanh toán. Lý do: " + text);
        eventPublisher.publishEvent(new BookingDecisionEvent(
                b.getId(), b.getBookingCode(), b.getUserId(), BookingDecisionEvent.Type.PAYMENT_REJECTED, null, text));
        return toBookingDto(b);
    }

    private void consumeVoucher(Booking b) {
        Long hotelId = authHelper.resolveHotelId(b.getHotelId());
        if (b.getVoucherCode() == null || hotelId == null) return;
        promotionVoucherRepository.findByHotelIdAndCode(hotelId, b.getVoucherCode()).ifPresent(v -> {
            v.setUsedCount(v.getUsedCount() + 1);
            promotionVoucherRepository.save(v);
        });
    }

    @Transactional
    public BookingDto noShow(Long id, String note) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CANCEL_NOSHOW);
        Booking b = ownedBooking(id);

        b.setStatus(BookingStatus.NO_SHOW);
        b.setNoShowAt(LocalDateTime.now());
        b.setCancellationNote(note);

        bookingRepository.save(b);
        recordEvent(b.getId(), "Khách sạn", "Ghi nhận khách không đến (No-show)");
        return toBookingDto(b);
    }

    @Transactional
    public BookingDto lateArrival(Long id, String expectedArrival) {
        authHelper.requirePermission(PartnerPermission.BOOKING_GUEST_NOTES);
        Booking b = ownedBooking(id);

        b.setExpectedArrival(expectedArrival);
        bookingRepository.save(b);
        recordEvent(b.getId(), "Khách sạn", "Gia hạn giờ khách dự kiến đến: " + expectedArrival);
        return toBookingDto(b);
    }

    private void recordEvent(Long bookingId, String actor, String message) {
        BookingEvent ev = BookingEvent.builder()
                .bookingId(bookingId)
                .actor(actor)
                .message(message)
                .eventTime(LocalDateTime.now())
                .build();
        eventRepository.save(ev);
    }

    private BookingSummaryDto toSummaryDto(Booking b) {
        // Đơn cũ lưu slug / "room-5": quy về id số để frontend so khớp
        Long rtid = PartnerAuthHelper.parseNumericId(b.getRoomTypeId());
        Long hid = authHelper.resolveHotelId(b.getHotelId());

        String inDate = b.getCheckInDate() != null ? b.getCheckInDate().toString() : "";
        String outDate = b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : "";
        String today = LocalDate.now().toString();

        return BookingSummaryDto.builder()
                .id(b.getId())
                .code(b.getBookingCode())
                .hotelId(hid)
                .roomTypeId(rtid)
                .roomTypeName(b.getRoomName() != null ? b.getRoomName() : "Hạng phòng tiêu chuẩn")
                .roomCount(b.getNumberOfRooms() > 0 ? b.getNumberOfRooms() : 1)
                .guestName(b.getGuestName() != null ? b.getGuestName() : b.getContactName())
                .guestPhone(b.getContactPhone() != null ? b.getContactPhone() : "")
                .guestEmail(b.getContactEmail() != null ? b.getContactEmail() : "")
                .memberTier(b.getMemberTier() != null ? b.getMemberTier() : "SILVER")
                .adults(b.getAdults() > 0 ? b.getAdults() : 2)
                .children(b.getChildren())
                .checkIn(inDate)
                .checkOut(outDate)
                .nights(b.getNumberOfNights() > 0 ? b.getNumberOfNights() : 1)
                .channel(b.getChannel() != null ? b.getChannel() : "MEGO_WEB")
                .status(b.getStatus().name())
                .paymentMethod(PartnerLedgerService.paymentMethodCode(b))
                .paymentStatus(b.getPaymentStatus() != null ? b.getPaymentStatus() : "PENDING")
                .totalAmount(b.getTotal() != null ? b.getTotal() : BigDecimal.ZERO)
                .paidAmount(b.getPaidAmount() != null ? b.getPaidAmount() : BigDecimal.ZERO)
                .hasPendingCancellation("PENDING".equalsIgnoreCase(b.getCancellationStatus()))
                .overdueArrival(b.getStatus() == BookingStatus.CONFIRMED && inDate.compareTo(today) < 0)
                .createdAt(b.getCreatedAt() != null ? b.getCreatedAt().toString() : LocalDateTime.now().toString())
                .build();
    }

    private BookingDto toBookingDto(Booking b) {
        BookingSummaryDto summary = toSummaryDto(b);

        List<BookingSurcharge> surcharges = surchargeRepository.findByBookingId(b.getId());
        List<SurchargeDto> surchargeDtos = surcharges.stream().map(s -> SurchargeDto.builder()
                .id(s.getId())
                .type(s.getType())
                .description(s.getDescription())
                .amount(s.getAmount())
                .createdAt(s.getCreatedAt() != null ? s.getCreatedAt().toString() : "")
                .build()
        ).collect(Collectors.toList());

        List<BookingEvent> events = eventRepository.findByBookingIdOrderByEventTimeAsc(b.getId());
        List<BookingEventDto> history = events.stream().map(ev -> BookingEventDto.builder()
                .at(ev.getEventTime() != null ? ev.getEventTime().toString() : "")
                .actor(ev.getActor())
                .message(ev.getMessage())
                .build()
        ).collect(Collectors.toList());

        CancellationDto cancellation = null;
        if (b.getCancellationStatus() != null) {
            cancellation = CancellationDto.builder()
                    .requestedAt(b.getCancellationRequestedAt() != null ? b.getCancellationRequestedAt().toString()
                            : b.getUpdatedAt() != null ? b.getUpdatedAt().toString() : "")
                    .reason(b.getCancellationReason() != null ? b.getCancellationReason() : "")
                    .status(b.getCancellationStatus())
                    .penaltyAmount(b.getCancellationPenalty())
                    .refundAmount(b.getCancellationRefund())
                    .refundStatus(b.getCancellationRefund() != null && b.getCancellationRefund().signum() > 0 ? "PROCESSED" : null)
                    .decidedAt(b.getCancellationDecidedAt() != null ? b.getCancellationDecidedAt().toString() : null)
                    .note(b.getCancellationNote())
                    .build();
        }

        return BookingDto.builder()
                .id(summary.getId())
                .code(summary.getCode())
                .hotelId(summary.getHotelId())
                .roomTypeId(summary.getRoomTypeId())
                .roomTypeName(summary.getRoomTypeName())
                .roomCount(summary.getRoomCount())
                .guestName(summary.getGuestName())
                .guestPhone(summary.getGuestPhone())
                .guestEmail(summary.getGuestEmail())
                .memberTier(summary.getMemberTier())
                .adults(summary.getAdults())
                .children(summary.getChildren())
                .checkIn(summary.getCheckIn())
                .checkOut(summary.getCheckOut())
                .nights(summary.getNights())
                .channel(summary.getChannel())
                .status(summary.getStatus())
                .paymentMethod(summary.getPaymentMethod())
                .paymentStatus(summary.getPaymentStatus())
                .totalAmount(summary.getTotalAmount())
                .paidAmount(summary.getPaidAmount())
                .hasPendingCancellation(summary.isHasPendingCancellation())
                .overdueArrival(summary.isOverdueArrival())
                .createdAt(summary.getCreatedAt())
                .roomId(b.getRoomId())
                .roomNumber(b.getRoomNumber())
                .roomAmount(summary.getTotalAmount())
                .discountAmount(b.getDiscount() != null ? b.getDiscount() : BigDecimal.ZERO)
                .voucherCode(b.getVoucherCode())
                .specialRequest(b.getSpecialRequest())
                .requestTags(List.of())
                .requestReply(b.getRequestReply())
                .surcharges(surchargeDtos)
                .cancellation(cancellation)
                .checkedInAt(b.getCheckedInAt() != null ? b.getCheckedInAt().toString() : null)
                .checkedOutAt(b.getCheckedOutAt() != null ? b.getCheckedOutAt().toString() : null)
                .noShowAt(b.getNoShowAt() != null ? b.getNoShowAt().toString() : null)
                .expectedArrival(b.getExpectedArrival())
                .history(history)
                .paymentProofUrl(b.getPaymentProofUrl())
                .paymentProofAt(b.getPaymentProofAt() != null ? b.getPaymentProofAt().toString() : null)
                .paymentNote(b.getPaymentNote())
                .build();
    }
}

