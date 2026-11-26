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
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.PartnerStaff;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.partner.internal.repository.PartnerStaffRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Số liệu điều hành trên Tổng quan: khớp trang Doanh thu, đúng quyền, đủ 4 khối. */
@SpringBootTest
class PartnerDashboardInsightsIntegrationTest {

    @Autowired private WebApplicationContext ctx;
    @Autowired private JwtProvider jwt;
    @Autowired private UserRepository users;
    @Autowired private PartnerProfileRepository profiles;
    @Autowired private PartnerStaffRepository staffRepository;
    @Autowired private DestinationRepository dests;
    @Autowired private HotelRepository hotels;
    @Autowired private RoomTypeRepository roomTypes;
    @Autowired private RoomRepository rooms;

    private MockMvc mvc;
    private final ObjectMapper om = new ObjectMapper();
    private String customerToken;
    private String ownerToken;
    private String bookingOnlyStaffToken;
    private Hotel hotel;
    private RoomType roomType;
    private Room room;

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
        User owner = user("owner", s, RoleName.PARTNER);
        User staff = user("staff", s, RoleName.PARTNER_STAFF);
        PartnerProfile profile = profiles.save(PartnerProfile.builder().userId(owner.getId()).businessName("KS " + s)
                .approvalStatus(PartnerApprovalStatus.APPROVED).build());
        staffRepository.save(PartnerStaff.builder().partnerProfile(profile).userId(staff.getId()).position("RECEPTIONIST")
                .permissions(new ArrayList<>(List.of("BOOKING_VIEW"))).build());
        Destination d = dests.save(Destination.builder().name("Hue " + s).slug("hue-" + s).build());
        hotel = hotels.save(Hotel.builder().partnerProfileId(profile.getId()).destination(d).name("Hue Palace " + s)
                .slug("hp-" + s).address("1 Le Loi").starRating(4).approvalStatus(ApprovalStatus.APPROVED).active(true).build());
        roomType = roomTypes.save(RoomType.builder().hotelId(hotel.getId()).name("Deluxe").maxAdults(2).maxChildren(1)
                .basePrice(BigDecimal.valueOf(1000000)).totalRooms(5).active(true).build());
        room = rooms.save(Room.builder().roomType(roomType).roomNumber("101").floor(1).build());
        customerToken = tokenFor(customer);
        ownerToken = tokenFor(owner);
        bookingOnlyStaffToken = tokenFor(staff);
    }

    private JsonNode json(String path, String token) throws Exception {
        MvcResult r = mvc.perform(get(path).header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andReturn();
        return om.readTree(r.getResponse().getContentAsString());
    }

    private long bookPayAndStay(int daysAhead, boolean completeStay) throws Exception {
        LocalDate in = LocalDate.now().plusDays(daysAhead);
        MvcResult created = mvc.perform(post("/api/customer/bookings/bank-transfer").header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hotelId":%d,"roomTypeId":%d,"checkIn":"%s","checkOut":"%s","rooms":1,"adults":2,"children":0,
                                 "guestName":"Khach","guestPhone":"0901111222","useMeGoPoints":false}
                                """.formatted(hotel.getId(), roomType.getId(), in, in.plusDays(2))))
                .andExpect(status().isOk()).andReturn();
        long id = om.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/customer/bookings/{id}/claim-transfer", id).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
        if (completeStay) {
            mvc.perform(post("/api/partner/bookings/{id}/check-in", id).header("Authorization", "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"roomId\":" + room.getId() + "}")).andExpect(status().isOk());
            mvc.perform(post("/api/partner/bookings/{id}/check-out", id).header("Authorization", "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
        }
        return id;
    }

    @Test
    void ownerSeesAllFourBlocksAndRevenueMatchesTheRevenuePage() throws Exception {
        bookPayAndStay(20, true);   // một lượt ở đã hoàn tất hôm nay → doanh thu + ADR
        bookPayAndStay(10, false); // một đơn đã xác nhận cho tương lai → doanh thu đã chốt + dự báo

        JsonNode insights = json("/api/partner/hotels/" + hotel.getId() + "/dashboard/insights?period=THIS_MONTH", ownerToken);
        JsonNode dashboard = json("/api/partner/dashboard?hotelId=" + hotel.getId() + "&period=THIS_MONTH", ownerToken);
        LocalDate today = LocalDate.now();
        JsonNode report = json("/api/partner/hotels/" + hotel.getId() + "/revenue?from=" + today.withDayOfMonth(1) + "&to=" + today, ownerToken);

        // Doanh thu: Tổng quan, khối hiệu suất và trang Doanh thu phải ra cùng một con số
        BigDecimal reportGross = report.get("grossAmount").decimalValue();
        assertThat(reportGross.signum()).isPositive();
        assertThat(dashboard.get("kpis").get("revenue").decimalValue()).isEqualByComparingTo(reportGross);
        assertThat(insights.get("performance").get("revenue").decimalValue()).isEqualByComparingTo(reportGross);
        assertThat(insights.get("performance").get("adr").decimalValue()).isEqualByComparingTo(report.get("adr").decimalValue());
        assertThat(insights.get("performance").get("revpar").decimalValue()).isEqualByComparingTo(report.get("revpar").decimalValue());
        assertThat(dashboard.get("canViewRevenue").asBoolean()).isTrue();

        JsonNode perf = insights.get("performance");
        assertThat(perf.get("futureBookings").asInt()).isEqualTo(1);
        assertThat(perf.get("onTheBooks").decimalValue().signum()).isPositive();
        assertThat(perf.get("forecast")).hasSize(14);
        JsonNode dayOfFuture = perf.get("forecast").get(10);
        assertThat(dayOfFuture.get("roomsBooked").asInt()).isEqualTo(1);

        JsonNode demand = insights.get("demand");
        assertThat(demand.get("bookings").asInt()).isEqualTo(2);
        assertThat(demand.get("avgNights").asDouble()).isEqualTo(2.0);
        assertThat(demand.get("topRoomTypes").get(0).get("name").asText()).isEqualTo("Deluxe");
        assertThat(demand.get("topRoomTypes").get(0).get("revenue").isNull()).isFalse();
        assertThat(demand.get("statusMix")).hasSize(5);

        assertThat(insights.get("quality").get("summary").get("count").asInt()).isZero();
        JsonNode todayBoard = insights.get("todayBoard");
        assertThat(todayBoard.get("roomsToClean").asInt()).isEqualTo(1); // phòng 101 vừa trả → đang dọn
        assertThat(todayBoard.get("sellableTonight").asInt()).isEqualTo(5);
    }

    @Test
    void staffWithoutFinanceOrReviewPermissionNeitherSeesMoneyNorReviews() throws Exception {
        bookPayAndStay(20, true);

        JsonNode insights = json("/api/partner/hotels/" + hotel.getId() + "/dashboard/insights", bookingOnlyStaffToken);
        assertThat(insights.get("performance") == null || insights.get("performance").isNull()).isTrue();
        assertThat(insights.get("quality") == null || insights.get("quality").isNull()).isTrue();
        JsonNode demand = insights.get("demand");
        assertThat(demand).isNotNull();
        assertThat(demand.get("bookings").asInt()).isEqualTo(1);
        assertThat(demand.get("discountTotal") == null || demand.get("discountTotal").isNull()).isTrue();
        assertThat(demand.get("topRoomTypes").get(0).get("revenue") == null || demand.get("topRoomTypes").get(0).get("revenue").isNull()).isTrue();

        // Tổng quan cũ cũng không còn lộ doanh thu cho nhân viên thiếu quyền
        JsonNode dashboard = json("/api/partner/dashboard?hotelId=" + hotel.getId() + "&period=THIS_MONTH", bookingOnlyStaffToken);
        assertThat(dashboard.get("canViewRevenue").asBoolean()).isFalse();
        assertThat(dashboard.get("kpis").get("revenue").decimalValue().signum()).isZero();
    }

    @Test
    void customerCannotReadTheInsights() throws Exception {
        mvc.perform(get("/api/partner/hotels/{id}/dashboard/insights", hotel.getId()).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }
}
