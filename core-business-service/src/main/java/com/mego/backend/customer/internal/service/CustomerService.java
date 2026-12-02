package com.mego.backend.customer.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.customer.internal.dto.*;
import com.mego.backend.customer.internal.entity.CustomerVoucher;
import com.mego.backend.customer.internal.entity.CustomerWishlist;
import com.mego.backend.customer.internal.entity.PointHistory;
import com.mego.backend.customer.internal.entity.SavedPaymentMethod;
import com.mego.backend.customer.internal.repository.CustomerVoucherRepository;
import com.mego.backend.customer.internal.repository.CustomerWishlistRepository;
import com.mego.backend.customer.internal.repository.PointHistoryRepository;
import com.mego.backend.customer.internal.repository.SavedPaymentMethodRepository;
import com.mego.backend.review.ReviewRepository;
import com.mego.backend.review.internal.domain.ReviewStatus;
import com.mego.backend.review.internal.entity.Review;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import com.mego.backend.shared.service.BookingPricingCalculator;
import com.mego.backend.booking.BookingDecisionEvent;
import com.mego.backend.booking.BookingInventoryService;
import org.springframework.context.event.EventListener;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.entity.HotelImage;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.InventoryReservationService;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import com.mego.backend.customer.internal.service.CustomerNotificationService;
import com.mego.backend.partner.internal.entity.PartnerNotification;
import com.mego.backend.partner.internal.repository.PartnerNotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerService {

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final CustomerWishlistRepository wishlistRepository;
    private final SavedPaymentMethodRepository paymentMethodRepository;
    private final CustomerVoucherRepository voucherRepository;
    private final PointHistoryRepository pointHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final CustomerNotificationService customerNotificationService;
    private final PartnerNotificationRepository partnerNotificationRepository;
    private final HotelRepository hotelRepository;
    private final ReviewRepository reviewRepository;
    private final com.mego.backend.shared.outbox.OutboxEventService outboxEventService;
    private final RoomTypeRepository roomTypeRepository;
    private final PromotionVoucherRepository promotionVoucherRepository;
    private final InventoryReservationService inventoryReservationService;
    private final BookingInventoryService bookingInventoryService;
    private final RedisBookingHoldService redisBookingHoldService;
    private final BookingPricingCalculator bookingPricingCalculator;

    private static final int HOLD_MINUTES = 10;
    /** Giữ phòng 24 giờ khi khách đã thanh toán và đang chờ khách sạn xác nhận. */
    private static final int MAX_NIGHTS = 30;
    private static final int MAX_ROOMS = 10;
    private static final int POINTS_PER_USE = 500;
    private static final BigDecimal POINTS_DISCOUNT = BigDecimal.valueOf(50000);

    private record CheckoutContext(
            Hotel hotel, RoomType roomType, LocalDate checkIn, LocalDate checkOut, long nights, int rooms) {}

    private record AppliedPromotion(String code, BigDecimal discount) {}

    private record BookingAmounts(
            BigDecimal subtotal,
            BigDecimal discountedSubtotal,
            BigDecimal serviceFee,
            BigDecimal taxes,
            String promoCode,
            BigDecimal promotionDiscount,
            BigDecimal pointsDiscount,
            BigDecimal discount,
            BigDecimal total,
            BigDecimal pricePerNight,
            BigDecimal serviceFeeRate,
            BigDecimal taxRate,
            boolean usePoints) {}

    /**
     * Người dùng đang đăng nhập. Không có xác thực → 401 (không còn dùng tài khoản mẫu).
     * Qua API Gateway: details = userId (X-User-Id); principal có thể là email hoặc userId.
     */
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

    @Transactional(readOnly = true)
    public CustomerProfileDto getProfile() {
        User user = getCurrentUser();
        return mapToProfileDto(user);
    }

    @Transactional
    public CustomerProfileDto updateProfile(CustomerProfileDto dto) {
        User user = getCurrentUser();

        if (dto.getFullName() != null && !dto.getFullName().isBlank()) {
            user.setFullName(dto.getFullName());
        }
        if (dto.getPhone() != null) {
            user.setPhone(dto.getPhone());
        }
        if (dto.getAvatarUrl() != null) {
            user.setAvatarUrl(dto.getAvatarUrl());
        }
        if (dto.getGender() != null) {
            user.setGender(dto.getGender());
        }
        if (dto.getNationality() != null) {
            user.setNationality(dto.getNationality());
        }
        if (dto.getAddress() != null) {
            user.setAddress(dto.getAddress());
        }
        if (dto.getBirthDate() != null && !dto.getBirthDate().isBlank()) {
            try {
                user.setDateOfBirth(LocalDate.parse(dto.getBirthDate()));
            } catch (Exception ignored) {}
        }

        userRepository.save(user);
        return mapToProfileDto(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req) {
        User user = getCurrentUser();

        if (req.getCurrentPassword() == null
                || !passwordEncoder.matches(req.getCurrentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại chưa chính xác.");
        }

        if (req.getNewPassword() == null || req.getNewPassword().length() < 6) {
            throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự.");
        }

        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);
        log.info("[CustomerService] Đã đổi mật khẩu cho user: {}", user.getEmail());
    }

    @Transactional(readOnly = true)
    public List<CustomerBookingDto> getBookings() {
        User user = getCurrentUser();
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(this::mapToBookingDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CustomerBookingDto getBooking(String idOrCode) {
        User user = getCurrentUser();
        Booking booking = findBookingByIdOrCode(idOrCode, user.getId());
        return mapToBookingDto(booking);
    }

    /**
     * Bước 1 (Khi bấm "Chọn phòng" ở trang chi tiết khách sạn):
     * Kiểm tra sức chứa, tồn kho và giữ chỗ tạm thời 10 phút trên Redis trước khi sang trang điền thông tin.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> acquireTemporaryHold(CheckoutInputDto input) {
        User user = getCurrentUser();
        LocalDate checkIn = parseDate(input.getCheckIn(), "nhận phòng");
        LocalDate checkOut = parseDate(input.getCheckOut(), "trả phòng");
        if (checkIn.isBefore(LocalDate.now())) {
            throw new BadRequestException("Ngày nhận phòng không được ở quá khứ.");
        }
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) throw new BadRequestException("Ngày trả phòng phải sau ngày nhận phòng.");
        if (nights > MAX_NIGHTS) throw new BadRequestException("Mỗi đơn đặt tối đa " + MAX_NIGHTS + " đêm.");

        int rooms = input.getRooms() > 0 ? input.getRooms() : 1;
        if (rooms > MAX_ROOMS) throw new BadRequestException("Số phòng phải từ 1 đến " + MAX_ROOMS + ".");

        Hotel hotel = resolveBookingHotel(input.getHotelId());
        RoomType roomType = resolveBookingRoomType(input.getRoomTypeId(), hotel);
        if (input.getAdults() > 0 && input.getAdults() > roomType.getMaxAdults() * rooms) {
            throw new BadRequestException("Hạng phòng " + roomType.getName() + " tối đa " + roomType.getMaxAdults() + " người lớn/phòng.");
        }
        String duplicateMsg = findDuplicateBookingMessage(user.getId(), hotel, roomType, checkIn, checkOut);

        Map<String, Object> holdResult = new LinkedHashMap<>(
                redisBookingHoldService.acquireTemporaryHold(user.getId(), roomType, checkIn, checkOut, rooms)
        );
        if (duplicateMsg != null) {
            holdResult.put("duplicateBooking", true);
            holdResult.put("duplicateMessage", duplicateMsg);
        }
        return holdResult;
    }

    /**
     * Tạo đơn chờ thanh toán. Giá, tên/địa chỉ/ảnh khách sạn và tên phòng lấy từ dữ liệu server
     * (bỏ qua các trường tương ứng client gửi lên); giữ phòng thật trong tồn kho.
     */
    @Transactional
    public CustomerBookingDto createBooking(CheckoutInputDto input) {
        User user = getCurrentUser();
        CheckoutContext context = validateCheckout(input);
        ensureNoDuplicateBooking(
                user.getId(), context.hotel(), context.roomType(), context.checkIn(), context.checkOut());

        // Giữ phòng (khóa tồn kho) và lấy giá thật theo từng đêm
        BigDecimal stayPricePerRoom = inventoryReservationService.hold(
                context.roomType().getId(), context.checkIn(), context.checkOut(), context.rooms());
        redisBookingHoldService.releaseTemporaryHold(
                user.getId(), context.roomType().getId(), context.checkIn(), context.checkOut());
        BookingAmounts amounts = calculateBookingAmounts(user, input, context, stayPricePerRoom);

        String bookingCode = "MEGO-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime holdUntil = LocalDateTime.now().plusMinutes(HOLD_MINUTES);

        Booking booking = Booking.builder()
                .bookingCode(bookingCode)
                .userId(user.getId())
                .hotelId(String.valueOf(context.hotel().getId()))
                .hotelName(context.hotel().getName())
                .hotelAddress(context.hotel().getAddress())
                .hotelImageUrl(primaryImageUrl(context.hotel()))
                .roomTypeId(String.valueOf(context.roomType().getId()))
                .roomName(context.roomType().getName())
                .voucherCode(amounts.promoCode())
                .inventoryState(BookingInventoryService.HELD)
                .pointsUsed(amounts.usePoints() ? POINTS_PER_USE : null)
                .adults(input.getAdults())
                .children(input.getChildren())
                .status(BookingStatus.PENDING_PAYMENT)
                .paymentStatus("UNPAID")
                .paymentMethod("Chưa chọn")
                .checkInDate(context.checkIn())
                .checkOutDate(context.checkOut())
                .numberOfNights((int) context.nights())
                .numberOfRooms(context.rooms())
                .numberOfGuests(input.getAdults() + input.getChildren())
                .pricePerNight(amounts.pricePerNight())
                .subtotal(amounts.subtotal())
                .discountedSubtotal(amounts.discountedSubtotal())
                .serviceFee(amounts.serviceFee())
                .serviceFeeRate(amounts.serviceFeeRate())
                .taxes(amounts.taxes())
                .taxRate(amounts.taxRate())
                .discount(amounts.discount())
                .total(amounts.total())
                .holdUntil(holdUntil)
                .reviewed(false)
                .contactName(input.getFullName() != null ? input.getFullName() : user.getFullName())
                .contactEmail(input.getEmail() != null ? input.getEmail() : user.getEmail())
                .contactPhone(input.getPhone() != null ? input.getPhone() : user.getPhone())
                .guestName(input.getGuestName() != null && !input.getGuestName().isBlank() ? input.getGuestName() : input.getFullName())
                .specialRequest(input.getSpecialRequest())
                .cancellationPolicy("Miễn phí hủy trước 3 ngày nhận phòng; sau đó áp dụng phí hủy theo quy định.")
                .payAtHotel(false)
                .build();

        bookingRepository.save(booking);
        redisBookingHoldService.releaseTemporaryHold(
                user.getId(), context.roomType().getId(), context.checkIn(), context.checkOut());

        // Trừ điểm sau khi đơn đã lưu, ghi đúng mã đơn thật
        if (amounts.usePoints()) {
            user.setLoyaltyPoints(user.getLoyaltyPoints() - POINTS_PER_USE);
            userRepository.save(user);
            pointHistoryRepository.save(PointHistory.builder()
                    .userId(user.getId())
                    .points(-POINTS_PER_USE)
                    .reason("Sử dụng MeGo Club Points khi đặt phòng")
                    .bookingCode(bookingCode)
                    .build());
        }

        log.info("[CustomerService] Đã tạo booking mới: {} cho user: {}", bookingCode, user.getEmail());
        notifyOnBookingCreated(booking, user);
        return mapToBookingDto(booking);
    }

    @Transactional(readOnly = true)
    public BookingQuoteDto quoteBooking(CheckoutInputDto input) {
        User user = getCurrentUser();
        CheckoutContext context = validateCheckout(input);
        BigDecimal stayPricePerRoom = inventoryReservationService.quote(
                context.roomType().getId(), context.checkIn(), context.checkOut(), context.rooms());
        BookingAmounts amounts = calculateBookingAmounts(user, input, context, stayPricePerRoom);
        return BookingQuoteDto.builder()
                .subtotal(amounts.subtotal())
                .discountedSubtotal(amounts.discountedSubtotal())
                .serviceFee(amounts.serviceFee())
                .taxes(amounts.taxes())
                .promotionDiscount(amounts.promotionDiscount())
                .pointsDiscount(amounts.pointsDiscount())
                .discount(amounts.discount())
                .total(amounts.total())
                .serviceFeeRate(amounts.serviceFeeRate())
                .taxRate(amounts.taxRate())
                .giaPhong(amounts.subtotal())
                .tienGiam(amounts.discount())
                .giaSauGiam(amounts.discountedSubtotal())
                .phiDichVu(amounts.serviceFee())
                .thueVAT(amounts.taxes())
                .tongThanhToan(amounts.total())
                .build();
    }

    private CheckoutContext validateCheckout(CheckoutInputDto input) {
        LocalDate checkIn = parseDate(input.getCheckIn(), "nhận phòng");
        LocalDate checkOut = parseDate(input.getCheckOut(), "trả phòng");
        if (checkIn.isBefore(LocalDate.now())) {
            throw new BadRequestException("Ngày nhận phòng không được ở quá khứ.");
        }
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) throw new BadRequestException("Ngày trả phòng phải sau ngày nhận phòng.");
        if (nights > MAX_NIGHTS) throw new BadRequestException("Mỗi đơn đặt tối đa " + MAX_NIGHTS + " đêm.");

        int rooms = input.getRooms();
        if (rooms < 1 || rooms > MAX_ROOMS) throw new BadRequestException("Số phòng phải từ 1 đến " + MAX_ROOMS + ".");
        if (input.getAdults() < 1 || input.getChildren() < 0) throw new BadRequestException("Số khách không hợp lệ.");

        Hotel hotel = resolveBookingHotel(input.getHotelId());
        RoomType roomType = resolveBookingRoomType(input.getRoomTypeId(), hotel);
        if (input.getAdults() > roomType.getMaxAdults() * rooms) {
            throw new BadRequestException("Hạng phòng " + roomType.getName() + " tối đa " + roomType.getMaxAdults() + " người lớn/phòng.");
        }
        return new CheckoutContext(hotel, roomType, checkIn, checkOut, nights, rooms);
    }

    private String findDuplicateBookingMessage(Long userId, Hotel hotel, RoomType roomType, LocalDate checkIn, LocalDate checkOut) {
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
        if (bookingRepository.existsOverlappingActiveBooking(
                userId, hotelIds, roomTypeIds, activeStatuses, checkIn, checkOut)) {
            return "Bạn đã có đơn đặt phòng " + roomType.getName() + " tại " + hotel.getName()
                    + " trong khoảng thời gian từ " + checkIn + " đến " + checkOut
                    + ". Bạn có muốn tiếp tục đặt thêm đơn này không?";
        }
        return null;
    }

    private void ensureNoDuplicateBooking(Long userId, Hotel hotel, RoomType roomType, LocalDate checkIn, LocalDate checkOut) {
        String msg = findDuplicateBookingMessage(userId, hotel, roomType, checkIn, checkOut);
        if (msg != null) {
            throw new BadRequestException(msg);
        }
    }

    private BookingAmounts calculateBookingAmounts(User user, CheckoutInputDto input,
                                                    CheckoutContext context, BigDecimal stayPricePerRoom) {
        BigDecimal subtotal = stayPricePerRoom.multiply(BigDecimal.valueOf(context.rooms())).setScale(0, RoundingMode.HALF_UP);
        if (input.getExtraRooms() != null && !input.getExtraRooms().isEmpty()) {
            for (CheckoutInputDto.ExtraRoomItem extra : input.getExtraRooms()) {
                int extraQty = Math.max(1, extra.getRooms());
                RoomType extraRt = resolveBookingRoomType(extra.getRoomTypeId(), context.hotel());
                BigDecimal extraStayPerRoom = inventoryReservationService.quote(
                        extraRt.getId(), context.checkIn(), context.checkOut(), extraQty);
                subtotal = subtotal.add(
                        extraStayPerRoom.multiply(BigDecimal.valueOf(extraQty)).setScale(0, RoundingMode.HALF_UP));
            }
        }
        AppliedPromotion promotion = resolvePromotion(user.getId(), input.getPromoCode(), context, subtotal);

        boolean usePoints = Boolean.TRUE.equals(input.getUseMeGoPoints());
        if (usePoints && user.getLoyaltyPoints() < POINTS_PER_USE) {
            throw new BadRequestException("Bạn không đủ " + POINTS_PER_USE + " điểm MeGo Club.");
        }
        BigDecimal pointsDiscount = usePoints ? POINTS_DISCOUNT : BigDecimal.ZERO;
        BookingPricingCalculator.PricingBreakdown breakdown = bookingPricingCalculator.calculate(
                subtotal, promotion.discount(), pointsDiscount);
        BigDecimal pricePerNight = stayPricePerRoom.divide(
                BigDecimal.valueOf(context.nights()), 0, RoundingMode.HALF_UP);
        return new BookingAmounts(
                breakdown.giaPhong(),
                breakdown.giaSauGiam(),
                breakdown.phiDichVu(),
                breakdown.thueVAT(),
                promotion.code(),
                breakdown.promotionDiscount(),
                breakdown.pointsDiscount(),
                breakdown.tienGiam(),
                breakdown.tongThanhToan(),
                pricePerNight,
                breakdown.serviceFeeRate(),
                breakdown.taxRate(),
                usePoints);
    }

    /**
     * Khách hủy đơn. Đơn đã thanh toán / đang chờ khách sạn xác nhận thanh toán KHÔNG hủy ngay: tạo yêu cầu hủy
     * để khách sạn xác nhận và nhập số tiền hoàn. Đơn chưa trả tiền (chưa thanh toán, hoặc trả tại khách sạn)
     * hủy ngay và nhả phòng.
     */
    @Transactional
    public CustomerBookingDto cancelBooking(String idOrCode, String reason) {
        return cancelBooking(idOrCode, reason, null, null, null);
    }

    @Transactional
    public CustomerBookingDto cancelBooking(String idOrCode, String reason, String bankName, String accountNo, String accountName) {
        User user = getCurrentUser();
        Booking booking = findBookingByIdOrCode(idOrCode, user.getId());

        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BadRequestException("Trạng thái đơn đặt phòng không cho phép hủy.");
        }
        if ("PENDING".equals(booking.getCancellationStatus())) {
            throw new BadRequestException("Bạn đã gửi yêu cầu hủy, đang chờ khách sạn xác nhận.");
        }
        String why = reason == null || reason.isBlank() ? "Khách yêu cầu hủy" : reason.trim();
        if (why.length() > 500) why = why.substring(0, 500);

        if (bankName != null && !bankName.isBlank()) booking.setBankName(bankName.trim());
        if (accountNo != null && !accountNo.isBlank()) booking.setAccountNo(accountNo.trim());
        if (accountName != null && !accountName.isBlank()) booking.setAccountName(accountName.trim());

        if (needsHotelApprovalToCancel(booking)) {
            booking.setCancellationStatus("PENDING");
            booking.setCancellationReason(why);
            booking.setCancellationRequestedAt(LocalDateTime.now());
            booking.setCancellationDecidedAt(null);
            booking.setCancellationNote(null);
            bookingRepository.save(booking);
            notifyOnCancellationRequested(booking, user);
            return mapToBookingDto(booking);
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancellationReason(why);
        bookingInventoryService.release(booking);
        refundPoints(booking, user);
        bookingRepository.save(booking);
        outboxEventService.recordBookingCancelled(
                booking.getId(),
                booking.getBookingCode(),
                user.getId(),
                parseHotelId(booking.getHotelId()),
                "Customer cancelled booking"
        );
        notifyOnBookingCancelled(booking, user);
        return mapToBookingDto(booking);
    }

    /** Đơn đã thanh toán (MeGo đang giữ tiền) → hủy phải qua khách sạn để quyết định số hoàn. */
    static boolean needsHotelApprovalToCancel(Booking booking) {
        String ps = booking.getPaymentStatus();
        return "PAID".equalsIgnoreCase(ps);
    }

    /**
     * Khách thanh toán (thẻ / ví / VNPay / chuyển khoản) vào tài khoản của MeGo: MeGo giữ tiền, đơn được xác nhận ngay
     * (CONFIRMED + PAID), khách sạn không phải xác nhận. MeGo trả tiền cho khách sạn sau khi khách trả phòng.
     * Thanh toán trực tiếp tại khách sạn không còn được hỗ trợ. Đơn hết hạn giữ chỗ sẽ được hủy và hoàn phòng
     * (lưu lại dù trả lỗi, nhờ {@code noRollbackFor}).
     */
    @Transactional(noRollbackFor = HoldExpiredException.class)
    public CustomerBookingDto confirmPayment(String idOrCode, String paymentMethod) {
        User user = getCurrentUser();
        Booking booking = findBookingByIdOrCode(idOrCode, user.getId());

        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new BadRequestException("Đơn đặt phòng không ở trạng thái chờ thanh toán.");
        }
        if (booking.getHoldUntil() != null && booking.getHoldUntil().isBefore(LocalDateTime.now())) {
            expireHold(booking);
            throw new HoldExpiredException();
        }

        String method = paymentMethod != null ? paymentMethod.toLowerCase() : "";
        if (isPayAtHotelMethod(method)) {
            throw new BadRequestException("Thanh toán tại khách sạn không còn được hỗ trợ. Vui lòng thanh toán qua MeGo.");
        }
        booking.setPaymentMethod(paymentMethod != null ? paymentMethod : "Thẻ ngân hàng");
        booking.setPayAtHotel(false);
        booking.setPaymentStatus("PAID");
        booking.setPaidAmount(booking.getTotal());
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setHoldUntil(null);
        bookingInventoryService.markSold(booking);
        consumeVoucher(booking);
        bookingRepository.save(booking);
        outboxEventService.recordBookingConfirmed(
                booking.getId(),
                booking.getBookingCode(),
                user.getId(),
                parseHotelId(booking.getHotelId()),
                parseHotelId(booking.getRoomTypeId()),
                booking.getTotal()
        );
        notifyOnPaymentConfirmed(booking, user);
        return mapToBookingDto(booking);
    }

    /** "Thanh toán tại khách sạn" (không còn hỗ trợ). Kiểm chuyển khoản trước vì "chuyển khoản" chứa "kh". */
    static boolean isPayAtHotelMethod(String lowerCaseMethod) {
        String m = lowerCaseMethod == null ? "" : lowerCaseMethod;
        boolean isBankTransfer = m.contains("chuy") || m.contains("transfer");
        return !isBankTransfer && (m.contains("khách sạn") || m.contains("khach san") || m.contains("pay_at_hotel"));
    }

    /** Quyết định của khách sạn về yêu cầu hủy (duyệt kèm số tiền hoàn / từ chối) → thông báo khách, hoàn điểm khi hủy. */
    @EventListener
    public void onBookingDecision(BookingDecisionEvent event) {
        String code = event.bookingCode();
        String note = event.note() == null || event.note().isBlank() ? "" : " Lý do: " + event.note().trim();
        String title;
        String content;
        switch (event.type()) {
            case CANCELLATION_APPROVED -> {
                title = "Yêu cầu hủy phòng đã được duyệt";
                content = "Đơn " + code + " đã được hủy. MeGo sẽ hoàn " + formatVnd(event.amount()) + " về phương thức thanh toán của bạn." + note;
                bookingRepository.findById(event.bookingId()).ifPresent(b ->
                        userRepository.findById(b.getUserId()).ifPresent(u -> {
                            refundPoints(b, u);
                            bookingRepository.save(b);
                        }));
            }
            case REFUND_COMPLETED -> {
                title = "MeGo đã hoàn tiền cho bạn";
                content = "Đơn " + code + ": MeGo đã hoàn " + formatVnd(event.amount()) + " về phương thức thanh toán của bạn."
                        + (event.note() == null || event.note().isBlank() ? "" : " Mã tham chiếu: " + event.note().trim() + ".");
            }
            case CANCELLATION_REJECTED -> {
                title = "Yêu cầu hủy phòng bị từ chối";
                content = "Khách sạn không đồng ý hủy đơn " + code + "." + note;
            }
            case CHECKED_IN -> {
                title = "Bạn đã nhận phòng";
                content = "Khách sạn đã xác nhận bạn nhận phòng cho đơn " + code
                        + (event.note() == null || event.note().isBlank() ? "" : " (phòng " + event.note().trim() + ")") + ". Chúc bạn có kỳ nghỉ vui vẻ!";
            }
            case CHECKED_OUT -> {
                title = "Cảm ơn bạn đã lưu trú";
                content = "Đơn " + code + " đã hoàn tất. Hãy để lại đánh giá để giúp những du khách khác.";
            }
            default -> {
                return;
            }
        }
        try {
            customerNotificationService.createNotification(event.userId(), title, content, "booking", "/customer/bookings");
        } catch (Exception e) {
            log.warn("[CustomerService] Gửi thông báo quyết định của khách sạn thất bại: {}", e.getMessage());
        }
    }

    private static String formatVnd(java.math.BigDecimal amount) {
        java.math.BigDecimal v = amount == null ? java.math.BigDecimal.ZERO : amount;
        return java.text.NumberFormat.getInstance(Locale.forLanguageTag("vi-VN")).format(v) + " ₫";
    }

    private void notifyPartner(Booking booking, String title, String description, String toUrl) {
        try {
            Long hotelId = parseHotelId(booking.getHotelId());
            if (hotelId == null) return;
            hotelRepository.findById(hotelId).ifPresent(h -> {
                if (h.getPartnerProfileId() != null) {
                    partnerNotificationRepository.save(PartnerNotification.builder()
                            .partnerProfileId(h.getPartnerProfileId())
                            .hotelId(h.getId())
                            .title(title)
                            .description(description)
                            .timeLabel("Vừa xong")
                            .read(false)
                            .toUrl(toUrl)
                            .build());
                }
            });
        } catch (Exception e) {
            log.warn("[CustomerService] Gửi thông báo cho khách sạn thất bại: {}", e.getMessage());
        }
    }

    private void notifyOnCancellationRequested(Booking booking, User user) {
        try {
            customerNotificationService.createNotification(
                    user.getId(),
                    "Đã gửi yêu cầu hủy phòng",
                    "Yêu cầu hủy đơn " + booking.getBookingCode() + " đang chờ khách sạn xác nhận số tiền hoàn.",
                    "booking",
                    "/customer/bookings"
            );
        } catch (Exception e) {
            log.warn("[CustomerService] Gửi thông báo yêu cầu hủy thất bại: {}", e.getMessage());
        }
        notifyPartner(booking, "Yêu cầu hủy phòng #" + booking.getBookingCode(),
                "Khách hàng " + booking.getContactName() + " đã gửi yêu cầu hủy đơn. Vui lòng xác nhận và nhập số tiền hoàn.",
                "/partner/cancellations");
    }

    private void notifyOnBookingCreated(Booking booking, User user) {
        try {
            customerNotificationService.createNotification(
                    user.getId(),
                    "Đặt phòng thành công!",
                    "Đơn đặt phòng " + booking.getHotelName() + " (Mã: " + booking.getBookingCode() + ") đã được tạo.",
                    "booking",
                    "/customer/bookings"
            );

            Long hotelId = parseHotelId(booking.getHotelId());
            if (hotelId != null) {
                hotelRepository.findById(hotelId).ifPresent(h -> {
                    if (h.getPartnerProfileId() != null) {
                        partnerNotificationRepository.save(PartnerNotification.builder()
                                .partnerProfileId(h.getPartnerProfileId())
                                .hotelId(h.getId())
                                .title("Đơn đặt phòng mới #" + booking.getBookingCode())
                                .description("Khách hàng " + booking.getContactName() + " vừa đặt phòng " + booking.getRoomName() + " (" + booking.getCheckInDate() + " - " + booking.getCheckOutDate() + ").")
                                .timeLabel("Vừa xong")
                                .read(false)
                                .toUrl("/partner/bookings")
                                .build());
                    }
                });
            }
        } catch (Exception e) {
            log.warn("[CustomerService] Gửi thông báo đặt phòng thất bại: {}", e.getMessage());
        }
    }

    private void notifyOnBookingCancelled(Booking booking, User user) {
        try {
            customerNotificationService.createNotification(
                    user.getId(),
                    "Hủy đặt phòng thành công",
                    "Đơn đặt phòng " + booking.getBookingCode() + " tại " + booking.getHotelName() + " đã được hủy.",
                    "booking",
                    "/customer/bookings"
            );

            Long hotelId = parseHotelId(booking.getHotelId());
            if (hotelId != null) {
                hotelRepository.findById(hotelId).ifPresent(h -> {
                    if (h.getPartnerProfileId() != null) {
                        partnerNotificationRepository.save(PartnerNotification.builder()
                                .partnerProfileId(h.getPartnerProfileId())
                                .hotelId(h.getId())
                                .title("Yêu cầu hủy phòng #" + booking.getBookingCode())
                                .description("Khách hàng " + booking.getContactName() + " đã gửi yêu cầu hủy đơn.")
                                .timeLabel("Vừa xong")
                                .read(false)
                                .toUrl("/partner/cancellations")
                                .build());
                    }
                });
            }
        } catch (Exception e) {
            log.warn("[CustomerService] Gửi thông báo hủy thất bại: {}", e.getMessage());
        }
    }

    private void notifyOnPaymentConfirmed(Booking booking, User user) {
        try {
            customerNotificationService.createNotification(
                    user.getId(),
                    "Đặt phòng đã được xác nhận",
                    "Đơn #" + booking.getBookingCode() + " đã được xác nhận. MeGo đã nhận thanh toán của bạn.",
                    "booking",
                    "/customer/bookings"
            );

            Long hotelId = parseHotelId(booking.getHotelId());
            if (hotelId != null) {
                hotelRepository.findById(hotelId).ifPresent(h -> {
                    if (h.getPartnerProfileId() != null) {
                        partnerNotificationRepository.save(PartnerNotification.builder()
                                .partnerProfileId(h.getPartnerProfileId())
                                .hotelId(h.getId())
                                .title("Đơn mới #" + booking.getBookingCode())
                                .description("Khách đã thanh toán qua MeGo. MeGo đang giữ tiền và sẽ chuyển cho khách sạn sau khi khách trả phòng.")
                                .timeLabel("Vừa xong")
                                .read(false)
                                .toUrl("/partner/bookings")
                                .build());
                    }
                });
            }
        } catch (Exception e) {
            log.warn("[CustomerService] Gửi thông báo thanh toán thất bại: {}", e.getMessage());
        }
    }

    /** Khóa khách sạn từ trang khách (id số hoặc slug) → Hotel; không tìm thấy → 400. */
    private Hotel resolveBookingHotel(String idOrSlug) {
        if (idOrSlug == null || idOrSlug.isBlank()) {
            throw new BadRequestException("Thiếu thông tin khách sạn.");
        }
        String key = idOrSlug.trim();
        Optional<Hotel> hotel = Optional.empty();
        if (key.matches("\\d{1,18}")) {
            hotel = hotelRepository.findById(Long.parseLong(key));
        }
        return hotel.or(() -> hotelRepository.findBySlug(key))
                .orElseThrow(() -> new BadRequestException("Không tìm thấy khách sạn: " + key));
    }

    /** "room-5" → "5" (định dạng id hạng phòng cũ của trang khách); giá trị khác giữ nguyên. */
    private static String normalizeRoomTypeId(String roomTypeId) {
        if (roomTypeId == null) return null;
        String v = roomTypeId.trim();
        return v.startsWith("room-") ? v.substring(5) : v;
    }

    /**
     * Hạng phòng phải tồn tại, đang mở bán và thuộc đúng khách sạn của đơn; ngược lại 400.
     * Nhận "5", "room-5" và mã kiểu cũ của dữ liệu mẫu (room-furama-deluxe-garden) từ link cũ / đơn nháp / chat AI.
     */
    private RoomType resolveBookingRoomType(String rawRoomTypeId, Hotel hotel) {
        String id = normalizeRoomTypeId(rawRoomTypeId);
        if (id == null || id.isBlank()) {
            throw new BadRequestException("Hạng phòng không hợp lệ.");
        }
        if (!id.matches("\\d{1,18}")) {
            return roomTypeRepository.findByHotelId(hotel.getId()).stream()
                    .filter(rt -> rt.matchesPublicId(rawRoomTypeId))
                    .findFirst()
                    .filter(RoomType::isActive)
                    .orElseThrow(() -> new BadRequestException("Hạng phòng không thuộc khách sạn đã chọn hoặc đã ngừng bán."));
        }
        return roomTypeRepository.findById(Long.parseLong(id))
                .filter(rt -> hotel.getId().equals(rt.getHotelId()))
                .filter(RoomType::isActive)
                .orElseThrow(() -> new BadRequestException("Hạng phòng không thuộc khách sạn đã chọn hoặc đã ngừng bán."));
    }

    private static LocalDate parseDate(String value, String label) {
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new BadRequestException("Ngày " + label + " không hợp lệ (định dạng yyyy-MM-dd).");
        }
    }

    private static String primaryImageUrl(Hotel hotel) {
        if (hotel.getImages() == null || hotel.getImages().isEmpty()) return null;
        return hotel.getImages().stream()
                .filter(HotelImage::isPrimaryImage)
                .findFirst()
                .orElse(hotel.getImages().get(0))
                .getUrl();
    }

    /**
     * Mã khuyến mãi của khách sạn: phải đang bật, trong thời hạn, còn lượt, đủ số đêm / giá trị
     * tối thiểu, áp dụng cho hạng phòng và thứ của ngày nhận phòng (ISO 1–7). Không hợp lệ → 400.
     */
    private PromotionVoucher resolveVoucher(String rawCode, Hotel hotel, RoomType roomType,
                                            LocalDate checkIn, int nights, BigDecimal subtotal) {
        if (rawCode == null || rawCode.isBlank()) return null;
        String code = rawCode.trim().toUpperCase();
        PromotionVoucher v = promotionVoucherRepository.findByHotelIdAndCode(hotel.getId(), code)
                .or(() -> promotionVoucherRepository.findByCodeAndScope(
                        code, com.mego.backend.promotion.internal.domain.VoucherScope.PLATFORM))
                .orElse(null);
        if (v == null) return null;
        LocalDate today = LocalDate.now();
        if (!v.isActive()) throw new BadRequestException("Mã khuyến mãi đã ngừng áp dụng.");
        if (v.getStartDate() != null && today.isBefore(v.getStartDate())) throw new BadRequestException("Mã khuyến mãi chưa đến thời gian áp dụng.");
        if (v.getEndDate() != null && today.isAfter(v.getEndDate())) throw new BadRequestException("Mã khuyến mãi đã hết hạn.");
        if (v.getUsageLimit() != null && v.getUsedCount() >= v.getUsageLimit()) throw new BadRequestException("Mã khuyến mãi đã hết lượt sử dụng.");
        if (nights < v.getMinNights()) throw new BadRequestException("Mã khuyến mãi yêu cầu tối thiểu " + v.getMinNights() + " đêm.");
        if (v.getRoomTypeIds() != null && !v.getRoomTypeIds().isEmpty() && !v.getRoomTypeIds().contains(roomType.getId())) {
            throw new BadRequestException("Mã khuyến mãi không áp dụng cho hạng phòng " + roomType.getName() + ".");
        }
        if (v.getWeekdays() != null && !v.getWeekdays().isEmpty()
                && !v.getWeekdays().contains(checkIn.getDayOfWeek().getValue())) {
            throw new BadRequestException("Mã khuyến mãi không áp dụng cho ngày nhận phòng đã chọn.");
        }
        return v;
    }

    private AppliedPromotion resolvePromotion(Long userId, String rawCode, CheckoutContext context, BigDecimal subtotal) {
        if (rawCode == null || rawCode.isBlank()) {
            return new AppliedPromotion(null, BigDecimal.ZERO);
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        if (userId != null) {
            Optional<CustomerVoucher> personalOpt = voucherRepository.findByUserIdAndCode(userId, code);
            if (personalOpt.isPresent()) {
                CustomerVoucher personal = personalOpt.get();
                if (!"ACTIVE".equalsIgnoreCase(personal.getStatus())) {
                    throw new BadRequestException("Mã ưu đãi này đã được sử dụng hoặc không còn hiệu lực.");
                }
                if (personal.getExpiresAt() != null && personal.getExpiresAt().isBefore(LocalDateTime.now())) {
                    throw new BadRequestException("Mã ưu đãi này đã hết hạn.");
                }
                BigDecimal disc = personal.getDiscount() != null ? personal.getDiscount() : BigDecimal.ZERO;
                long minOrder = disc.longValue() >= 300_000 ? 3_500_000L : disc.longValue() >= 150_000 ? 2_000_000L : disc.longValue() >= 50_000 ? 1_000_000L : 0L;
                if (subtotal.longValue() < minOrder) {
                    throw new BadRequestException("Mã ưu đãi này áp dụng cho đơn từ " + String.format("%,d", minOrder).replace(',', '.') + "₫.");
                }
                return new AppliedPromotion(personal.getCode(), disc.min(subtotal).setScale(0, RoundingMode.HALF_UP));
            }
        }
        PromotionVoucher voucher = resolveVoucher(
                code, context.hotel(), context.roomType(), context.checkIn(), (int) context.nights(), subtotal);
        if (voucher != null) {
            return new AppliedPromotion(voucher.getCode(), voucherDiscount(voucher, subtotal));
        }
        return new AppliedPromotion(code, customerPromoDiscount(code, subtotal));
    }

    private static BigDecimal customerPromoDiscount(String code, BigDecimal subtotal) {
        LocalDate expiry;
        BigDecimal discount;
        if ("MEGO2026".equals(code)) {
            expiry = LocalDate.of(2026, 12, 31);
            discount = BigDecimal.valueOf(100_000);
        } else if ("SUMMER200".equals(code)) {
            expiry = LocalDate.of(2026, 8, 31);
            discount = BigDecimal.valueOf(200_000);
        } else {
            throw new BadRequestException("Mã khuyến mãi không tồn tại cho khách sạn này.");
        }
        if (LocalDate.now().isAfter(expiry)) throw new BadRequestException("Mã khuyến mãi đã hết hạn.");
        return discount.min(subtotal);
    }

    private static BigDecimal voucherDiscount(PromotionVoucher v, BigDecimal subtotal) {
        return BookingPricingCalculator.calculateVoucherDiscount(
                v.getType(), v.getValue(), v.getMaxDiscount(), subtotal);
    }

    /** Tăng lượt dùng mã khi đơn được xác nhận. */
    private void consumeVoucher(Booking booking) {
        if (booking.getVoucherCode() == null || booking.getVoucherCode().isBlank()) return;
        String code = booking.getVoucherCode().trim().toUpperCase();
        Long hotelId = parseHotelId(booking.getHotelId());
        java.util.Optional<PromotionVoucher> voucherOpt = java.util.Optional.empty();
        if (hotelId != null) {
            voucherOpt = promotionVoucherRepository.findByHotelIdAndCode(hotelId, code);
        }
        if (voucherOpt.isEmpty()) {
            voucherOpt = promotionVoucherRepository.findByCodeAndScope(code, com.mego.backend.promotion.internal.domain.VoucherScope.PLATFORM);
        }
        voucherOpt.ifPresent(v -> {
            v.setUsedCount(v.getUsedCount() + 1);
            promotionVoucherRepository.save(v);
        });
    }

    /** Hoàn điểm MeGo Club đã dùng cho đơn (chỉ một lần). */
    private void refundPoints(Booking booking, User user) {
        Integer used = booking.getPointsUsed();
        if (used == null || used <= 0) return;
        user.setLoyaltyPoints(user.getLoyaltyPoints() + used);
        userRepository.save(user);
        pointHistoryRepository.save(PointHistory.builder()
                .userId(user.getId())
                .points(used)
                .reason("Hoàn điểm do hủy đơn đặt phòng")
                .bookingCode(booking.getBookingCode())
                .build());
        booking.setPointsUsed(0);
    }

    /**
     * Hủy đơn chờ thanh toán đã hết hạn giữ chỗ: hoàn phòng và điểm. Dùng cho xác nhận thanh toán
     * trễ và job dọn đơn hết hạn ({@link BookingHoldExpiryJob}).
     */
    @Transactional
    public void expireHold(Booking booking) {
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) return;
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancellationReason("Hết thời gian giữ phòng chờ thanh toán");
        if ("PENDING".equals(booking.getCancellationStatus())) booking.setCancellationStatus(null);
        bookingInventoryService.release(booking);
        userRepository.findById(booking.getUserId()).ifPresent(u -> refundPoints(booking, u));
        bookingRepository.save(booking);
        log.info("[CustomerService] Đơn {} hết hạn giữ chỗ → đã hủy và hoàn phòng", booking.getBookingCode());
    }

    /** Thanh toán khi đã hết hạn giữ chỗ: 400, nhưng việc hủy + hoàn phòng vẫn được lưu. */
    static class HoldExpiredException extends BadRequestException {
        HoldExpiredException() {
            super("Thời gian giữ phòng tạm thời đã hết hạn. Vui lòng đặt lại.");
        }
    }

    private Long parseHotelId(String hotelIdStr) {
        if (hotelIdStr == null || hotelIdStr.isBlank()) return null;
        try {
            return Long.parseLong(hotelIdStr.trim());
        } catch (NumberFormatException e) {
            // Đơn cũ lưu slug: tra theo slug trước, tránh lấy nhầm chữ số trong slug làm id
            Optional<Hotel> bySlug = hotelRepository.findBySlug(hotelIdStr.trim());
            if (bySlug.isPresent()) return bySlug.get().getId();
            String digits = hotelIdStr.replaceAll("\\D+", "");
            if (!digits.isEmpty()) {
                try {
                    return Long.parseLong(digits);
                } catch (NumberFormatException ignored) {}
            }
            return null;
        }
    }

    @Transactional
    public PublicReviewDto submitReview(String idOrCode, ReviewSubmitRequest req) {
        User user = getCurrentUser();
        Booking booking = findBookingByIdOrCode(idOrCode, user.getId());

        if (booking.isReviewed()) {
            throw new BadRequestException("Đơn đặt phòng này đã được đánh giá trước đó.");
        }

        Long hotelNumericId = parseHotelId(booking.getHotelId());
        if (req.getRating() != null && (req.getRating() < 1 || req.getRating() > 5)) {
            throw new BadRequestException("Điểm đánh giá phải từ 1 đến 5 sao.");
        }
        int rating = req.getRating() != null ? req.getRating() : 5;
        String tier = user.getLoyaltyPoints() >= 3000 ? "DIAMOND" : (user.getLoyaltyPoints() >= 1500 ? "GOLD" : (user.getLoyaltyPoints() >= 500 ? "SILVER" : "BRONZE"));

        Review review = Review.builder()
                .hotelId(hotelNumericId != null ? hotelNumericId : 1L)
                .bookingId(booking.getId())
                .bookingCode(booking.getBookingCode())
                .roomTypeName(booking.getRoomName())
                .guestName(user.getFullName())
                .memberTier(tier)
                .travelType(req.getTravelerType() != null ? req.getTravelerType() : "Gia đình")
                .stayFrom(booking.getCheckInDate())
                .stayTo(booking.getCheckOutDate())
                .rating(rating)
                .cleanliness(req.getCleanliness() != null ? req.getCleanliness() : 5)
                .service(req.getService() != null ? req.getService() : 5)
                .amenities(req.getAmenities() != null ? req.getAmenities() : 5)
                .location(req.getLocation() != null ? req.getLocation() : 5)
                .value(req.getValue() != null ? req.getValue() : 5)
                .title(req.getTitle() != null ? req.getTitle() : "Kỳ nghỉ tại " + booking.getHotelName())
                .content(req.getComment() != null ? req.getComment() : "Dịch vụ phòng rất tốt và sạch sẽ.")
                .photoUrls(req.getPhotoUrls() != null ? req.getPhotoUrls() : List.of())
                .status(ReviewStatus.VISIBLE)
                .build();

        review = reviewRepository.save(review);

        booking.setReviewed(true);
        bookingRepository.save(booking);

        if (hotelNumericId != null) {
            Optional<Hotel> hotelOpt = hotelRepository.findById(hotelNumericId);
            if (hotelOpt.isPresent()) {
                Hotel hotel = hotelOpt.get();
                int currentCount = hotel.getReviewCount();
                BigDecimal currentAvg = hotel.getAvgRating() != null ? hotel.getAvgRating() : BigDecimal.valueOf(5.0);
                BigDecimal newAvg = currentAvg.multiply(BigDecimal.valueOf(currentCount))
                        .add(BigDecimal.valueOf(rating))
                        .divide(BigDecimal.valueOf(currentCount + 1), 2, RoundingMode.HALF_UP);
                hotel.setReviewCount(currentCount + 1);
                hotel.setAvgRating(newAvg);
                hotelRepository.save(hotel);

                if (hotel.getPartnerProfileId() != null) {
                    partnerNotificationRepository.save(PartnerNotification.builder()
                            .partnerProfileId(hotel.getPartnerProfileId())
                            .hotelId(hotel.getId())
                            .title("Đánh giá mới #" + booking.getBookingCode())
                            .description("Khách hàng " + user.getFullName() + " vừa đánh giá " + rating + " sao cho khách sạn " + hotel.getName() + ".")
                            .timeLabel("Vừa xong")
                            .read(false)
                            .toUrl("/partner/reviews")
                            .build());
                }
            }
        }

        customerNotificationService.createNotification(
                user.getId(),
                "Cảm ơn bạn đã gửi đánh giá!",
                "Đánh giá của bạn về kỳ nghỉ tại " + booking.getHotelName() + " đã được ghi nhận.",
                "booking",
                "/customer/mybookings"
        );

        log.info("[CustomerService] Đã gửi review mới cho booking: {} bởi user: {}", booking.getBookingCode(), user.getEmail());
        return mapToPublicReviewDto(review);
    }

    @Transactional(readOnly = true)
    public List<PublicReviewDto> getReviewsByHotel(Long hotelId) {
        // Chỉ đánh giá đang hiển thị (không còn trả cả đánh giá đã bị admin ẩn khi khách sạn chưa có đánh giá VISIBLE)
        List<Review> list = reviewRepository.findByHotelIdAndStatusOrderByCreatedAtDesc(hotelId, ReviewStatus.VISIBLE);
        return list.stream().map(this::mapToPublicReviewDto).collect(Collectors.toList());
    }

    private PublicReviewDto mapToPublicReviewDto(Review r) {
        String stayDate = r.getStayFrom() != null
                ? "Tháng " + r.getStayFrom().format(DateTimeFormatter.ofPattern("MM/yyyy"))
                : (r.getCreatedAt() != null ? "Tháng " + r.getCreatedAt().format(DateTimeFormatter.ofPattern("MM/yyyy")) : "Gần đây");

        String ratingText = r.getRating() >= 9 ? "Tuyệt vời" : (r.getRating() >= 8 ? "Rất tốt" : "Hài lòng");

        return PublicReviewDto.builder()
                .id(r.getId() != null ? String.valueOf(r.getId()) : "")
                .authorName(r.getGuestName() != null ? r.getGuestName() : "Khách hàng MeGo")
                .authorAvatar("https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?auto=format&fit=crop&w=120&q=80")
                .rating(r.getRating())
                .ratingText(ratingText)
                .stayDate(stayDate)
                .roomType(r.getRoomTypeName() != null ? r.getRoomTypeName() : "Phòng tiêu chuẩn")
                .travelerType(r.getTravelType() != null ? r.getTravelType() : "Gia đình")
                .comment(r.getContent())
                .likes(12)
                .photoUrls(r.getPhotoUrls())
                .replyContent(r.getReplyContent())
                .repliedAt(r.getRepliedAt())
                .repliedBy(r.getRepliedBy())
                .createdAt(r.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<WishlistDto> getWishlist() {
        User user = getCurrentUser();
        return wishlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(this::mapToWishlistDto).collect(Collectors.toList());
    }

    @Transactional
    public WishlistDto addWishlist(WishlistDto dto) {
        User user = getCurrentUser();
        Optional<CustomerWishlist> existing = wishlistRepository.findByUserIdAndHotelId(user.getId(), dto.getHotelId());
        if (existing.isPresent()) {
            return mapToWishlistDto(existing.get());
        }

        CustomerWishlist wishlist = CustomerWishlist.builder()
                .userId(user.getId())
                .hotelId(dto.getHotelId())
                .name(dto.getName())
                .location(dto.getLocation())
                .stars(dto.getStars())
                .rating(dto.getRating())
                .priceFrom(dto.getPriceFrom())
                .imageUrl(dto.getImageUrl())
                .build();

        wishlistRepository.save(wishlist);
        return mapToWishlistDto(wishlist);
    }

    @Transactional
    public void removeWishlist(String hotelId) {
        User user = getCurrentUser();
        wishlistRepository.deleteByUserIdAndHotelId(user.getId(), hotelId);
    }

    @Transactional(readOnly = true)
    public List<SavedPaymentMethodDto> getPaymentMethods() {
        User user = getCurrentUser();
        return paymentMethodRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(this::mapToPaymentMethodDto).collect(Collectors.toList());
    }

    @Transactional
    public SavedPaymentMethodDto addPaymentMethod(SavedPaymentMethodDto dto) {
        User user = getCurrentUser();
        SavedPaymentMethod spm = SavedPaymentMethod.builder()
                .userId(user.getId())
                .brand(dto.getBrand() != null ? dto.getBrand() : "Visa")
                .last4(dto.getLast4() != null ? dto.getLast4() : "1234")
                .holderName(dto.getHolderName() != null ? dto.getHolderName() : user.getFullName())
                .expiry(dto.getExpiry() != null ? dto.getExpiry() : "12/28")
                .isDefault(dto.isDefault())
                .pendingBookingId(dto.getPendingBookingId())
                .build();

        paymentMethodRepository.save(spm);
        return mapToPaymentMethodDto(spm);
    }

    @Transactional
    public void setDefaultPaymentMethod(Long id) {
        User user = getCurrentUser();
        List<SavedPaymentMethod> list = paymentMethodRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        for (SavedPaymentMethod m : list) {
            m.setDefault(m.getId().equals(id));
        }
        paymentMethodRepository.saveAll(list);
    }

    @Transactional
    public void removePaymentMethod(Long id) {
        User user = getCurrentUser();
        paymentMethodRepository.findByIdAndUserId(id, user.getId())
                .ifPresent(paymentMethodRepository::delete);
    }

    @Transactional
    public LoyaltyDto getLoyalty() {
        User user = getCurrentUser();
        int points = user.getLoyaltyPoints();

        String tier = "BRONZE";
        int nextTierPoints = 1000 - points;
        if (points >= 5000) {
            tier = "DIAMOND";
            nextTierPoints = 0;
        } else if (points >= 2000) {
            tier = "GOLD";
            nextTierPoints = 5000 - points;
        } else if (points >= 500) {
            tier = "SILVER";
            nextTierPoints = 2000 - points;
        }

        List<LoyaltyDto.TierBenefitDto> tierBenefits = List.of(
                new LoyaltyDto.TierBenefitDto("BRONZE", "Hạng Đồng", 0,
                        List.of("Tích lũy 1 điểm mỗi 10.000₫", "Ưu đãi giá độc quyền thành viên")),
                new LoyaltyDto.TierBenefitDto("SILVER", "Hạng Bạc", 500,
                        List.of("Giảm thêm 5% tất cả phòng", "Nhận phòng sớm từ 13:00")),
                new LoyaltyDto.TierBenefitDto("GOLD", "Hạng Vàng", 2000,
                        List.of("Giảm thêm 10% tất cả phòng", "Miễn phí bữa sáng cho 2 khách", "Trả phòng muộn tới 14:00")),
                new LoyaltyDto.TierBenefitDto("DIAMOND", "Hạng Kim Cương", 5000,
                        List.of("Giảm thêm 15% tất cả phòng", "Nâng hạng phòng miễn phí", "Đưa đón sân bay 1 chiều"))
        );

        List<LoyaltyDto.PointHistoryDto> pointHistory = pointHistoryRepository
                .findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(ph -> LoyaltyDto.PointHistoryDto.builder()
                        .id(String.valueOf(ph.getId()))
                        .date(ph.getCreatedAt() != null ? ph.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) : LocalDate.now().toString())
                        .reason(ph.getReason())
                        .points(ph.getPoints())
                        .bookingCode(ph.getBookingCode() != null ? ph.getBookingCode() : "—")
                        .build())
                .collect(Collectors.toList());

        List<LoyaltyDto.RewardVoucherDto> rewardVouchers = List.of(
                new LoyaltyDto.RewardVoucherDto("v-1", "Voucher giảm 50.000₫", "Đơn từ 1.000.000₫", 200, "2026-12-31", BigDecimal.valueOf(50000)),
                new LoyaltyDto.RewardVoucherDto("v-2", "Voucher giảm 150.000₫", "Đơn từ 2.000.000₫", 500, "2026-12-31", BigDecimal.valueOf(150000)),
                new LoyaltyDto.RewardVoucherDto("v-3", "Voucher giảm 300.000₫", "Đơn từ 3.500.000₫", 1000, "2026-12-31", BigDecimal.valueOf(300000))
        );

        List<LoyaltyDto.MyVoucherDto> myVouchers = new ArrayList<>(
                voucherRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                        .stream().map(v -> LoyaltyDto.MyVoucherDto.builder()
                                .code(v.getCode())
                                .name(v.getName())
                                .expiresAt(v.getExpiresAt() != null ? v.getExpiresAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) : "2026-12-31")
                                .status(v.getStatus())
                                .build())
                        .collect(Collectors.toList())
        );
        for (PromotionVoucher pv : getActivePlatformVouchers()) {
            myVouchers.add(LoyaltyDto.MyVoucherDto.builder()
                    .code(pv.getCode())
                    .name(pv.getName())
                    .expiresAt(pv.getEndDate() != null ? pv.getEndDate().toString() : "2026-12-31")
                    .status("ACTIVE")
                    .build());
        }

        return LoyaltyDto.builder()
                .points(points)
                .tier(tier)
                .nextTierPoints(Math.max(0, nextTierPoints))
                .tierBenefits(tierBenefits)
                .pointHistory(pointHistory)
                .vouchers(rewardVouchers)
                .myVouchers(myVouchers)
                .build();
    }

    @Transactional
    public void redeemVoucher(String voucherId) {
        User user = getCurrentUser();
        int pointsNeeded = "v-3".equals(voucherId) ? 1000 : "v-2".equals(voucherId) ? 500 : 200;
        BigDecimal discount = "v-3".equals(voucherId) ? BigDecimal.valueOf(300000) : "v-2".equals(voucherId) ? BigDecimal.valueOf(150000) : BigDecimal.valueOf(50000);
        String name = "Voucher giảm " + discount.intValue() + "₫";

        if (user.getLoyaltyPoints() < pointsNeeded) {
            throw new IllegalArgumentException("Số điểm MeGo Club không đủ để đổi voucher này.");
        }

        user.setLoyaltyPoints(user.getLoyaltyPoints() - pointsNeeded);
        userRepository.save(user);

        String code = "MEGO-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        voucherRepository.save(CustomerVoucher.builder()
                .userId(user.getId())
                .code(code)
                .name(name)
                .discount(discount)
                .expiresAt(LocalDateTime.now().plusMonths(3))
                .status("ACTIVE")
                .build());

        pointHistoryRepository.save(PointHistory.builder()
                .userId(user.getId())
                .points(-pointsNeeded)
                .reason("Đổi " + name)
                .bookingCode("—")
                .build());
    }

    @Transactional(readOnly = true)
    public CustomerDataDto getCustomerData() {
        User user = getCurrentUser();
        CustomerProfileDto profile = mapToProfileDto(user);
        List<CustomerBookingDto> bookings = getBookings();
        List<WishlistDto> wishlist = getWishlist();
        List<SavedPaymentMethodDto> paymentMethods = getPaymentMethods();
        LoyaltyDto loyalty = getLoyalty();

        List<Map<String, Object>> promoCodes = new ArrayList<>();
        LocalDateTime nowDt = LocalDateTime.now();
        for (CustomerVoucher v : voucherRepository.findByUserIdOrderByCreatedAtDesc(user.getId())) {
            if ("ACTIVE".equalsIgnoreCase(v.getStatus()) && (v.getExpiresAt() == null || !v.getExpiresAt().isBefore(nowDt))) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("code", v.getCode());
                item.put("description", v.getName());
                item.put("discount", v.getDiscount() != null ? v.getDiscount().longValue() : 0L);
                item.put("discountType", "FIXED");
                item.put("minOrderAmount", 0L);
                item.put("maxDiscountAmount", 0L);
                item.put("scope", "PERSONAL");
                item.put("expiresAt", v.getExpiresAt() != null ? v.getExpiresAt().toLocalDate().toString() : "2026-12-31");
                item.put("usesLeft", 1);
                promoCodes.add(item);
            }
        }
        for (PromotionVoucher pv : getActivePlatformVouchers()) {
            int left = pv.getUsageLimit() != null ? Math.max(0, pv.getUsageLimit() - pv.getUsedCount()) : 99;
            long discountVal = pv.getValue() != null ? pv.getValue().longValue() : 0L;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", pv.getCode());
            item.put("description", pv.getName());
            item.put("discount", discountVal);
            item.put("discountType", pv.getType() != null ? pv.getType().name() : "FIXED");
            item.put("minOrderAmount", pv.getMinOrderAmount() != null ? pv.getMinOrderAmount().longValue() : 0L);
            item.put("maxDiscountAmount", pv.getMaxDiscount() != null ? pv.getMaxDiscount().longValue() : 0L);
            item.put("scope", pv.getScope() != null ? pv.getScope().name() : "PLATFORM");
            item.put("expiresAt", pv.getEndDate() != null ? pv.getEndDate().toString() : "2026-12-31");
            item.put("usesLeft", left);
            promoCodes.add(item);
        }

        Map<String, String> bankTransferInfo = Map.of(
                "bankName", "Ngân hàng TMCP Quân Đội (MB Bank)",
                "accountName", "CONG TY CP MEGO TRAVEL VIETNAM",
                "accountNumber", "0905888999999",
                "branch", "Chi nhánh Đà Nẵng"
        );

        return CustomerDataDto.builder()
                .customer(profile)
                .bookings(bookings)
                .wishlist(wishlist)
                .promoCodes(promoCodes)
                .savedPaymentMethods(paymentMethods)
                .vouchers(loyalty.getVouchers())
                .myVouchers(loyalty.getMyVouchers())
                .loyalty(loyalty)
                .bankTransferInfo(bankTransferInfo)
                .pricingConfig(getPricingConfig())
                .build();
    }

    public Map<String, Object> getPricingConfig() {
        return Map.of(
                "taxRate", bookingPricingCalculator.getTaxRate(),
                "serviceFeeRate", bookingPricingCalculator.getServiceFeeRate(),
                "holdMinutes", bookingPricingCalculator.getHoldMinutes()
        );
    }

    private List<PromotionVoucher> getActivePlatformVouchers() {
        LocalDate today = LocalDate.now();
        return promotionVoucherRepository.findAll().stream()
                .filter(v -> v.isActive()
                        && v.getScope() == VoucherScope.PLATFORM
                        && (v.getStartDate() == null || !today.isBefore(v.getStartDate()))
                        && (v.getEndDate() == null || !today.isAfter(v.getEndDate()))
                        && (v.getUsageLimit() == null || v.getUsedCount() < v.getUsageLimit()))
                .collect(Collectors.toList());
    }

    /** Đơn của chính người dùng (theo id hoặc mã đơn); đơn của người khác → 404 như không tồn tại. */
    private Booking findBookingByIdOrCode(String idOrCode, Long userId) {
        if (idOrCode == null || idOrCode.isBlank()) {
            throw new ResourceNotFoundException("Không tìm thấy đơn đặt phòng.");
        }
        String key = idOrCode.trim();
        if (key.matches("\\d{1,18}")) {
            Optional<Booking> byId = bookingRepository.findByIdAndUserId(Long.parseLong(key), userId);
            if (byId.isPresent()) return byId.get();
        }
        return bookingRepository.findByBookingCodeAndUserId(key, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt phòng."));
    }

    private CustomerProfileDto mapToProfileDto(User u) {
        return CustomerProfileDto.builder()
                .id(String.valueOf(u.getId()))
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phone(u.getPhone() != null ? u.getPhone() : "")
                .birthDate(u.getDateOfBirth() != null ? u.getDateOfBirth().toString() : "")
                .avatarUrl(u.getAvatarUrl() != null ? u.getAvatarUrl() : "")
                .gender(u.getGender() != null ? u.getGender() : "")
                .nationality(u.getNationality() != null ? u.getNationality() : "Việt Nam")
                .address(u.getAddress() != null ? u.getAddress() : "")
                .build();
    }

    private WishlistDto mapToWishlistDto(CustomerWishlist w) {
        return WishlistDto.builder()
                .id(String.valueOf(w.getId()))
                .hotelId(w.getHotelId())
                .name(w.getName())
                .location(w.getLocation())
                .stars(w.getStars())
                .rating(w.getRating())
                .priceFrom(w.getPriceFrom())
                .imageUrl(w.getImageUrl())
                .addedAt(w.getCreatedAt() != null ? w.getCreatedAt().toString() : LocalDate.now().toString())
                .build();
    }

    private SavedPaymentMethodDto mapToPaymentMethodDto(SavedPaymentMethod m) {
        return SavedPaymentMethodDto.builder()
                .id(String.valueOf(m.getId()))
                .brand(m.getBrand())
                .last4(m.getLast4())
                .holderName(m.getHolderName())
                .expiry(m.getExpiry())
                .isDefault(m.isDefault())
                .pendingBookingId(m.getPendingBookingId())
                .build();
    }

    private CustomerBookingDto mapToBookingDto(Booking b) {
        BigDecimal promoDiscount = promotionDiscountFor(b);
        BigDecimal pointsDisc = b.getPointsUsed() != null && b.getPointsUsed() > 0
                ? POINTS_DISCOUNT : BigDecimal.ZERO;
        BigDecimal feeRate = b.getServiceFeeRate() != null
                ? b.getServiceFeeRate()
                : bookingPricingCalculator.getServiceFeeRate();
        BigDecimal vatRate = b.getTaxRate() != null
                ? b.getTaxRate()
                : bookingPricingCalculator.getTaxRate();
        BookingPricingCalculator.PricingBreakdown breakdown = BookingPricingCalculator.calculate(
                b.getSubtotal(), promoDiscount, pointsDisc, feeRate, vatRate);
        BigDecimal discountedSub = b.getDiscountedSubtotal() != null ? b.getDiscountedSubtotal() : breakdown.giaSauGiam();
        BigDecimal fee = b.getServiceFee() != null ? b.getServiceFee() : breakdown.phiDichVu();
        BigDecimal vat = b.getTaxes() != null ? b.getTaxes() : breakdown.thueVAT();
        BigDecimal grandTotal = b.getTotal() != null ? b.getTotal() : breakdown.tongThanhToan();
        return CustomerBookingDto.builder()
                .id(String.valueOf(b.getId()))
                .bookingCode(b.getBookingCode())
                .status(b.getStatus().name())
                .createdAt(b.getCreatedAt() != null ? b.getCreatedAt().toString() : LocalDateTime.now().toString())
                .checkIn(b.getCheckInDate() != null ? b.getCheckInDate().toString() : "")
                .checkOut(b.getCheckOutDate() != null ? b.getCheckOutDate().toString() : "")
                .numberOfNights(b.getNumberOfNights())
                .numberOfRooms(b.getNumberOfRooms())
                .numberOfGuests(b.getNumberOfGuests())
                .hotelId(b.getHotelId())
                .hotelName(b.getHotelName())
                .hotelAddress(b.getHotelAddress())
                .hotelImageUrl(b.getHotelImageUrl())
                .roomName(b.getRoomName())
                .pricePerNight(b.getPricePerNight())
                .subtotal(b.getSubtotal())
                .discountedSubtotal(discountedSub)
                .serviceFee(fee)
                .taxes(vat)
                .discount(b.getDiscount())
                .promotionDiscount(promoDiscount)
                .pointsDiscount(pointsDisc)
                .total(grandTotal)
                .serviceFeeRate(feeRate)
                .taxRate(vatRate)
                .giaPhong(b.getSubtotal())
                .tienGiam(b.getDiscount())
                .giaSauGiam(discountedSub)
                .phiDichVu(fee)
                .thueVAT(vat)
                .tongThanhToan(grandTotal)
                .paymentMethod(b.getPaymentMethod())
                .paymentStatus(b.getPaymentStatus())
                .cancellationPolicy(b.getCancellationPolicy())
                // Kèm offset múi giờ (vd +07:00) để trình duyệt ở múi giờ khác vẫn tính đúng thời gian giữ phòng
                .holdUntil(b.getHoldUntil() != null ? b.getHoldUntil().atZone(java.time.ZoneId.systemDefault()).toOffsetDateTime().toString() : null)
                .reviewed(b.isReviewed())
                .contactName(b.getContactName())
                .contactEmail(b.getContactEmail())
                .contactPhone(b.getContactPhone())
                .guestName(b.getGuestName())
                .specialRequest(b.getSpecialRequest())
                .payAtHotel(b.isPayAtHotel())
                .paymentProofUrl(b.getPaymentProofUrl())
                .paymentProofAt(b.getPaymentProofAt() != null ? b.getPaymentProofAt().toString() : null)
                .paymentNote(b.getPaymentNote())
                .cancellationStatus(b.getCancellationStatus())
                .cancellationReason(b.getCancellationReason())
                .cancellationRequestedAt(b.getCancellationRequestedAt() != null ? b.getCancellationRequestedAt().toString() : null)
                .cancellationRefund(b.getCancellationRefund())
                .cancellationNote(b.getCancellationNote())
                .refundReference(b.getRefundReference())
                .refundCompletedAt(b.getRefundCompletedAt() != null ? b.getRefundCompletedAt().toString() : null)
                .build();
    }

    private static BigDecimal promotionDiscountFor(Booking booking) {
        BigDecimal discount = booking.getDiscount() != null ? booking.getDiscount() : BigDecimal.ZERO;
        if (booking.getPointsUsed() != null && booking.getPointsUsed() > 0) {
            discount = discount.subtract(POINTS_DISCOUNT);
        }
        return discount.max(BigDecimal.ZERO);
    }
}
