package com.mego.backend.partner.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.domain.StaffPosition;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.PartnerStaff;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.partner.internal.repository.PartnerStaffRepository;
import com.mego.backend.shared.exception.BadRequestException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Quyền nhân viên đối tác theo vai trò và kiểm quyền ở backend (A3). */
class PartnerPermissionTest {

    private UserRepository userRepository;
    private PartnerProfileRepository profileRepository;
    private PartnerStaffRepository staffRepository;
    private PartnerAuthHelper helper;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        profileRepository = mock(PartnerProfileRepository.class);
        staffRepository = mock(PartnerStaffRepository.class);
        helper = new PartnerAuthHelper(userRepository, profileRepository, staffRepository, mock(HotelRepository.class));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(long userId) {
        User u = new User();
        u.setId(userId);
        u.setEmail("u" + userId + "@test");
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(u.getEmail(), null, List.of());
        auth.setDetails(userId);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void enumsAreInitialisedWithoutCycles() {
        // Hai enum tham chiếu nhau: không được có phần tử null do vòng khởi tạo
        assertThat(StaffPosition.FRONT_DESK.template()).doesNotContainNull().contains(PartnerPermission.BOOKING_VIEW);
        assertThat(PartnerPermission.BOOKING_CANCEL_NOSHOW.allowedFor(StaffPosition.DUTY_MANAGER)).isTrue();
        assertThat(PartnerPermission.BOOKING_CANCEL_NOSHOW.allowedFor(StaffPosition.FRONT_DESK)).isFalse();
        assertThat(PartnerPermission.FINANCE_REPORT_VIEW.allowedFor(StaffPosition.ACCOUNTANT)).isTrue();
        assertThat(PartnerPermission.FINANCE_INVOICE.allowedFor(StaffPosition.DUTY_MANAGER)).isFalse();
        for (StaffPosition p : StaffPosition.values()) {
            assertThat(PartnerPermission.FINANCE_PAYOUT.allowedFor(p)).as("FINANCE_PAYOUT cho %s", p).isFalse();
            // Bộ quyền mặc định của vai trò phải hợp lệ với chính vai trò đó
            assertThat(p.template()).allMatch(perm -> perm.allowedFor(p));
        }
    }

    @Test
    void validatePermissionsRejectsUnknownAndRoleRestricted() {
        assertThat(PartnerStaffService.validatePermissions(List.of("booking_view", "BOOKING_VIEW", "RATE_VIEW"), StaffPosition.FRONT_DESK))
                .containsExactly("BOOKING_VIEW", "RATE_VIEW");
        assertThatThrownBy(() -> PartnerStaffService.validatePermissions(List.of("KHONG_CO"), StaffPosition.FRONT_DESK))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PartnerStaffService.validatePermissions(List.of("FINANCE_PAYOUT"), StaffPosition.ACCOUNTANT))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> PartnerStaffService.validatePermissions(List.of("BOOKING_CANCEL_NOSHOW"), StaffPosition.FRONT_DESK))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void ownerAlwaysPasses() {
        loginAs(1L);
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(new PartnerProfile()));
        assertThatCode(() -> helper.requirePermission(PartnerPermission.FINANCE_REPORT_VIEW)).doesNotThrowAnyException();
    }

    @Test
    void staffNeedsGrantedPermission() {
        loginAs(2L);
        when(profileRepository.findByUserId(2L)).thenReturn(Optional.empty());
        PartnerStaff staff = PartnerStaff.builder().userId(2L).position("FRONT_DESK")
                .permissions(new ArrayList<>(List.of("BOOKING_VIEW", "BOOKING_CHECKIN_CHECKOUT"))).build();
        when(staffRepository.findByUserId(2L)).thenReturn(Optional.of(staff));

        assertThatCode(() -> helper.requirePermission(PartnerPermission.BOOKING_CHECKIN_CHECKOUT)).doesNotThrowAnyException();
        assertThatThrownBy(() -> helper.requirePermission(PartnerPermission.RATE_EDIT))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Chỉnh giá phòng");
    }
}
