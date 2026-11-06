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
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.customer.internal.service.CustomerNotificationService;
import com.mego.backend.partner.internal.entity.PartnerNotification;
import com.mego.backend.partner.internal.repository.PartnerNotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
            if (auth.getDetails() instanceof Long userId) {
                Optional<User> byId = userRepository.findById(userId);
                if (byId.isPresent()) return byId.get();
            }
            String email = auth.getName();
            if (email != null) {
                Optional<User> userOpt = userRepository.findByEmail(email);
                if (userOpt.isPresent()) return userOpt.get();
            }
        }

        // Fallback sang tài khoản mẫu nếu request chưa có JWT hoặc đang test
        return userRepository.findByEmail("customer@mego.vn")
                .orElseGet(() -> userRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new IllegalStateException("Hệ thống chưa có tài khoản người dùng.")));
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

        if (!passwordEncoder.matches(req.getCurrentPassword(), user.getPasswordHash())) {
            // Cho phép mật khẩu demo "Mego@2026" nếu khớp
            if (!"Mego@2026".equals(req.getCurrentPassword())) {
                throw new IllegalArgumentException("Mật khẩu hiện tại chưa chính xác.");
            }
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

    @Transactional
    public CustomerBookingDto createBooking(CheckoutInputDto input) {
        User user = getCurrentUser();

        LocalDate checkIn = LocalDate.parse(input.getCheckIn());
        LocalDate checkOut = LocalDate.parse(input.getCheckOut());
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) nights = 1;

        int rooms = Math.max(1, input.getRooms());
        BigDecimal pricePerNight = input.getRoomPricePerNight() != null ? input.getRoomPricePerNight() : BigDecimal.valueOf(1450000);
        BigDecimal subtotal = pricePerNight.multiply(BigDecimal.valueOf(nights * rooms));
        BigDecimal taxes = subtotal.multiply(BigDecimal.valueOf(0.10)).setScale(0, RoundingMode.HALF_UP);

        BigDecimal promoDiscount = BigDecimal.ZERO;
        if (input.getPromoCode() != null && !input.getPromoCode().isBlank()) {
            String promo = input.getPromoCode().trim().toUpperCase();
            if (promo.contains("MEGO") || promo.contains("SUMMER") || promo.contains("HE")) {
                promoDiscount = BigDecimal.valueOf(200000);
            }
        }

        BigDecimal pointsDiscount = BigDecimal.ZERO;
        if (Boolean.TRUE.equals(input.getUseMeGoPoints())) {
            if (user.getLoyaltyPoints() >= 500) {
                pointsDiscount = BigDecimal.valueOf(50000);
                user.setLoyaltyPoints(user.getLoyaltyPoints() - 500);
                userRepository.save(user);

                pointHistoryRepository.save(PointHistory.builder()
                        .userId(user.getId())
                        .points(-500)
                        .reason("Sử dụng MeGo Club Points khi đặt phòng")
                        .bookingCode("MEGO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .build());
            } else {
                throw new IllegalArgumentException("Bạn không đủ 500 điểm MeGo Club.");
            }
        }

        BigDecimal totalDiscount = promoDiscount.add(pointsDiscount);
        BigDecimal total = subtotal.add(taxes).subtract(totalDiscount);
        if (total.compareTo(BigDecimal.ZERO) < 0) total = BigDecimal.ZERO;

        String bookingCode = "MEGO-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime holdUntil = LocalDateTime.now().plusMinutes(10);

        // Chuẩn hóa: luôn lưu id số của khách sạn (trang khách gửi slug) để phía đối tác truy vấn được
        Hotel hotel = resolveBookingHotel(input.getHotelId());

        Booking booking = Booking.builder()
                .bookingCode(bookingCode)
                .userId(user.getId())
                .hotelId(String.valueOf(hotel.getId()))
                .hotelName(input.getHotelName() != null ? input.getHotelName() : hotel.getName())
                .hotelAddress(input.getHotelAddress() != null ? input.getHotelAddress() : "Đà Nẵng, Việt Nam")
                .hotelImageUrl(input.getHotelImageUrl() != null ? input.getHotelImageUrl() : "https://images.unsplash.com/photo-1566073771259-6a8506099945?auto=format&fit=crop&w=800&q=80")
                .roomTypeId(normalizeRoomTypeId(input.getRoomTypeId()))
                .roomName(input.getRoomName() != null ? input.getRoomName() : "Deluxe Room")
                .status(BookingStatus.PENDING_PAYMENT)
                .paymentStatus("UNPAID")
                .paymentMethod("Chưa chọn")
                .checkInDate(checkIn)
                .checkOutDate(checkOut)
                .numberOfNights((int) nights)
                .numberOfRooms(rooms)
                .numberOfGuests(input.getAdults() + input.getChildren())
                .pricePerNight(pricePerNight)
                .taxes(taxes)
                .discount(totalDiscount)
                .total(total)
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
        log.info("[CustomerService] Đã tạo booking mới: {} cho user: {}", bookingCode, user.getEmail());
        notifyOnBookingCreated(booking, user);
        return mapToBookingDto(booking);
    }

    @Transactional
    public CustomerBookingDto cancelBooking(String idOrCode) {
        User user = getCurrentUser();
        Booking booking = findBookingByIdOrCode(idOrCode, user.getId());

        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Trạng thái đơn đặt phòng không cho phép hủy.");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        if ("PAID".equalsIgnoreCase(booking.getPaymentStatus())) {
            booking.setPaymentStatus("REFUNDED");
        }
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

    @Transactional
    public CustomerBookingDto confirmPayment(String idOrCode, String paymentMethod) {
        User user = getCurrentUser();
        Booking booking = findBookingByIdOrCode(idOrCode, user.getId());

        if (booking.getHoldUntil() != null && booking.getHoldUntil().isBefore(LocalDateTime.now())) {
            booking.setStatus(BookingStatus.CANCELLED);
            bookingRepository.save(booking);
            throw new IllegalStateException("Thời gian giữ phòng tạm thời đã hết hạn.");
        }

        booking.setPaymentMethod(paymentMethod != null ? paymentMethod : "Thẻ ngân hàng");
        boolean isPayAtHotel = paymentMethod != null && paymentMethod.toLowerCase().contains("kh");
        boolean isBankTransfer = paymentMethod != null && paymentMethod.toLowerCase().contains("chuy");

        booking.setPaymentStatus(isPayAtHotel || isBankTransfer ? "PENDING" : "PAID");
        booking.setStatus(isPayAtHotel || "PAID".equals(booking.getPaymentStatus()) ? BookingStatus.CONFIRMED : BookingStatus.PENDING_PAYMENT);

        bookingRepository.save(booking);
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            outboxEventService.recordBookingConfirmed(
                    booking.getId(),
                    booking.getBookingCode(),
                    user.getId(),
                    parseHotelId(booking.getHotelId()),
                    parseHotelId(booking.getRoomTypeId()),
                    booking.getTotal()
            );
        }
        notifyOnPaymentConfirmed(booking, user);
        return mapToBookingDto(booking);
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
                    "Thanh toán thành công!",
                    "Thanh toán cho đơn đặt phòng #" + booking.getBookingCode() + " đã được xác nhận.",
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
                                .title("Thanh toán hoàn tất #" + booking.getBookingCode())
                                .description("Khách hàng đã thanh toán qua " + booking.getPaymentMethod() + ".")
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
        int rating = req.getRating() != null ? Math.max(1, Math.min(10, req.getRating())) : 10;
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
                BigDecimal currentAvg = hotel.getAvgRating() != null ? hotel.getAvgRating() : BigDecimal.valueOf(9.0);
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
        List<Review> list = reviewRepository.findByHotelIdAndStatusOrderByCreatedAtDesc(hotelId, ReviewStatus.VISIBLE);
        if (list.isEmpty()) {
            list = reviewRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);
        }
        return list.stream().map(this::mapToPublicReviewDto).collect(Collectors.toList());
    }

    private PublicReviewDto mapToPublicReviewDto(Review r) {
        String stayDate = r.getStayFrom() != null
                ? "Tháng " + r.getStayFrom().format(DateTimeFormatter.ofPattern("MM/yyyy"))
                : (r.getCreatedAt() != null ? "Tháng " + r.getCreatedAt().format(DateTimeFormatter.ofPattern("MM/yyyy")) : "Gần đây");

        String ratingText = r.getRating() >= 9 ? "Tuyệt vời" : (r.getRating() >= 8 ? "Rất tốt" : "Hài lòng");

        return PublicReviewDto.builder()
                .id(r.getId() != null ? String.valueOf(r.getId()) : "rev-1")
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

        List<LoyaltyDto.MyVoucherDto> myVouchers = voucherRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(v -> LoyaltyDto.MyVoucherDto.builder()
                        .code(v.getCode())
                        .name(v.getName())
                        .expiresAt(v.getExpiresAt() != null ? v.getExpiresAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) : "2026-12-31")
                        .status(v.getStatus())
                        .build())
                .collect(Collectors.toList());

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

        List<Map<String, Object>> promoCodes = List.of(
                Map.of("code", "MEGO2026", "description", "Giảm 100.000₫ cho thành viên mới", "minValue", 1000000, "discount", 100000, "expiresAt", "2026-12-31", "usesLeft", 5),
                Map.of("code", "SUMMER200", "description", "Giảm 200.000₫ kỳ nghỉ hè", "minValue", 2000000, "discount", 200000, "expiresAt", "2026-08-31", "usesLeft", 2)
        );

        Map<String, String> bankTransferInfo = Map.of(
                "bankName", "Ngân hàng TMCP Quân Đội (MB Bank)",
                "accountName", "CONG TY CP MEGO TRAVEL VIETNAM",
                "accountNumber", "0905888999999",
                "branch", "Chi nhánh Đà Nẵng"
        );

        Map<String, Object> pricingConfig = Map.of(
                "taxRate", 0.1,
                "serviceFeeRate", 0,
                "holdMinutes", 10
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
                .pricingConfig(pricingConfig)
                .build();
    }

    private Booking findBookingByIdOrCode(String idOrCode, Long userId) {
        try {
            Long numericId = Long.parseLong(idOrCode);
            Optional<Booking> byId = bookingRepository.findByIdAndUserId(numericId, userId);
            if (byId.isPresent()) return byId.get();
        } catch (NumberFormatException ignored) {}

        return bookingRepository.findByBookingCodeAndUserId(idOrCode, userId)
                .or(() -> bookingRepository.findByBookingCode(idOrCode))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn đặt phòng."));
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
                .taxes(b.getTaxes())
                .discount(b.getDiscount())
                .total(b.getTotal())
                .paymentMethod(b.getPaymentMethod())
                .paymentStatus(b.getPaymentStatus())
                .cancellationPolicy(b.getCancellationPolicy())
                .holdUntil(b.getHoldUntil() != null ? b.getHoldUntil().toString() : null)
                .reviewed(b.isReviewed())
                .contactName(b.getContactName())
                .contactEmail(b.getContactEmail())
                .contactPhone(b.getContactPhone())
                .guestName(b.getGuestName())
                .specialRequest(b.getSpecialRequest())
                .payAtHotel(b.isPayAtHotel())
                .build();
    }
}
