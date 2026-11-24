package com.mego.backend.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.DestinationRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.shared.security.JwtProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Chuỗi hoàn tiền đủ các bên: khách thanh toán vào MeGo → khách yêu cầu hủy → khách sạn nhập số hoàn
 * → khoản hoàn vào hàng đợi của admin → admin nhập mã tham chiếu → đơn thành "đã hoàn", khách thấy mã.
 */
@SpringBootTest
class AdminRefundFlowIntegrationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Autowired private JwtProvider jwtProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private PartnerProfileRepository partnerProfileRepository;
    @Autowired private DestinationRepository destinationRepository;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private RoomTypeRepository roomTypeRepository;
    @Autowired private BookingRepository bookingRepository;

    private Hotel hotel;
    private RoomType roomType;
    private String customerToken;
    private String partnerToken;
    private String adminToken;

    private User user(String prefix, String suffix, RoleName role) {
        return userRepository.save(User.builder()
                .email(prefix + "-" + suffix + "@mego.vn")
                .passwordHash("encoded-pass")
                .fullName(prefix)
                .phone("0901111222")
                .role(role)
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .build());
    }

    private String tokenFor(User u) {
        var auth = new UsernamePasswordAuthenticationToken(u.getEmail(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
        return jwtProvider.generateToken(auth, u.getId(), u.getRole().name());
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        User customer = user("cust", suffix, RoleName.CUSTOMER);
        User partner = user("partner", suffix, RoleName.PARTNER);
        User admin = user("admin", suffix, RoleName.ADMIN);

        PartnerProfile profile = partnerProfileRepository.save(PartnerProfile.builder()
                .userId(partner.getId()).businessName("KS " + suffix).approvalStatus(PartnerApprovalStatus.APPROVED).build());
        Destination dest = destinationRepository.save(Destination.builder().name("Hue " + suffix).slug("hue-" + suffix).build());
        hotel = hotelRepository.save(Hotel.builder().partnerProfileId(profile.getId()).destination(dest).name("Hue Palace " + suffix)
                .slug("hue-palace-" + suffix).address("1 Le Loi").starRating(4).approvalStatus(ApprovalStatus.APPROVED).active(true).build());
        roomType = roomTypeRepository.save(RoomType.builder().hotelId(hotel.getId()).name("Deluxe").maxAdults(2).maxChildren(1)
                .basePrice(BigDecimal.valueOf(1000000)).totalRooms(5).active(true).build());

        customerToken = tokenFor(customer);
        partnerToken = tokenFor(partner);
        adminToken = tokenFor(admin);
    }

    @Test
    void paidOrderCancelledByHotelEntersAdminRefundQueueAndIsClosedWithReference() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(20);
        MvcResult created = mockMvc.perform(post("/api/customer/bookings/bank-transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Khach","guestPhone":"0901111222","useMeGoPoints":false}
                                """.formatted(hotel.getId(), roomType.getId(), checkIn, checkIn.plusDays(2))))
                .andExpect(status().isOk()).andReturn();
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        String code = objectMapper.readTree(created.getResponse().getContentAsString()).get("bookingCode").asText();

        // Khách thanh toán vào MeGo → xác nhận ngay
        mockMvc.perform(post("/api/customer/bookings/{id}/claim-transfer", id).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("PAID"));

        // Khách yêu cầu hủy → chờ khách sạn
        mockMvc.perform(post("/api/customer/bookings/{id}/cancel-flow", id)
                        .header("Authorization", "Bearer " + customerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Đổi lịch\"}"))
                .andExpect(status().isOk());

        // Chưa duyệt thì chưa có khoản hoàn nào trong hàng đợi
        mockMvc.perform(get("/api/admin/refunds").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.bookingCode=='" + code + "')]").isEmpty());

        // Khách sạn nhập số tiền hoàn 1.000.000 → khoản hoàn chờ MeGo
        mockMvc.perform(post("/api/partner/bookings/{id}/cancellation/approve", id)
                        .header("Authorization", "Bearer " + partnerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refundAmount\":1000000,\"note\":\"Hoàn một phần\"}"))
                .andExpect(status().isOk());
        assertThat(bookingRepository.findById(id).orElseThrow().getPaymentStatus()).isEqualTo("REFUNDING");

        // Chỉ admin xem / xử lý được hàng đợi hoàn tiền
        mockMvc.perform(get("/api/admin/refunds").header("Authorization", "Bearer " + customerToken)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/refunds").header("Authorization", "Bearer " + partnerToken)).andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/refunds?status=PENDING").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.bookingCode=='" + code + "')].status").value("PENDING"))
                .andExpect(jsonPath("$[?(@.bookingCode=='" + code + "')].refundAmount").value(1000000.0));

        // Thiếu mã tham chiếu → 400
        mockMvc.perform(post("/api/admin/refunds/{id}/complete", id).header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"referenceCode\":\"  \"}"))
                .andExpect(status().isBadRequest());

        // Admin đã chuyển tiền cho khách → đóng khoản hoàn
        mockMvc.perform(post("/api/admin/refunds/{id}/complete", id).header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"referenceCode\":\"FT-TEST-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.referenceCode").value("FT-TEST-1"));

        Booking done = bookingRepository.findById(id).orElseThrow();
        assertThat(done.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(done.getPaymentStatus()).isEqualTo("PARTIALLY_REFUNDED"); // hoàn 1.000.000 < đã trả
        assertThat(done.getRefundReference()).isEqualTo("FT-TEST-1");
        assertThat(done.getRefundCompletedAt()).isNotNull();

        // Hoàn lần hai → 400; khách thấy mã tham chiếu
        mockMvc.perform(post("/api/admin/refunds/{id}/complete", id).header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"referenceCode\":\"FT-TEST-2\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/refunds?status=DONE").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.bookingCode=='" + code + "')].referenceCode").value("FT-TEST-1"));
        mockMvc.perform(get("/api/customer/bookings/{code}", code).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PARTIALLY_REFUNDED"))
                .andExpect(jsonPath("$.refundReference").value("FT-TEST-1"));
    }
}
