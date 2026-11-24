package com.mego.backend.partner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.DestinationRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.internal.domain.RoomStatus;
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sơ đồ phòng (có khách / trống) và tài khoản nhận tiền do chủ khách sạn tự sửa. */
@SpringBootTest
class PartnerRoomBoardIntegrationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Autowired private JwtProvider jwtProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private PartnerProfileRepository partnerProfileRepository;
    @Autowired private DestinationRepository destinationRepository;
    @Autowired private HotelRepository hotelRepository;
    @Autowired private RoomTypeRepository roomTypeRepository;
    @Autowired private RoomRepository roomRepository;

    private Hotel hotel;
    private RoomType roomType;
    private Room room101;
    private Room room102;
    private String customerToken;
    private String partnerToken;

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

        PartnerProfile profile = partnerProfileRepository.save(PartnerProfile.builder()
                .userId(partner.getId()).businessName("KS " + suffix).approvalStatus(PartnerApprovalStatus.APPROVED).build());
        Destination dest = destinationRepository.save(Destination.builder().name("Hue " + suffix).slug("hue-" + suffix).build());
        hotel = hotelRepository.save(Hotel.builder().partnerProfileId(profile.getId()).destination(dest).name("Hue Palace " + suffix)
                .slug("hue-palace-" + suffix).address("1 Le Loi").starRating(4).approvalStatus(ApprovalStatus.APPROVED).active(true).build());
        roomType = roomTypeRepository.save(RoomType.builder().hotelId(hotel.getId()).name("Deluxe").maxAdults(2).maxChildren(1)
                .basePrice(BigDecimal.valueOf(1000000)).totalRooms(5).active(true).build());
        room101 = roomRepository.save(Room.builder().roomType(roomType).roomNumber("101").floor(1).build());
        room102 = roomRepository.save(Room.builder().roomType(roomType).roomNumber("102").floor(1).build());

        customerToken = tokenFor(customer);
        partnerToken = tokenFor(partner);
    }

    private JsonNode boardEntry(String roomNumber) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/partner/hotels/{id}/room-board", hotel.getId())
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk()).andReturn();
        for (JsonNode n : objectMapper.readTree(result.getResponse().getContentAsString())) {
            if (roomNumber.equals(n.get("roomNumber").asText())) return n;
        }
        throw new AssertionError("Không thấy phòng " + roomNumber + " trên sơ đồ");
    }

    @Test
    void roomBoardShowsGuestWhileCheckedInAndFrontDeskCanMarkRoomReadyAfterCheckout() throws Exception {
        // Ban đầu cả hai phòng trống, chưa có khách
        JsonNode before = boardEntry("101");
        assertThat(before.get("status").asText()).isEqualTo("AVAILABLE");
        assertThat(before.get("bookingCode").isNull()).isTrue();
        assertThat(before.get("roomTypeName").asText()).isEqualTo("Deluxe");

        // Khách đặt, thanh toán vào MeGo, khách sạn nhận phòng vào phòng 101
        LocalDate checkIn = LocalDate.now().plusDays(20);
        MvcResult created = mockMvc.perform(post("/api/customer/bookings/bank-transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Nguyen Van A","guestPhone":"0901111222","useMeGoPoints":false}
                                """.formatted(hotel.getId(), roomType.getId(), checkIn, checkIn.plusDays(2))))
                .andExpect(status().isOk()).andReturn();
        JsonNode booking = objectMapper.readTree(created.getResponse().getContentAsString());
        long id = booking.get("id").asLong();
        String code = booking.get("bookingCode").asText();
        mockMvc.perform(post("/api/customer/bookings/{id}/claim-transfer", id).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/partner/bookings/{id}/check-in", id)
                        .header("Authorization", "Bearer " + partnerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + room101.getId() + "}"))
                .andExpect(status().isOk());

        // Sơ đồ: 101 có khách (kèm tên khách, mã đơn, ngày trả), 102 vẫn trống
        JsonNode occupied = boardEntry("101");
        assertThat(occupied.get("status").asText()).isEqualTo("OCCUPIED");
        assertThat(occupied.get("bookingCode").asText()).isEqualTo(code);
        assertThat(occupied.get("guestName").asText()).isEqualTo("Nguyen Van A");
        assertThat(occupied.get("checkOut").asText()).isEqualTo(checkIn.plusDays(2).toString());
        assertThat(boardEntry("102").get("status").asText()).isEqualTo("AVAILABLE");

        // Phòng đang có khách thì không đổi trạng thái được; "Có khách" cũng không đặt tay được
        mockMvc.perform(patch("/api/partner/rooms/{id}/status", room101.getId())
                        .header("Authorization", "Bearer " + partnerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"AVAILABLE\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/partner/rooms/{id}/status", room102.getId())
                        .header("Authorization", "Bearer " + partnerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OCCUPIED\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/partner/rooms/{id}/status", room102.getId())
                        .header("Authorization", "Bearer " + partnerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BAN_GI_DO\"}"))
                .andExpect(status().isBadRequest());

        // Trả phòng → phòng chuyển "Đang dọn", dọn xong lễ tân bấm "Sẵn sàng"
        mockMvc.perform(post("/api/partner/bookings/{id}/check-out", id)
                        .header("Authorization", "Bearer " + partnerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        JsonNode cleaning = boardEntry("101");
        assertThat(cleaning.get("status").asText()).isEqualTo("CLEANING");
        assertThat(cleaning.get("bookingCode").isNull()).isTrue();

        mockMvc.perform(patch("/api/partner/rooms/{id}/status", room101.getId())
                        .header("Authorization", "Bearer " + partnerToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"AVAILABLE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AVAILABLE"));
        assertThat(roomRepository.findById(room101.getId()).orElseThrow().getStatus()).isEqualTo(RoomStatus.AVAILABLE);

        // Người ngoài (khách) không xem được sơ đồ phòng của khách sạn
        mockMvc.perform(get("/api/partner/hotels/{id}/room-board", hotel.getId()).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerEditsPayoutAccountWithValidationAndNormalization() throws Exception {
        // Chưa khai báo tài khoản
        mockMvc.perform(get("/api/partner/payout-account").header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bankAccountNumber").doesNotExist());

        // Sai dữ liệu → 400 (số tài khoản có chữ, thiếu tên chủ tài khoản)
        mockMvc.perform(put("/api/partner/payout-account").header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bankName\":\"Vietcombank\",\"bankAccountNumber\":\"12ab\",\"bankAccountHolder\":\"CONG TY A\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/partner/payout-account").header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bankName\":\"Vietcombank\",\"bankAccountNumber\":\"0071000123456\",\"bankAccountHolder\":\" \"}"))
                .andExpect(status().isBadRequest());

        // Hợp lệ: bỏ khoảng trắng trong số tài khoản, tên chủ tài khoản viết hoa
        mockMvc.perform(put("/api/partner/payout-account").header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bankName\":\"Vietcombank\",\"bankAccountNumber\":\"0071 0001 23456\",\"bankAccountHolder\":\"cong ty  nghi duong\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bankAccountNumber").value("0071000123456"))
                .andExpect(jsonPath("$.bankAccountHolder").value("CONG TY NGHI DUONG"));
        mockMvc.perform(get("/api/partner/wallet").header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.bankName").value("Vietcombank"))
                .andExpect(jsonPath("$.account.bankAccountNumber").value("0071000123456"));

        // Khách không đổi được tài khoản nhận tiền của đối tác
        mockMvc.perform(put("/api/partner/payout-account").header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bankName\":\"ACB\",\"bankAccountNumber\":\"123456789\",\"bankAccountHolder\":\"KE XAU\"}"))
                .andExpect(status().isForbidden());
    }
}
