package com.mego.backend.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.customer.internal.service.BookingHoldExpiryJob;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.DestinationRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.entity.HotelPaymentAccount;
import com.mego.backend.payment.internal.repository.HotelPaymentAccountRepository;
import com.mego.backend.payment.internal.repository.PaymentReportRepository;
import com.mego.backend.payment.internal.repository.PaymentRequestRepository;
import com.mego.backend.payment.internal.repository.UnifiedNotificationRepository;
import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import com.mego.backend.shared.security.JwtProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class PaymentFlowIntegrationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Autowired private JwtProvider jwtProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private PartnerProfileRepository partnerProfileRepository;
    @Autowired private DestinationRepository destinationRepository;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private RoomTypeRepository roomTypeRepository;
    @Autowired private RoomInventoryRepository roomInventoryRepository;
    @Autowired private HotelPaymentAccountRepository paymentAccountRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRequestRepository paymentRequestRepository;
    @Autowired private PaymentReportRepository paymentReportRepository;
    @Autowired private UnifiedNotificationRepository notificationRepository;
    @Autowired private PromotionVoucherRepository voucherRepository;
    @Autowired private BookingHoldExpiryJob holdExpiryJob;

    private User customerUser;
    private User otherCustomerUser;
    private User partnerUser;
    private User adminUser;
    private Hotel hotel;
    private RoomType roomType;
    private String customerToken;
    private String otherCustomerToken;
    private String partnerToken;
    private String adminToken;

    @BeforeEach
    void setUpData() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        customerUser = userRepository.save(User.builder()
                .email("cust-" + suffix + "@mego.vn")
                .passwordHash("encoded-pass")
                .fullName("Nguyen Van Khach")
                .phone("0901111222")
                .role(RoleName.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .build());

        otherCustomerUser = userRepository.save(User.builder()
                .email("other-" + suffix + "@mego.vn")
                .passwordHash("encoded-pass")
                .fullName("Tran Van Khac")
                .role(RoleName.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .build());

        partnerUser = userRepository.save(User.builder()
                .email("partner-" + suffix + "@mego.vn")
                .passwordHash("encoded-pass")
                .fullName("Chu Khach San")
                .role(RoleName.PARTNER)
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .build());

        adminUser = userRepository.save(User.builder()
                .email("admin-" + suffix + "@mego.vn")
                .passwordHash("encoded-pass")
                .fullName("Admin MeGo")
                .role(RoleName.ADMIN)
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .build());

        PartnerProfile profile = partnerProfileRepository.save(PartnerProfile.builder()
                .userId(partnerUser.getId())
                .businessName("Cong ty KS " + suffix)
                .approvalStatus(PartnerApprovalStatus.APPROVED)
                .build());

        Destination dest = destinationRepository.save(Destination.builder()
                .name("Da Lat " + suffix)
                .slug("da-lat-" + suffix)
                .build());

        hotel = hotelRepository.save(Hotel.builder()
                .partnerProfileId(profile.getId())
                .destination(dest)
                .name("MeGo Horizon " + suffix)
                .slug("mego-horizon-" + suffix)
                .address("295 Hung Vuong")
                .starRating(4)
                .approvalStatus(ApprovalStatus.APPROVED)
                .active(true)
                .build());

        roomType = roomTypeRepository.save(RoomType.builder()
                .hotelId(hotel.getId())
                .name("Deluxe Twin")
                .maxAdults(2)
                .maxChildren(1)
                .basePrice(BigDecimal.valueOf(1000000))
                .totalRooms(5)
                .active(true)
                .build());

        paymentAccountRepository.save(HotelPaymentAccount.builder()
                .hotelId(hotel.getId())
                .bankCode("VCB")
                .bankName("Vietcombank")
                .accountNo("0123456789")
                .accountName("MEGO HORIZON")
                .build());

        customerToken = tokenFor(customerUser);
        otherCustomerToken = tokenFor(otherCustomerUser);
        partnerToken = tokenFor(partnerUser);
        adminToken = tokenFor(adminUser);
    }

    private String tokenFor(User user) {
        var auth = new UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
        );
        return jwtProvider.generateToken(auth, user.getId(), user.getRole().name());
    }

    @Test
    void fullHappyPath_bookingClaimPartnerConfirmAndNotifications() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(5);
        LocalDate checkOut = LocalDate.now().plusDays(7);

        String promoCode = "SALE20_" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        voucherRepository.save(PromotionVoucher.builder()
                .hotelId(hotel.getId())
                .scope(VoucherScope.PARTNER)
                .name("Giam 20%")
                .code(promoCode)
                .type(VoucherType.PERCENT)
                .value(BigDecimal.valueOf(20))
                .maxDiscount(BigDecimal.valueOf(500000))
                .minNights(1)
                .startDate(LocalDate.now().minusDays(1))
                .endDate(LocalDate.now().plusDays(30))
                .usageLimit(10)
                .active(true)
                .build());

        // (e) Validate promo
        mockMvc.perform(post("/api/customer/promo/validate")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1}
                                """.formatted(promoCode, hotel.getId(), roomType.getId(), checkIn, checkOut)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.originalAmount").value(2000000))
                .andExpect(jsonPath("$.discountAmount").value(400000))
                .andExpect(jsonPath("$.finalAmount").value(1600000));

        // (a) Create bank-transfer booking
        MvcResult createRes = mockMvc.perform(post("/api/customer/bookings/bank-transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Nguyen Van Khach","guestPhone":"0901111222","promoCode":"%s"}
                                """.formatted(hotel.getId(), roomType.getId(), checkIn, checkOut, promoCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.totalAmount").value(1600000))
                .andExpect(jsonPath("$.holdExpiresAt").isNotEmpty())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createRes.getResponse().getContentAsString());
        long bookingId = createdJson.get("id").asLong();
        String bookingCode = createdJson.get("bookingCode").asText();

        // Payment info & VietQR
        mockMvc.perform(get("/api/customer/bookings/{id}/payment-info", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(1600000))
                .andExpect(jsonPath("$.transferContent").value(bookingCode))
                .andExpect(jsonPath("$.qrUrl").value(org.hamcrest.Matchers.containsString("https://img.vietqr.io/image/VCB-0123456789-compact2.png")));

        // Wrong customer cannot read payment info (404)
        mockMvc.perform(get("/api/customer/bookings/{id}/payment-info", bookingId)
                        .header("Authorization", "Bearer " + otherCustomerToken))
                .andExpect(status().isNotFound());

        // Claim transfer (and idempotency check on 2nd call)
        mockMvc.perform(post("/api/customer/bookings/{id}/claim-transfer", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PARTNER_CONFIRM"))
                .andExpect(jsonPath("$.paymentStatus").value("CLAIMED"));

        mockMvc.perform(post("/api/customer/bookings/{id}/claim-transfer", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PARTNER_CONFIRM"));

        assertThat(paymentRequestRepository.findByBookingIdAndStatusIn(bookingId,
                List.of(com.mego.backend.payment.internal.domain.PaymentRequestStatus.PENDING))).hasSize(1);

        // Partner lists payment requests & confirms
        MvcResult listReqRes = mockMvc.perform(get("/api/partner/payment-requests?status=PENDING")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode reqArr = objectMapper.readTree(listReqRes.getResponse().getContentAsString());
        long paymentRequestId = reqArr.get(0).get("id").asLong();

        mockMvc.perform(post("/api/partner/payment-requests/{id}/confirm", paymentRequestId)
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // (f) Double confirm returns 409 Conflict
        mockMvc.perform(post("/api/partner/payment-requests/{id}/confirm", paymentRequestId)
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.latestStatus").value("CONFIRMED"));

        // Customer received BOOKING_CONFIRMED notification
        mockMvc.perform(get("/api/customer/v2/notifications?unreadOnly=true")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("BOOKING_CONFIRMED"));
    }

    @Test
    void createBookingWithoutPaymentAccount_returns400() throws Exception {
        Hotel noBankHotel = hotelRepository.save(Hotel.builder()
                .partnerProfileId(hotel.getPartnerProfileId())
                .destination(hotel.getDestination())
                .name("No Bank Hotel")
                .slug("no-bank-" + UUID.randomUUID().toString().substring(0, 6))
                .starRating(3)
                .approvalStatus(ApprovalStatus.APPROVED)
                .active(true)
                .build());
        RoomType rt = roomTypeRepository.save(RoomType.builder()
                .hotelId(noBankHotel.getId())
                .name("Standard")
                .maxAdults(2)
                .maxChildren(0)
                .basePrice(BigDecimal.valueOf(500000))
                .totalRooms(3)
                .active(true)
                .build());

        LocalDate checkIn = LocalDate.now().plusDays(3);
        LocalDate checkOut = LocalDate.now().plusDays(4);

        mockMvc.perform(post("/api/customer/bookings/bank-transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Khach","guestPhone":"0901111222"}
                                """.formatted(noBankHotel.getId(), rt.getId(), checkIn, checkOut)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Khách sạn chưa hỗ trợ chuyển khoản"));
    }

    @Test
    void partnerRejectAndHoldExpiryReleaseInventory() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(10);
        LocalDate checkOut = LocalDate.now().plusDays(11);

        roomInventoryRepository.save(RoomInventory.builder()
                .roomType(roomType)
                .date(checkIn)
                .totalRooms(5)
                .availableRooms(5)
                .heldRooms(0)
                .version(0L)
                .build());

        // Create & claim -> partner rejects
        MvcResult createRes = mockMvc.perform(post("/api/customer/bookings/bank-transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Khach","guestPhone":"0901111222"}
                                """.formatted(hotel.getId(), roomType.getId(), checkIn, checkOut)))
                .andExpect(status().isOk())
                .andReturn();
        long bookingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/customer/bookings/{id}/claim-transfer", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        long reqId = paymentRequestRepository.findFirstByBookingIdOrderByCreatedAtDesc(bookingId).orElseThrow().getId();
        mockMvc.perform(post("/api/partner/payment-requests/{id}/reject", reqId)
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Chưa nhận được tiền"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        Booking rejected = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(rejected.getStatus()).isEqualTo(BookingStatus.REJECTED);
        RoomInventory invAfterReject = roomInventoryRepository.findByRoomTypeIdAndDateBetween(roomType.getId(), checkIn, checkOut).get(0);
        assertThat(invAfterReject.getAvailableRooms()).isEqualTo(5);

        // (c) Hold expiry job
        MvcResult expireRes = mockMvc.perform(post("/api/customer/bookings/bank-transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":2,"adults":2,"children":0,
                                 "guestName":"Khach","guestPhone":"0901111222"}
                                """.formatted(hotel.getId(), roomType.getId(), checkIn, checkOut)))
                .andExpect(status().isOk())
                .andReturn();
        long expireBookingId = objectMapper.readTree(expireRes.getResponse().getContentAsString()).get("id").asLong();
        Booking toExpire = bookingRepository.findById(expireBookingId).orElseThrow();
        toExpire.setHoldExpiresAt(LocalDateTime.now().minusMinutes(1));
        toExpire.setHoldUntil(LocalDateTime.now().minusMinutes(1));
        bookingRepository.save(toExpire);

        holdExpiryJob.releaseExpiredHolds();

        Booking expiredBooking = bookingRepository.findById(expireBookingId).orElseThrow();
        assertThat(expiredBooking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(expiredBooking.getCancelReason()).isEqualTo("Hết hạn thanh toán");
        RoomInventory invAfterExpire = roomInventoryRepository.findByRoomTypeIdAndDateBetween(roomType.getId(), checkIn, checkOut).get(0);
        assertThat(invAfterExpire.getAvailableRooms()).isEqualTo(5);
    }

    @Test
    void paymentDisputeAndAdminResolution_andRoleEnforcement() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(15);
        LocalDate checkOut = LocalDate.now().plusDays(16);

        MvcResult createRes = mockMvc.perform(post("/api/customer/bookings/bank-transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Khach","guestPhone":"0901111222"}
                                """.formatted(hotel.getId(), roomType.getId(), checkIn, checkOut)))
                .andExpect(status().isOk())
                .andReturn();
        long bookingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/customer/bookings/{id}/claim-transfer", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        // Before partnerRespondBy -> 400
        mockMvc.perform(multipart("/api/customer/bookings/{id}/payment-report", bookingId)
                        .param("description", "Tôi đã chuyển khoản nhưng chưa thấy xác nhận")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isBadRequest());

        // Force partnerRespondBy into the past
        Booking b = bookingRepository.findById(bookingId).orElseThrow();
        b.setPartnerRespondBy(LocalDateTime.now().minusMinutes(1));
        bookingRepository.save(b);

        MockMultipartFile receipt = new MockMultipartFile(
                "receipt", "bien-lai.png", "image/png", "fake-png-content".getBytes());

        MvcResult repRes = mockMvc.perform(multipart("/api/customer/bookings/{id}/payment-report", bookingId)
                        .file(receipt)
                        .param("description", "Đã chuyển khoản VCB thành công")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingStatus").value("PAYMENT_DISPUTED"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.evidenceUrl").value(org.hamcrest.Matchers.startsWith("/uploads/receipts/")))
                .andReturn();

        long reportId = objectMapper.readTree(repRes.getResponse().getContentAsString()).get("id").asLong();

        // (g) Role enforcement -> Customer/Partner calling Admin -> 403
        mockMvc.perform(get("/api/admin/payment-reports")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/payment-reports")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/partner/payment-requests")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Admin adds note, marks IN_PROGRESS, resolves CONFIRM_BOOKING
        mockMvc.perform(post("/api/admin/payment-reports/{id}/notes", reportId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"note":"Đang kiểm tra sao kê VCB"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/payment-reports/{id}/in-progress", reportId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(post("/api/admin/payment-reports/{id}/resolve", reportId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resolution":"CONFIRM_BOOKING","conclusion":"Đã xác nhận tiền về tài khoản khách sạn"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"));

        // (h) Customer cancels CONFIRMED (>3 days -> 100% refund)
        mockMvc.perform(post("/api/customer/bookings/{id}/cancel-flow", bookingId)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Đổi lịch công tác"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDING"))
                .andExpect(jsonPath("$.refundAmount").value(1000000));
    }
}
