package com.mego.backend;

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
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.partner.internal.service.PartnerFinanceService;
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
import java.util.UUID;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Đồng bộ thông báo giữa các bên: khi khách / khách sạn / admin thực hiện một bước, bên còn lại phải thấy
 * thông báo trong chuông của mình (thông báo cũ và thông báo v2 được gộp chung).
 */
@SpringBootTest
class NotificationSyncIntegrationTest {

    @Autowired private WebApplicationContext ctx;
    @Autowired private JwtProvider jwt;
    @Autowired private UserRepository users;
    @Autowired private PartnerProfileRepository profiles;
    @Autowired private DestinationRepository dests;
    @Autowired private HotelRepository hotels;
    @Autowired private RoomTypeRepository roomTypes;
    @Autowired private RoomRepository rooms;
    @Autowired private PartnerFinanceService financeService;

    private MockMvc mvc;
    private final ObjectMapper om = new ObjectMapper();
    private String customerToken;
    private String partnerToken;
    private String adminToken;
    private Hotel hotel;
    private RoomType roomType;
    private Room room;
    private PartnerProfile profile;

    private User user(String prefix, String suffix, RoleName role) {
        return users.save(User.builder().email(prefix + "-" + suffix + "@mego.vn").passwordHash("x").fullName(prefix)
                .phone("0901111222").role(role).status(UserStatus.ACTIVE).emailVerified(true).build());
    }

