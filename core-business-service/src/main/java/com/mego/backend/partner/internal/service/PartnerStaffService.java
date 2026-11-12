package com.mego.backend.partner.internal.service;

import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.auth.internal.service.AuthService;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.domain.StaffPosition;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.PartnerStaff;
import com.mego.backend.partner.internal.repository.PartnerStaffRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Nhân viên của đối tác: mời qua email (đặt mật khẩu bằng link) → đăng nhập với role PARTNER_STAFF.
 * Quyền được kiểm theo vai trò ({@link StaffPosition} / {@link PartnerPermission}).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerStaffService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final PartnerStaffRepository partnerStaffRepository;
    private final UserRepository userRepository;
    private final PartnerAuthHelper authHelper;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public List<PartnerStaffDto> listStaff() {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        List<PartnerStaff> staffs = partnerStaffRepository.findByPartnerProfileId(profile.getId());
        return staffs.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PartnerStaffDto getStaff(Long id) {
        return toDto(ownedStaff(id));
    }

    /**
     * Tạo nhân viên ở trạng thái chờ kích hoạt và gửi email mời đặt mật khẩu.
     * Không gửi danh sách quyền → áp bộ quyền mặc định của vai trò.
     */
    @Transactional
    public PartnerStaffDto createStaff(StaffRequest req) {
        if (req.getHotelId() != null) authHelper.assertOwnsHotel(req.getHotelId());
        if (req.getFullName() == null || req.getFullName().trim().length() < 2) {
            throw new BadRequestException("Vui lòng nhập họ tên nhân viên.");
        }
        if (req.getEmail() == null || !EMAIL.matcher(req.getEmail().trim()).matches()) {
            throw new BadRequestException("Email nhân viên không hợp lệ.");
        }
        String email = req.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email này đã được dùng cho một tài khoản khác.");
        }
        StaffPosition position = requirePosition(req.getPosition());
        List<String> permissions = req.getPermissions() == null || req.getPermissions().isEmpty()
                ? position.template().stream().map(Enum::name).toList()
                : validatePermissions(req.getPermissions(), position);

        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        User savedUser = userRepository.save(User.builder()
                .email(email)
                .fullName(req.getFullName().trim())
                .phone(req.getPhone())
                // Chưa có mật khẩu dùng được: nhân viên tự đặt qua link mời
                .passwordHash(passwordEncoder.encode(UUID.randomUUID().toString()))
                .role(RoleName.PARTNER_STAFF)
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .build());

        PartnerStaff savedStaff = partnerStaffRepository.save(PartnerStaff.builder()
                .partnerProfile(profile)
                .userId(savedUser.getId())
                .position(position.name())
                .hotelId(req.getHotelId())
                .permissions(new ArrayList<>(permissions))
                .build());

        authService.sendStaffInvite(email, savedUser.getFullName(), profile.getBusinessName());
        return toDto(savedStaff);
    }

    @Transactional
    public PartnerStaffDto updateStaff(Long id, StaffRequest req) {
        if (req.getHotelId() != null) authHelper.assertOwnsHotel(req.getHotelId());
        PartnerStaff s = ownedStaff(id);
        StaffPosition position = req.getPosition() != null ? requirePosition(req.getPosition()) : positionOf(s);

        User user = userRepository.findById(s.getUserId()).orElse(null);
        if (user != null) {
            if (req.getFullName() != null && !req.getFullName().isBlank()) user.setFullName(req.getFullName().trim());
            user.setPhone(req.getPhone());
            userRepository.save(user);
        }
        s.setPosition(position != null ? position.name() : s.getPosition());
        s.setHotelId(req.getHotelId());
        if (req.getPermissions() != null) {
            s.setPermissions(new ArrayList<>(validatePermissions(req.getPermissions(), position)));
        } else if (position != null) {
            // Đổi vai trò: tự gỡ các quyền vai trò mới không được nhận
            s.setPermissions(new ArrayList<>(s.getPermissions().stream()
                    .filter(p -> {
                        PartnerPermission perm = PartnerPermission.parse(p);
                        return perm != null && perm.allowedFor(position);
                    })
                    .toList()));
        }
        partnerStaffRepository.save(s);
        return toDto(s);
    }

    /** Chỉ nhận ACTIVE / LOCKED; tài khoản chưa kích hoạt không mở thẳng được (phải qua lời mời). */
    @Transactional
    public PartnerStaffDto updateStatus(Long id, String statusStr) {
        PartnerStaff s = ownedStaff(id);
        UserStatus target;
        try {
            target = UserStatus.valueOf(statusStr == null ? "" : statusStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Trạng thái không hợp lệ: " + statusStr + " (chỉ nhận ACTIVE hoặc LOCKED).");
        }
        if (target != UserStatus.ACTIVE && target != UserStatus.LOCKED) {
            throw new BadRequestException("Chỉ có thể chuyển nhân viên sang ACTIVE hoặc LOCKED.");
        }
        User user = userRepository.findById(s.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản nhân viên."));
        if (target == UserStatus.ACTIVE && user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw new BadRequestException("Nhân viên chưa kích hoạt tài khoản. Hãy gửi lại lời mời để nhân viên tự đặt mật khẩu.");
        }
        if (target == UserStatus.ACTIVE && !user.isEmailVerified()) {
            throw new BadRequestException("Nhân viên chưa xác minh email qua lời mời.");
        }
        user.setStatus(target);
        userRepository.save(user);
        return toDto(s);
    }

    /** Gửi lại lời mời – chỉ khi nhân viên chưa kích hoạt. */
    @Transactional
    public void inviteStaff(Long id) {
        PartnerStaff s = ownedStaff(id);
        User user = userRepository.findById(s.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản nhân viên."));
        if (user.getStatus() != UserStatus.PENDING_VERIFICATION) {
            throw new BadRequestException("Nhân viên đã kích hoạt tài khoản, không cần gửi lại lời mời.");
        }
        authService.sendStaffInvite(user.getEmail(), user.getFullName(),
                s.getPartnerProfile() != null ? s.getPartnerProfile().getBusinessName() : null);
    }

    /**
     * Xóa mềm: khóa tài khoản và gỡ liên kết nhân viên. Không xóa User để tránh lỗi khóa ngoại
     * (đơn, nhật ký...) và giữ lịch sử.
     */
    @Transactional
    public void deleteStaff(Long id) {
        PartnerStaff s = ownedStaff(id);
        userRepository.findById(s.getUserId()).ifPresent(u -> {
            u.setStatus(UserStatus.LOCKED);
            userRepository.save(u);
        });
        partnerStaffRepository.delete(s);
    }

    @Transactional
    public PartnerStaffDto updatePermissions(Long id, List<String> permissions) {
        PartnerStaff s = ownedStaff(id);
        s.setPermissions(new ArrayList<>(validatePermissions(permissions != null ? permissions : List.of(), positionOf(s))));
        partnerStaffRepository.save(s);
        return toDto(s);
    }

    // ── Nội bộ ───────────────────────────────────────────────────────────────

    private PartnerStaff ownedStaff(Long id) {
        PartnerStaff s = partnerStaffRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerStaff", "id", id));
        authHelper.assertSameProfile(s.getPartnerProfile() != null ? s.getPartnerProfile().getId() : null);
        return s;
    }

    private static StaffPosition requirePosition(String value) {
        StaffPosition position = StaffPosition.parse(value);
        if (position == null) {
            throw new BadRequestException("Vai trò không hợp lệ: " + value + " (FRONT_DESK, DUTY_MANAGER, ACCOUNTANT, HOUSEKEEPING).");
        }
        return position;
    }

    /** Vai trò đã lưu; dữ liệu cũ có thể là chữ tự do → null (khi đó chỉ chặn quyền dành riêng cho vai trò). */
    private static StaffPosition positionOf(PartnerStaff s) {
        return StaffPosition.parse(s.getPosition());
    }

    /** Mọi quyền phải tồn tại và hợp lệ với vai trò; sai → 400. Trả về danh sách đã chuẩn hóa, không trùng. */
    static List<String> validatePermissions(List<String> requested, StaffPosition position) {
        Set<String> result = new LinkedHashSet<>();
        for (String raw : requested) {
            PartnerPermission p = PartnerPermission.parse(raw);
            if (p == null) throw new BadRequestException("Quyền không hợp lệ: " + raw);
            if (!p.allowedFor(position)) {
                throw new BadRequestException("Quyền \"" + p.label() + "\" không cấp được cho vai trò "
                        + (position != null ? position.label() : "hiện tại") + ".");
            }
            result.add(p.name());
        }
        return new ArrayList<>(result);
    }

    private PartnerStaffDto toDto(PartnerStaff s) {
        User u = userRepository.findById(s.getUserId()).orElse(null);
        return PartnerStaffDto.builder()
                .id(s.getId())
                .userId(s.getUserId())
                .fullName(u != null ? u.getFullName() : "")
                .email(u != null ? u.getEmail() : "")
                .phone(u != null ? u.getPhone() : "")
                .position(s.getPosition())
                .hotelId(s.getHotelId())
                .status(u != null ? u.getStatus() : UserStatus.LOCKED)
                .lastLoginAt(u != null ? u.getLastLoginAt() : null)
                .permissions(s.getPermissions() != null ? new ArrayList<>(s.getPermissions()) : List.of())
                .build();
    }
}
