package com.mego.backend.payment.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.BookingInventoryService;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.customer.internal.entity.CustomerVoucher;
import com.mego.backend.customer.internal.entity.PointHistory;
import com.mego.backend.customer.internal.repository.CustomerVoucherRepository;
import com.mego.backend.customer.internal.repository.PointHistoryRepository;
import com.mego.backend.customer.internal.service.RedisBookingHoldService;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.entity.HotelPolicy;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.InventoryReservationService;
import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.domain.PaymentReportStatus;
import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.payment.internal.dto.*;
import com.mego.backend.payment.internal.entity.PaymentReport;
import com.mego.backend.payment.internal.entity.PaymentRequest;
import com.mego.backend.payment.internal.repository.PaymentReportRepository;
import com.mego.backend.payment.internal.repository.PaymentRequestRepository;
import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.service.BookingPricingCalculator;
import com.mego.backend.shared.exception.ConflictException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import com.mego.backend.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookingPaymentFlowService {

    private static final Set<String> RECEIPT_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webp");
    private static final long MAX_RECEIPT_BYTES = 2L * 1024L * 1024L;

    private final BookingRepository bookingRepository;
    private final HotelRepository hotelRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomInventoryRepository roomInventoryRepository;
    private final PaymentRequestRepository paymentRequestRepository;
    private final PaymentReportRepository paymentReportRepository;
    private final PromotionVoucherRepository voucherRepository;
    private final CustomerVoucherRepository customerVoucherRepository;
    private final PointHistoryRepository pointHistoryRepository;
    private final UserRepository userRepository;
    private final InventoryReservationService inventoryReservationService;
    private final BookingInventoryService bookingInventoryService;
    private final PaymentAccountService paymentAccountService;
    private final UnifiedNotificationService notificationService;
    private final FileStorageService fileStorageService;
    private final PlatformPaymentService platformPaymentService;
    private final com.mego.backend.customer.internal.service.RedisBookingHoldService redisBookingHoldService;
    private final BookingPricingCalculator bookingPricingCalculator;

    @Value("${mego.payment.hold-minutes:10}")
    private int holdMinutes;

    @Value("${mego.payment.partner-response-minutes:10}")
    private int partnerResponseMinutes;

    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            throw new AuthenticationCredentialsNotFoundException("Vui lòng đăng nhập để tiếp tục.");
        }
        if (auth.getDetails() instanceof Long userId) {
            Optional<User> byId = userRepository.findById(userId);
            if (byId.isPresent()) return byId.get();
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Tài khoản không tồn tại."));
    }

    @Transactional
    public BookingFlowDto createBankTransferBooking(CreateBankTransferBookingRequest req) {
        User user = getCurrentUser();
        validateDates(req.getCheckIn(), req.getCheckOut());

        Hotel hotel = resolveHotel(req.getHotelId());
        if (!hotel.isActive() || hotel.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new BadRequestException("Khách sạn hiện không hoạt động.");
        }

        // Khách thanh toán vào tài khoản của nền tảng MeGo (MeGo giữ tiền), không chuyển thẳng cho khách sạn.
        Long roomTypeId = resolveRoomTypeId(req.getRoomTypeId());
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phòng."));
        if (!roomType.isActive() || !roomType.getHotelId().equals(hotel.getId())) {
            throw new BadRequestException("Loại phòng không khả dụng tại khách sạn này.");
        }

        if (req.getAdults() > roomType.getMaxAdults() * req.getRooms()) {
            throw new BadRequestException("Số người lớn vượt quá sức chứa của " + req.getRooms() + " phòng.");
        }
        if (req.getChildren() > roomType.getMaxChildren() * req.getRooms()) {
            throw new BadRequestException("Số trẻ em vượt quá sức chứa của " + req.getRooms() + " phòng.");
        }

        String bookerCccd = req.getBookerCitizenId() != null ? req.getBookerCitizenId().trim() : "";
        String guestCccd = req.getGuestCitizenId() != null ? req.getGuestCitizenId().trim() : "";
        boolean isThirdParty = req.isBookingForOther()
                || (req.getBookerName() != null && req.getGuestName() != null
                        && !req.getBookerName().trim().equalsIgnoreCase(req.getGuestName().trim()))
                || (req.getBookerPhone() != null && req.getGuestPhone() != null
                        && !req.getBookerPhone().trim().equals(req.getGuestPhone().trim()));
        if (isThirdParty && !bookerCccd.isEmpty() && bookerCccd.equals(guestCccd)) {
            throw new BadRequestException("Số CCCD của khách được đặt hộ không được trùng với số CCCD của người đặt.");
        }

        List<String> hotelIds = hotel.getSlug() != null && !hotel.getSlug().isBlank()
                ? List.of(String.valueOf(hotel.getId()), hotel.getSlug())
                : List.of(String.valueOf(hotel.getId()));
        List<String> roomTypeIds = List.of(String.valueOf(roomType.getId()), "room-" + roomType.getId());
        List<BookingStatus> activeStatuses = List.of(
                BookingStatus.PENDING_PAYMENT,
                BookingStatus.AWAITING_PARTNER_CONFIRM,
                BookingStatus.CONFIRMED,
                BookingStatus.CHECKED_IN,
                BookingStatus.PAYMENT_DISPUTED
        );
        if (!req.isConfirmDuplicateBooking() && bookingRepository.existsOverlappingActiveBooking(
                user.getId(), hotelIds, roomTypeIds, activeStatuses, req.getCheckIn(), req.getCheckOut())) {
            throw new BadRequestException(
                    "Bạn đã có đơn đặt phòng " + roomType.getName() + " tại " + hotel.getName()
                            + " trong khoảng thời gian từ " + req.getCheckIn() + " đến " + req.getCheckOut()
                            + ". Bạn có muốn tiếp tục đặt thêm đơn này không?");
        }

        int nights = (int) ChronoUnit.DAYS.between(req.getCheckIn(), req.getCheckOut());
        long roomPrice = calculateRoomPrice(roomType, req.getCheckIn(), req.getCheckOut(), req.getRooms());

        List<RoomType> extraRoomTypes = new ArrayList<>();
        List<Integer> extraRoomCounts = new ArrayList<>();
        int totalRooms = req.getRooms();
        int totalAdults = req.getAdults();
        if (req.getExtraRooms() != null && !req.getExtraRooms().isEmpty()) {
            for (CreateBankTransferBookingRequest.ExtraRoomItem extra : req.getExtraRooms()) {
                int extraQty = Math.max(1, extra.getRooms());
                int extraAdults = Math.max(1, extra.getAdults());
                Long extraRtId = resolveRoomTypeId(extra.getRoomTypeId());
                RoomType extraRt = roomTypeRepository.findById(extraRtId)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phòng bổ sung."));
                if (!extraRt.isActive() || !extraRt.getHotelId().equals(hotel.getId())) {
                    throw new BadRequestException("Loại phòng bổ sung không khả dụng tại khách sạn này.");
                }
                if (extraAdults > extraRt.getMaxAdults() * extraQty) {
                    throw new BadRequestException("Số người lớn vượt quá sức chứa của phòng " + extraRt.getName() + ".");
                }
                roomPrice += calculateRoomPrice(extraRt, req.getCheckIn(), req.getCheckOut(), extraQty);
                extraRoomTypes.add(extraRt);
                extraRoomCounts.add(extraQty);
                totalRooms += extraQty;
                totalAdults += extraAdults;
            }
        }

        long discountAmount = 0L;
        String appliedPromoCode = null;

        if (req.getPromoCode() != null && !req.getPromoCode().isBlank()) {
            String rawCode = req.getPromoCode().trim().toUpperCase(Locale.ROOT);
            Optional<CustomerVoucher> personalOpt = customerVoucherRepository.findByUserIdAndCode(user.getId(), rawCode);
            if (personalOpt.isPresent()) {
                CustomerVoucher personal = personalOpt.get();
                validatePersonalVoucher(personal, roomPrice);
                discountAmount = Math.min(personal.getDiscount().longValue(), roomPrice);
                appliedPromoCode = personal.getCode();
                personal.setStatus("USED");
                customerVoucherRepository.save(personal);
            } else {
                PromotionVoucher voucher = resolveAndValidateVoucher(
                        rawCode, hotel.getId(), roomType.getId(), nights, roomPrice);
                discountAmount = calculateVoucherDiscount(voucher, roomPrice);
                appliedPromoCode = voucher.getCode();
                voucher.setUsedCount(voucher.getUsedCount() + 1);
                voucherRepository.save(voucher);
            }
        }

        long pointsDiscount = 0L;
        int pointsUsed = 0;
        if (req.isUseMeGoPoints()) {
            if (user.getLoyaltyPoints() < 500) {
                throw new BadRequestException("Bạn cần tối thiểu 500 điểm MeGo Club để quy đổi.");
            }
            user.setLoyaltyPoints(user.getLoyaltyPoints() - 500);
            userRepository.save(user);
            pointsDiscount = 50000L;
            pointsUsed = 500;
        }

        BookingPricingCalculator.PricingBreakdown breakdown = bookingPricingCalculator.calculate(
                BigDecimal.valueOf(roomPrice),
                BigDecimal.valueOf(discountAmount),
                BigDecimal.valueOf(pointsDiscount)
        );
        if (req.getTotal() != null && req.getTotal().longValue() != breakdown.tongThanhToan().longValue()) {
            throw new BadRequestException(
                    "Giá phòng hoặc ưu đãi vừa thay đổi (tổng mới: "
                            + String.format("%,d", breakdown.tongThanhToan().longValue()).replace(',', '.')
                            + "đ). Vui lòng kiểm tra và xác nhận lại đơn đặt phòng.");
        }
        long taxAmount = breakdown.thueVAT().longValue();
        long totalDiscount = breakdown.tienGiam().longValue();
        long totalAmount = breakdown.tongThanhToan().longValue();

        inventoryReservationService.hold(roomType.getId(), req.getCheckIn(), req.getCheckOut(), req.getRooms());
        redisBookingHoldService.releaseTemporaryHold(user.getId(), roomType.getId(), req.getCheckIn(), req.getCheckOut());
        for (int i = 0; i < extraRoomTypes.size(); i++) {
            RoomType extraRt = extraRoomTypes.get(i);
            int extraQty = extraRoomCounts.get(i);
            inventoryReservationService.hold(extraRt.getId(), req.getCheckIn(), req.getCheckOut(), extraQty);
            redisBookingHoldService.releaseTemporaryHold(user.getId(), extraRt.getId(), req.getCheckIn(), req.getCheckOut());
        }

        String encodedRoomTypeId;
        String combinedRoomName;
        if (extraRoomTypes.isEmpty()) {
            encodedRoomTypeId = String.valueOf(roomType.getId());
            combinedRoomName = roomType.getName();
        } else {
            StringBuilder idSb = new StringBuilder(roomType.getId() + ":" + req.getRooms());
            StringBuilder nameSb = new StringBuilder(roomType.getName() + " × " + req.getRooms());
            for (int i = 0; i < extraRoomTypes.size(); i++) {
                idSb.append(",").append(extraRoomTypes.get(i).getId()).append(":").append(extraRoomCounts.get(i));
                nameSb.append(", ").append(extraRoomTypes.get(i).getName()).append(" × ").append(extraRoomCounts.get(i));
            }
            encodedRoomTypeId = idSb.toString();
            combinedRoomName = nameSb.toString();
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime holdExpiresAt = now.plusMinutes(holdMinutes);

        String hotelImageUrl = (hotel.getImages() != null && !hotel.getImages().isEmpty())
                ? hotel.getImages().get(0).getUrl()
                : null;
        HotelPolicy policy = hotel.getPolicy();
        String policyText = (policy != null && policy.isRefundable())
                ? "Miễn phí hủy trước " + policy.getFreeCancelBeforeHours() + " giờ; hoàn theo chính sách khách sạn."
                : "Miễn phí hủy trước 3 ngày; hoàn 50% từ 1-3 ngày; không hoàn trong vòng 24 giờ.";

        Booking booking = Booking.builder()
                .bookingCode(generateUniqueBookingCode())
                .userId(user.getId())
                .hotelId(String.valueOf(hotel.getId()))
                .hotelName(hotel.getName())
                .hotelAddress(hotel.getAddress())
                .hotelImageUrl(hotelImageUrl)
                .roomTypeId(encodedRoomTypeId)
                .roomName(combinedRoomName)
                .status(BookingStatus.PENDING_PAYMENT)
                .paymentStatus("UNPAID")
                .paymentMethod("BANK_TRANSFER")
                .checkInDate(req.getCheckIn())
                .checkOutDate(req.getCheckOut())
                .numberOfNights(nights)
                .numberOfRooms(totalRooms)
                .numberOfGuests(totalAdults + req.getChildren())
                .adults(totalAdults)
                .children(req.getChildren())
                .contactName(req.getBookerName() != null && !req.getBookerName().isBlank()
                        ? req.getBookerName().trim()
                        : (user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : req.getGuestName().trim()))
                .contactPhone(req.getBookerPhone() != null && !req.getBookerPhone().isBlank()
                        ? req.getBookerPhone().trim()
                        : req.getGuestPhone().trim())
                .contactEmail(req.getGuestEmail() != null ? req.getGuestEmail().trim() : user.getEmail())
                .contactCitizenId(req.getBookerCitizenId() != null && !req.getBookerCitizenId().isBlank()
                        ? req.getBookerCitizenId().trim()
                        : null)
                .guestName(req.getGuestName().trim())
                .guestPhone(req.getGuestPhone().trim())
                .guestCitizenId(req.getGuestCitizenId() != null && !req.getGuestCitizenId().isBlank()
                        ? req.getGuestCitizenId().trim()
                        : null)
                .specialRequest(req.getSpecialRequest())
                .expectedArrival(req.getExpectedArrival())
                .voucherCode(appliedPromoCode)
                .pricePerNight(BigDecimal.valueOf(roomPrice / Math.max(1, (long) nights * totalRooms)))
                .subtotal(breakdown.giaPhong())
                .discountedSubtotal(breakdown.giaSauGiam())
                .serviceFee(breakdown.phiDichVu())
                .serviceFeeRate(breakdown.serviceFeeRate())
                .taxes(breakdown.thueVAT())
                .taxRate(breakdown.taxRate())
                .discount(breakdown.tienGiam())
                .pointsUsed(pointsUsed)
                .total(breakdown.tongThanhToan())
                .cancellationPolicy(policyText)
                .holdUntil(holdExpiresAt)
                .holdExpiresAt(holdExpiresAt)
                .inventoryState("HELD")
                .bankCode(platformPaymentService.bankCode())
                .bankName(platformPaymentService.bankName())
                .accountNo(platformPaymentService.accountNo())
                .accountName(platformPaymentService.accountName())
                .qrImageUrl(null)
                .build();

        Booking saved = bookingRepository.save(booking);
        redisBookingHoldService.releaseTemporaryHold(
                user.getId(), roomType.getId(), req.getCheckIn(), req.getCheckOut());
        if (pointsUsed > 0) {
            pointHistoryRepository.save(PointHistory.builder()
                    .userId(user.getId())
                    .points(-pointsUsed)
                    .reason("Dùng điểm giảm giá đơn phòng " + hotel.getName())
                    .bookingCode(saved.getBookingCode())
                    .build());
        }
        return toFlowDto(saved);
    }

    @Transactional(readOnly = true)
    public PaymentInfoDto getPaymentInfo(Long bookingId) {
        User user = getCurrentUser();
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        long amount = booking.getTotal() != null ? booking.getTotal().longValue() : 0L;
        String qrUrl = paymentAccountService.buildQrUrl(
                booking.getQrImageUrl(),
                booking.getBankCode(),
                booking.getAccountNo(),
                booking.getAccountName(),
                amount,
                booking.getBookingCode()
        );

        return PaymentInfoDto.builder()
                .bookingId(booking.getId())
                .bookingCode(booking.getBookingCode())
                .status(booking.getStatus().name())
                .paymentStatus(booking.getPaymentStatus())
                .amount(amount)
                .transferContent(booking.getBookingCode())
                .holdExpiresAt(booking.getHoldExpiresAt() != null ? booking.getHoldExpiresAt() : booking.getHoldUntil())
                .bankCode(booking.getBankCode())
                .bankName(booking.getBankName())
                .accountNo(booking.getAccountNo())
                .accountName(booking.getAccountName())
                .qrImageUrl(booking.getQrImageUrl())
                .qrUrl(qrUrl)
                .build();
    }

    @Transactional(readOnly = true)
    public PaymentStateDto getPaymentState(Long bookingId) {
        User user = getCurrentUser();
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        List<PaymentReport> openReports = paymentReportRepository.findByBookingIdAndStatusIn(
                booking.getId(), List.of(PaymentReportStatus.OPEN, PaymentReportStatus.IN_PROGRESS));
        boolean hasOpenReport = !openReports.isEmpty();
        Long latestReportId = openReports.isEmpty()
                ? paymentReportRepository.findByBookingIdOrderByCreatedAtDesc(booking.getId()).stream()
                        .findFirst().map(PaymentReport::getId).orElse(null)
                : openReports.get(0).getId();

        LocalDateTime now = LocalDateTime.now();
        boolean canReport = booking.getStatus() == BookingStatus.AWAITING_PARTNER_CONFIRM
                && booking.getPartnerRespondBy() != null
                && now.isAfter(booking.getPartnerRespondBy())
                && !hasOpenReport;

        return PaymentStateDto.builder()
                .bookingId(booking.getId())
                .bookingCode(booking.getBookingCode())
                .status(booking.getStatus().name())
                .paymentStatus(booking.getPaymentStatus())
                .holdExpiresAt(booking.getHoldExpiresAt() != null ? booking.getHoldExpiresAt() : booking.getHoldUntil())
                .claimedAt(booking.getClaimedAt())
                .partnerRespondBy(booking.getPartnerRespondBy())
                .confirmedAt(booking.getConfirmedAt())
                .rejectedReason(booking.getRejectedReason())
                .cancelReason(booking.getCancelReason() != null ? booking.getCancelReason() : booking.getCancellationReason())
                .canReport(canReport)
                .hasOpenReport(hasOpenReport)
                .latestReportId(latestReportId)
                .build();
    }

    /**
     * Khách báo đã chuyển tiền cho MeGo. MeGo là bên nhận tiền nên đơn được xác nhận ngay (giả lập đối soát ngân hàng),
     * khách sạn không phải xác nhận. Gọi lặp an toàn.
     */
    @Transactional
    public PaymentStateDto claimTransfer(Long bookingId) {
        User user = getCurrentUser();
        Booking booking = bookingRepository.findByIdAndUserIdForUpdate(bookingId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        if (booking.getStatus() == BookingStatus.CONFIRMED && "PAID".equals(booking.getPaymentStatus())) {
            return getPaymentState(bookingId);
        }

        boolean legacyAwaiting = booking.getStatus() == BookingStatus.AWAITING_PARTNER_CONFIRM;
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT && !legacyAwaiting) {
            throw new ConflictException("Trạng thái đơn đã thay đổi, không thể báo đã chuyển tiền.", booking.getStatus().name());
        }

        LocalDateTime holdExp = booking.getHoldExpiresAt() != null ? booking.getHoldExpiresAt() : booking.getHoldUntil();
        if (!legacyAwaiting && holdExp != null && LocalDateTime.now().isAfter(holdExp)) {
            throw new ConflictException("Đơn đặt phòng đã hết hạn giữ chỗ.", booking.getStatus().name());
        }

        platformPaymentService.confirmReceived(booking);
        expirePendingRequests(booking.getId());
        return getPaymentState(bookingId);
    }

    @Transactional
    public PaymentReportDto submitPaymentReport(Long bookingId, String description, MultipartFile receipt) {
        User user = getCurrentUser();
        if (description == null || description.isBlank()) {
            throw new BadRequestException("Vui lòng nhập mô tả khiếu nại.");
        }

        Booking booking = bookingRepository.findByIdAndUserIdForUpdate(bookingId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        if (booking.getStatus() != BookingStatus.AWAITING_PARTNER_CONFIRM) {
            throw new ConflictException("Chỉ có thể gửi khiếu nại khi đơn đang chờ đối tác xác nhận.", booking.getStatus().name());
        }

        LocalDateTime now = LocalDateTime.now();
        if (booking.getPartnerRespondBy() == null || !now.isAfter(booking.getPartnerRespondBy())) {
            throw new BadRequestException("Chưa quá thời hạn phản hồi của khách sạn (" + partnerResponseMinutes + " phút).");
        }

        boolean hasOpen = paymentReportRepository.existsByBookingIdAndStatusIn(
                booking.getId(), List.of(PaymentReportStatus.OPEN, PaymentReportStatus.IN_PROGRESS));
        if (hasOpen) {
            throw new ConflictException("Đơn này đã có khiếu nại đang được xử lý.", booking.getStatus().name());
        }

        String evidenceUrl = null;
        if (receipt != null && !receipt.isEmpty()) {
            evidenceUrl = fileStorageService.store(receipt, "receipts", RECEIPT_EXTENSIONS, MAX_RECEIPT_BYTES).getUrl();
        }

        Long hotelIdLong = parseHotelId(booking.getHotelId());
        PaymentReport report = paymentReportRepository.save(PaymentReport.builder()
                .bookingId(booking.getId())
                .hotelId(hotelIdLong != null ? hotelIdLong : 0L)
                .customerId(user.getId())
                .description(description.trim())
                .evidenceUrl(evidenceUrl)
                .status(PaymentReportStatus.OPEN)
                .build());

        booking.setStatus(BookingStatus.PAYMENT_DISPUTED);
        bookingRepository.save(booking);

        notificationService.notifyAllAdmins(
                "PAYMENT_REPORT_CREATED",
                "Khiếu nại thanh toán mới",
                "Khách hàng báo đã chuyển khoản cho đơn " + booking.getBookingCode() + " nhưng đối tác chưa phản hồi.",
                booking.getId()
        );
        if (hotelIdLong != null) {
            notificationService.notifyPartnerByHotelId(
                    hotelIdLong,
                    "PAYMENT_REPORT_CREATED",
                    "Đơn đặt phòng bị khiếu nại",
                    "Đơn " + booking.getBookingCode() + " đã bị khách hàng gửi khiếu nại lên quản trị viên do quá hạn phản hồi.",
                    booking.getId()
            );
        }

        return PaymentReportDto.builder()
                .id(report.getId())
                .bookingId(booking.getId())
                .bookingCode(booking.getBookingCode())
                .hotelId(report.getHotelId())
                .hotelName(booking.getHotelName())
                .customerId(user.getId())
                .customerName(user.getFullName())
                .customerEmail(user.getEmail())
                .customerPhone(user.getPhone())
                .bookingStatus(booking.getStatus().name())
                .paymentStatus(booking.getPaymentStatus())
                .amount(booking.getTotal() != null ? booking.getTotal().longValue() : 0L)
                .description(report.getDescription())
                .evidenceUrl(report.getEvidenceUrl())
                .status(report.getStatus().name())
                .createdAt(report.getCreatedAt())
                .notes(List.of())
                .build();
    }

    @Transactional
    public BookingFlowDto cancelBooking(Long bookingId, String reason) {
        User user = getCurrentUser();
        Booking booking = bookingRepository.findByIdAndUserIdForUpdate(bookingId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));

        String cleanReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Khách hàng yêu cầu hủy";
        Long hotelIdLong = parseHotelId(booking.getHotelId());

        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT || booking.getStatus() == BookingStatus.AWAITING_PARTNER_CONFIRM) {
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setCancelReason(cleanReason);
            booking.setCancellationReason(cleanReason);
            bookingInventoryService.release(booking);
            restorePromoAndPointsOnCancel(booking, user);
            bookingRepository.save(booking);
            expirePendingRequests(booking.getId());
            return toFlowDto(booking);
        }

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            // Đơn đã thanh toán qua MeGo: khách sạn quyết định số tiền hoàn, MeGo hoàn từ khoản đang giữ.
            if ("PENDING".equals(booking.getCancellationStatus())) {
                throw new ConflictException("Yêu cầu hủy đã được gửi, đang chờ khách sạn xử lý.", booking.getStatus().name());
            }
            booking.setCancellationStatus("PENDING");
            booking.setCancellationReason(cleanReason);
            booking.setCancellationRequestedAt(LocalDateTime.now());
            bookingRepository.save(booking);

            notificationService.notify(
                    NotificationRole.CUSTOMER,
                    booking.getUserId(),
                    "CANCELLATION_REQUESTED",
                    "Đã gửi yêu cầu hủy phòng",
                    "Yêu cầu hủy đơn " + booking.getBookingCode() + " đang chờ khách sạn xác nhận số tiền hoàn.",
                    booking.getId()
            );
            if (hotelIdLong != null) {
                notificationService.notifyPartnerByHotelId(
                        hotelIdLong,
                        "CANCELLATION_REQUESTED",
                        "Khách yêu cầu hủy đơn",
                        "Đơn " + booking.getBookingCode() + " có yêu cầu hủy. Lý do: " + cleanReason
                                + ". Vui lòng nhập số tiền hoàn cho khách, MeGo sẽ hoàn từ khoản đang giữ.",
                        booking.getId()
                );
            }
            return toFlowDto(booking);
        }

        throw new ConflictException("Không thể hủy đơn ở trạng thái " + booking.getStatus().name() + ".", booking.getStatus().name());
    }

    @Transactional(readOnly = true)
    public PromoValidateResponse validatePromo(PromoValidateRequest req) {
        validateDates(req.getCheckIn(), req.getCheckOut());
        int nights = (int) ChronoUnit.DAYS.between(req.getCheckIn(), req.getCheckOut());

        Hotel hotel = resolveHotel(req.getHotelId());
        Long roomTypeId = req.getRoomTypeId() != null && !req.getRoomTypeId().isBlank()
                ? resolveRoomTypeId(req.getRoomTypeId())
                : null;

        long originalAmount = 0L;
        if (roomTypeId != null) {
            RoomType rt = roomTypeRepository.findById(roomTypeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phòng."));
            originalAmount = calculateRoomPrice(rt, req.getCheckIn(), req.getCheckOut(), req.getRooms());
        }

        try {
            String rawCode = req.getCode().trim().toUpperCase(Locale.ROOT);
            User currentUser = null;
            try {
                currentUser = getCurrentUser();
            } catch (Exception ignored) {
            }
            if (currentUser != null) {
                Optional<CustomerVoucher> personalOpt = customerVoucherRepository.findByUserIdAndCode(currentUser.getId(), rawCode);
                if (personalOpt.isPresent()) {
                    CustomerVoucher personal = personalOpt.get();
                    validatePersonalVoucher(personal, originalAmount);
                    long discount = originalAmount > 0 ? Math.min(personal.getDiscount().longValue(), originalAmount) : 0L;
                    return PromoValidateResponse.builder()
                            .valid(true)
                            .code(personal.getCode())
                            .name(personal.getName())
                            .originalAmount(originalAmount)
                            .discountAmount(discount)
                            .finalAmount(Math.max(0L, originalAmount - discount))
                            .message("Áp dụng mã khuyến mãi thành công.")
                            .build();
                }
            }
            PromotionVoucher voucher = resolveAndValidateVoucher(
                    rawCode, hotel.getId(), roomTypeId, nights, originalAmount);
            long discount = originalAmount > 0 ? calculateVoucherDiscount(voucher, originalAmount) : 0L;
            return PromoValidateResponse.builder()
                    .valid(true)
                    .code(voucher.getCode())
                    .name(voucher.getName())
                    .originalAmount(originalAmount)
                    .discountAmount(discount)
                    .finalAmount(Math.max(0L, originalAmount - discount))
                    .message("Áp dụng mã khuyến mãi thành công.")
                    .build();
        } catch (BadRequestException e) {
            return PromoValidateResponse.builder()
                    .valid(false)
                    .code(req.getCode().trim())
                    .originalAmount(originalAmount)
                    .discountAmount(0L)
                    .finalAmount(originalAmount)
                    .message(e.getMessage())
                    .build();
        }
    }

    private static void validatePersonalVoucher(CustomerVoucher personal, long roomPrice) {
        if (!"ACTIVE".equalsIgnoreCase(personal.getStatus())) {
            throw new BadRequestException("Mã ưu đãi này đã được sử dụng hoặc không còn hiệu lực.");
        }
        if (personal.getExpiresAt() != null && personal.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Mã ưu đãi này đã hết hạn.");
        }
        long discountVal = personal.getDiscount() != null ? personal.getDiscount().longValue() : 0L;
        long minOrder = discountVal >= 300_000 ? 3_500_000L : discountVal >= 150_000 ? 2_000_000L : discountVal >= 50_000 ? 1_000_000L : 0L;
        if (roomPrice > 0 && roomPrice < minOrder) {
            throw new BadRequestException("Mã ưu đãi này áp dụng cho đơn từ " + String.format("%,d", minOrder).replace(',', '.') + "₫.");
        }
    }

    private void restorePromoAndPointsOnCancel(Booking booking, User user) {
        if (booking.getVoucherCode() != null && !booking.getVoucherCode().isBlank()) {
            String code = booking.getVoucherCode().trim().toUpperCase(Locale.ROOT);
            Optional<CustomerVoucher> personalOpt = customerVoucherRepository.findByUserIdAndCode(user.getId(), code);
            if (personalOpt.isPresent()) {
                CustomerVoucher personal = personalOpt.get();
                if ("USED".equalsIgnoreCase(personal.getStatus())) {
                    personal.setStatus("ACTIVE");
                    customerVoucherRepository.save(personal);
                }
            } else {
                Long hotelId = parseHotelId(booking.getHotelId());
                voucherRepository.findByCodeIgnoreCase(code).stream()
                        .filter(v -> v.getScope() == VoucherScope.PLATFORM
                                || (hotelId != null && hotelId.equals(v.getHotelId())))
                        .findFirst()
                        .ifPresent(v -> {
                            if (v.getUsedCount() > 0) {
                                v.setUsedCount(v.getUsedCount() - 1);
                                voucherRepository.save(v);
                            }
                        });
            }
        }
        Integer pointsUsed = booking.getPointsUsed();
        if (pointsUsed != null && pointsUsed > 0) {
            user.setLoyaltyPoints(user.getLoyaltyPoints() + pointsUsed);
            userRepository.save(user);
            pointHistoryRepository.save(PointHistory.builder()
                    .userId(user.getId())
                    .points(pointsUsed)
                    .reason("Hoàn điểm do hủy đơn " + booking.getBookingCode())
                    .bookingCode(booking.getBookingCode())
                    .build());
            booking.setPointsUsed(0);
        }
    }

    private void expirePendingRequests(Long bookingId) {
        List<PaymentRequest> pending = paymentRequestRepository.findByBookingIdAndStatusIn(
                bookingId, List.of(PaymentRequestStatus.PENDING));
        for (PaymentRequest req : pending) {
            req.setStatus(PaymentRequestStatus.EXPIRED);
            req.setRespondedAt(LocalDateTime.now());
            paymentRequestRepository.save(req);
        }
    }

    private static void validateDates(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null || checkOut == null || !checkIn.isBefore(checkOut)) {
            throw new BadRequestException("Ngày trả phòng phải sau ngày nhận phòng.");
        }
        if (checkIn.isBefore(LocalDate.now())) {
            throw new BadRequestException("Ngày nhận phòng không được ở trong quá khứ.");
        }
    }

    private long calculateRoomPrice(RoomType roomType, LocalDate checkIn, LocalDate checkOut, int rooms) {
        Map<LocalDate, RoomInventory> invMap = new HashMap<>();
        List<RoomInventory> invs = roomInventoryRepository.findByRoomTypeIdAndDateBetween(
                roomType.getId(), checkIn, checkOut);
        for (RoomInventory inv : invs) {
            invMap.put(inv.getDate(), inv);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate d = checkIn; d.isBefore(checkOut); d = d.plusDays(1)) {
            RoomInventory inv = invMap.get(d);
            BigDecimal nightPrice = (inv != null && inv.getPrice() != null)
                    ? inv.getPrice()
                    : roomType.getBasePrice();
            total = total.add(nightPrice);
        }
        return total.multiply(BigDecimal.valueOf(rooms))
                .setScale(0, RoundingMode.HALF_UP)
                .longValue();
    }

    private PromotionVoucher resolveAndValidateVoucher(String code, Long hotelId, Long roomTypeId, int nights, long orderAmount) {
        List<PromotionVoucher> candidates = voucherRepository.findByCodeIgnoreCase(code);
        PromotionVoucher voucher = candidates.stream()
                .filter(v -> v.getScope() == VoucherScope.PLATFORM || (v.getHotelId() != null && v.getHotelId().equals(hotelId)))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Mã khuyến mãi không tồn tại hoặc không áp dụng cho khách sạn này."));

        if (!voucher.isActive()) {
            throw new BadRequestException("Mã khuyến mãi đã ngừng hoạt động.");
        }
        LocalDate today = LocalDate.now();
        if (today.isBefore(voucher.getStartDate()) || today.isAfter(voucher.getEndDate())) {
            throw new BadRequestException("Mã khuyến mãi đã hết hạn hoặc chưa đến thời gian áp dụng.");
        }
        if (voucher.getUsageLimit() != null && voucher.getUsedCount() >= voucher.getUsageLimit()) {
            throw new BadRequestException("Mã khuyến mãi đã hết lượt sử dụng.");
        }
        if (nights < voucher.getMinNights()) {
            throw new BadRequestException("Mã khuyến mãi yêu cầu tối thiểu " + voucher.getMinNights() + " đêm.");
        }
        if (voucher.getMinOrderAmount() != null && orderAmount > 0
                && BigDecimal.valueOf(orderAmount).compareTo(voucher.getMinOrderAmount()) < 0) {
            throw new BadRequestException("Đơn hàng chưa đạt giá trị tối thiểu để áp dụng mã khuyến mãi.");
        }
        if (roomTypeId != null && voucher.getRoomTypeIds() != null && !voucher.getRoomTypeIds().isEmpty()
                && !voucher.getRoomTypeIds().contains(roomTypeId)) {
            throw new BadRequestException("Mã khuyến mãi không áp dụng cho hạng phòng đã chọn.");
        }
        return voucher;
    }

    private long calculateVoucherDiscount(PromotionVoucher voucher, long roomPrice) {
        return BookingPricingCalculator.calculateVoucherDiscount(
                voucher.getType(), voucher.getValue(), voucher.getMaxDiscount(), BigDecimal.valueOf(roomPrice)
        ).longValue();
    }

    private String generateUniqueBookingCode() {
        for (int i = 0; i < 10; i++) {
            String code = "MG" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
            if (bookingRepository.findByBookingCode(code).isEmpty()) {
                return code;
            }
        }
        return "MG" + System.currentTimeMillis();
    }

    private static Long parseHotelId(String hotelId) {
        if (hotelId == null) return null;
        try {
            return Long.parseLong(hotelId);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public BookingFlowDto toFlowDto(Booking b) {
        BigDecimal feeRate = b.getServiceFeeRate() != null
                ? b.getServiceFeeRate()
                : bookingPricingCalculator.getServiceFeeRate();
        BigDecimal vatRate = b.getTaxRate() != null
                ? b.getTaxRate()
                : bookingPricingCalculator.getTaxRate();
        BigDecimal giaPhong = b.getSubtotal() != null
                ? b.getSubtotal()
                : BigDecimal.valueOf(b.getPricePerNight() != null
                        ? b.getPricePerNight().longValue() * Math.max(1, b.getNumberOfNights() * b.getNumberOfRooms())
                        : 0L);
        BookingPricingCalculator.PricingBreakdown breakdown = BookingPricingCalculator.calculate(
                giaPhong,
                b.getDiscount() != null ? b.getDiscount() : BigDecimal.ZERO,
                BigDecimal.ZERO,
                feeRate,
                vatRate
        );
        long discountedSub = b.getDiscountedSubtotal() != null ? b.getDiscountedSubtotal().longValue() : breakdown.giaSauGiam().longValue();
        long fee = b.getServiceFee() != null ? b.getServiceFee().longValue() : breakdown.phiDichVu().longValue();
        long vat = b.getTaxes() != null ? b.getTaxes().longValue() : breakdown.thueVAT().longValue();
        long disc = b.getDiscount() != null ? b.getDiscount().longValue() : breakdown.tienGiam().longValue();
        long grandTotal = b.getTotal() != null ? b.getTotal().longValue() : breakdown.tongThanhToan().longValue();
        return BookingFlowDto.builder()
                .id(b.getId())
                .bookingCode(b.getBookingCode())
                .status(b.getStatus().name())
                .paymentStatus(b.getPaymentStatus())
                .paymentMethod(b.getPaymentMethod())
                .hotelId(b.getHotelId())
                .hotelName(b.getHotelName())
                .hotelAddress(b.getHotelAddress())
                .hotelImageUrl(b.getHotelImageUrl())
                .roomTypeId(b.getRoomTypeId())
                .roomName(b.getRoomName())
                .checkIn(b.getCheckInDate())
                .checkOut(b.getCheckOutDate())
                .nights(b.getNumberOfNights())
                .rooms(b.getNumberOfRooms())
                .adults(b.getAdults())
                .children(b.getChildren())
                .roomPrice(giaPhong.longValue())
                .discountedSubtotal(discountedSub)
                .serviceFee(fee)
                .taxAmount(vat)
                .discountAmount(disc)
                .totalAmount(grandTotal)
                .serviceFeeRate(feeRate)
                .taxRate(vatRate)
                .giaPhong(giaPhong.longValue())
                .tienGiam(disc)
                .giaSauGiam(discountedSub)
                .phiDichVu(fee)
                .thueVAT(vat)
                .tongThanhToan(grandTotal)
                .promoCode(b.getVoucherCode())
                .cancellationPolicy(b.getCancellationPolicy())
                .holdExpiresAt(b.getHoldExpiresAt() != null ? b.getHoldExpiresAt() : b.getHoldUntil())
                .claimedAt(b.getClaimedAt())
                .partnerRespondBy(b.getPartnerRespondBy())
                .confirmedAt(b.getConfirmedAt())
                .rejectedReason(b.getRejectedReason())
                .cancelReason(b.getCancelReason() != null ? b.getCancelReason() : b.getCancellationReason())
                .refundAmount(b.getCancellationRefund() != null ? b.getCancellationRefund().longValue() : null)
                .createdAt(b.getCreatedAt())
                .build();
    }

    private Hotel resolveHotel(String hotelKey) {
        if (hotelKey == null || hotelKey.isBlank()) {
            throw new BadRequestException("Vui lòng chọn khách sạn.");
        }
        String trimmed = hotelKey.trim();
        String numericPart = trimmed.startsWith("hotel-") ? trimmed.substring("hotel-".length()) : trimmed;
        try {
            Long id = Long.parseLong(numericPart);
            return hotelRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách sạn."));
        } catch (NumberFormatException ignored) {
            return hotelRepository.findBySlug(trimmed)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách sạn."));
        }
    }

    private Long resolveRoomTypeId(String roomKey) {
        if (roomKey == null || roomKey.isBlank()) {
            throw new BadRequestException("Vui lòng chọn loại phòng.");
        }
        String trimmed = roomKey.trim();
        String numericPart = trimmed.startsWith("room-") ? trimmed.substring("room-".length()) : trimmed;
        try {
            return Long.parseLong(numericPart);
        } catch (NumberFormatException e) {
            throw new ResourceNotFoundException("Không tìm thấy loại phòng.");
        }
    }
}