    private String tokenFor(User u) {
        var auth = new UsernamePasswordAuthenticationToken(u.getEmail(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
        return jwt.generateToken(auth, u.getId(), u.getRole().name());
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(ctx).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        String s = UUID.randomUUID().toString().substring(0, 6);
        User customer = user("cust", s, RoleName.CUSTOMER);
        User partner = user("partner", s, RoleName.PARTNER);
        User admin = user("admin", s, RoleName.ADMIN);
        profile = profiles.save(PartnerProfile.builder().userId(partner.getId()).businessName("KS " + s)
                .approvalStatus(PartnerApprovalStatus.APPROVED)
                .bankName("Vietcombank").bankAccountNumber("0123456789").bankAccountHolder("NGUYEN VAN A").build());
        Destination d = dests.save(Destination.builder().name("Hue " + s).slug("hue-" + s).build());
        hotel = hotels.save(Hotel.builder().partnerProfileId(profile.getId()).destination(d).name("Hue Palace " + s)
                .slug("hp-" + s).address("1 Le Loi").starRating(4).approvalStatus(ApprovalStatus.APPROVED).active(true).build());
        roomType = roomTypes.save(RoomType.builder().hotelId(hotel.getId()).name("Deluxe").maxAdults(2).maxChildren(1)
                .basePrice(BigDecimal.valueOf(1000000)).totalRooms(5).active(true).build());
        room = rooms.save(Room.builder().roomType(roomType).roomNumber("101").floor(1).build());
        customerToken = tokenFor(customer);
        partnerToken = tokenFor(partner);
        adminToken = tokenFor(admin);
    }

    private JsonNode json(String path, String token) throws Exception {
        MvcResult r = mvc.perform(get(path).header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andReturn();
        return om.readTree(r.getResponse().getContentAsString());
    }

    private JsonNode find(JsonNode list, String title) {
        for (JsonNode n : list) if (title.equals(n.path("title").asText())) return n;
        return null;
    }

    private void assertHas(String who, JsonNode list, String title) {
        assertThat(find(list, title)).as("%s phải thấy thông báo \"%s\" nhưng chỉ có %s", who, title, list).isNotNull();
    }

    private JsonNode customerBell() throws Exception { return json("/api/customer/notifications", customerToken); }
    private JsonNode partnerBell() throws Exception { return json("/api/partner/notifications?hotelId=" + hotel.getId(), partnerToken); }
    private JsonNode adminBell() throws Exception { return json("/api/admin/notifications", adminToken); }

    private JsonNode bookAndPay(int daysAhead) throws Exception {
        LocalDate in = LocalDate.now().plusDays(daysAhead);
        MvcResult created = mvc.perform(post("/api/customer/bookings/bank-transfer").header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Khach","guestPhone":"0901111222","useMeGoPoints":false}
                                """.formatted(hotel.getId(), roomType.getId(), in, in.plusDays(2))))
                .andExpect(status().isOk()).andReturn();
        JsonNode booking = om.readTree(created.getResponse().getContentAsString());
        mvc.perform(post("/api/customer/bookings/{id}/claim-transfer", booking.get("id").asLong())
                .header("Authorization", "Bearer " + customerToken)).andExpect(status().isOk());
        return booking;
    }

    @Test
    void refundChainNotifiesEveryParty() throws Exception {
        long id = bookAndPay(20).get("id").asLong();

        // Khách trả tiền vào MeGo → khách và khách sạn đều thấy trên chuông (trước đây chỉ nằm ở bảng v2 không ai đọc)
        assertHas("Khách", customerBell(), "Đặt phòng thành công");
        JsonNode paid = find(partnerBell(), "Đơn mới đã thanh toán qua MeGo");
        assertThat(paid).as("Khách sạn phải thấy đơn mới đã thanh toán").isNotNull();
        assertThat(paid.get("to").asText()).isEqualTo("/partner/bookings/" + id);
        assertThat(paid.get("unread").asBoolean()).isTrue();
        assertThat(paid.get("id").asText()).startsWith("u-");

        // Khách yêu cầu hủy → khách sạn thấy yêu cầu, khách thấy xác nhận đã gửi
        mvc.perform(post("/api/customer/bookings/{id}/cancel-flow", id).header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Đổi lịch\"}")).andExpect(status().isOk());
        JsonNode request = find(partnerBell(), "Khách yêu cầu hủy đơn");
        assertThat(request).as("Khách sạn phải thấy yêu cầu hủy").isNotNull();
        assertThat(request.get("to").asText()).isEqualTo("/partner/cancellations");
        assertHas("Khách", customerBell(), "Đã gửi yêu cầu hủy phòng");

        // Khách sạn duyệt hủy, nhập số hoàn → khách được báo, admin có khoản cần hoàn
        mvc.perform(post("/api/partner/bookings/{id}/cancellation/approve", id).header("Authorization", "Bearer " + partnerToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"refundAmount\":1000000,\"note\":\"ok\"}")).andExpect(status().isOk());
        assertHas("Khách", customerBell(), "Yêu cầu hủy phòng đã được duyệt");
        assertHas("Admin", adminBell(), "Có khoản cần hoàn tiền cho khách");

        // Admin hoàn tiền xong → khách được báo, khách sạn cũng được báo để đối soát
        mvc.perform(post("/api/admin/refunds/{id}/complete", id).header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"referenceCode\":\"FT-9\"}")).andExpect(status().isOk());
        assertHas("Khách", customerBell(), "MeGo đã hoàn tiền cho bạn");
        assertHas("Khách sạn", partnerBell(), "MeGo đã hoàn tiền cho khách");
    }

    @Test
    void cancellationRejectionAndStayLifecycleNotifyTheCustomer() throws Exception {
        long id = bookAndPay(30).get("id").asLong();
        mvc.perform(post("/api/customer/bookings/{id}/cancel-flow", id).header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/partner/bookings/{id}/cancellation/reject", id).header("Authorization", "Bearer " + partnerToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Không hoàn được\"}")).andExpect(status().isOk());
        assertHas("Khách", customerBell(), "Yêu cầu hủy phòng bị từ chối");

        long stay = bookAndPay(40).get("id").asLong();
        mvc.perform(post("/api/partner/bookings/{id}/check-in", stay).header("Authorization", "Bearer " + partnerToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"roomId\":" + room.getId() + "}")).andExpect(status().isOk());
        JsonNode checkedIn = find(customerBell(), "Bạn đã nhận phòng");
        assertThat(checkedIn).as("Khách phải được báo khi nhận phòng").isNotNull();
        assertThat(checkedIn.get("content").asText()).contains("101");

        mvc.perform(post("/api/partner/bookings/{id}/check-out", stay).header("Authorization", "Bearer " + partnerToken)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
        assertHas("Khách", customerBell(), "Cảm ơn bạn đã lưu trú");

        // MeGo tự chuyển tiền cho khách sạn sau khi khách trả phòng → khách sạn được báo
        assertThat(financeService.autoPayout(profile.getId())).as("Phải có khoản MeGo chuyển cho khách sạn").isPresent();
        JsonNode payout = find(partnerBell(), "MeGo đã chuyển tiền về tài khoản của bạn");
        assertThat(payout).as("Khách sạn phải được báo khi MeGo chuyển tiền").isNotNull();
        assertThat(payout.get("to").asText()).isEqualTo("/partner/payouts");
    }

    @Test
    void adminHotelDecisionNotifiesPartnerAndReadStateWorksAcrossBothStores() throws Exception {
        // Đánh dấu đã đọc thông báo v2 qua id "u-…" ở chuông của khách
        bookAndPay(50);
        JsonNode item = find(customerBell(), "Đặt phòng thành công");
        assertThat(item).isNotNull();
        assertThat(item.get("isRead").asBoolean()).isFalse();
        mvc.perform(put("/api/customer/notifications/{id}/read", item.get("id").asText())
                .header("Authorization", "Bearer " + customerToken)).andExpect(status().isOk());
        assertThat(find(customerBell(), "Đặt phòng thành công").get("isRead").asBoolean()).isTrue();

        // Id lạ → 404 chứ không phải lỗi 500
        mvc.perform(put("/api/customer/notifications/{id}/read", "u-abc").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/admin/hotels/{id}/status", hotel.getId()).header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"REJECTED\",\"reason\":\"Thiếu giấy phép\"}"))
                .andExpect(status().isOk());
        JsonNode decision = find(partnerBell(), "Hồ sơ khách sạn bị từ chối");
        assertThat(decision).as("Khách sạn phải được báo khi admin từ chối hồ sơ").isNotNull();
        assertThat(decision.get("description").asText()).contains("Thiếu giấy phép");
        assertThat(decision.get("to").asText()).isEqualTo("/partner/hotel");
    }
}
