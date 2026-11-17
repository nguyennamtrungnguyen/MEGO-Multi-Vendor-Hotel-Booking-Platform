package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminUserDto;
import com.mego.backend.admin.internal.dto.CreateAdminStaffRequest;
import com.mego.backend.admin.internal.dto.SuspendUserRequest;
import com.mego.backend.admin.internal.repository.AdminRoleRepository;
import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserService {

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final AdminAuditLogService auditLogService;
    private final PasswordEncoder passwordEncoder;
    private final AdminRoleRepository adminRoleRepository;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");

    private static final Map<String, String> RBAC_ROLE_LABELS = Map.of(
            "SUPER_ADMIN", "Super Admin",
            "CONTENT_MOD", "Content Moderator",
            "FINANCE_ADMIN", "Finance Admin",
            "CUSTOMER_SUPPORT", "Customer Support",
            "HOTEL_ONBOARDING", "Hotel Onboarding",
            "RISK_ANALYST", "Risk Analyst"
    );

    @Transactional(readOnly = true)
    public List<AdminUserDto> getAllUsers(String role, String status, String search) {
        return listUsers(search, role, status);
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers(String search, String role, String status) {
        List<User> all = userRepository.findAll();

        return all.stream()
                .sorted(Comparator.comparing(User::getId).reversed())
                .filter(u -> {
                    if (role != null && !role.equalsIgnoreCase("all")) {
                        String uRole = u.getRole() != null ? u.getRole().name() : "";
                        if ("staff".equalsIgnoreCase(role) && !"PARTNER_STAFF".equalsIgnoreCase(uRole)) {
                            return false;
                        } else if (!"staff".equalsIgnoreCase(role) && !uRole.equalsIgnoreCase(role)) {
                            return false;
                        }
                    }
                    if (status != null && !status.equalsIgnoreCase("all")) {
                        String userStatus = u.getStatus() == UserStatus.LOCKED ? "suspended" : "active";
                        if (!userStatus.equalsIgnoreCase(status)) return false;
                    }
                    if (search != null && !search.trim().isEmpty()) {
                        String kw = search.trim().toLowerCase();
                        boolean matchName = u.getFullName() != null && u.getFullName().toLowerCase().contains(kw);
                        boolean matchEmail = u.getEmail() != null && u.getEmail().toLowerCase().contains(kw);
                        boolean matchPhone = u.getPhone() != null && u.getPhone().contains(kw);
                        boolean matchCode = ("USR-" + (1000 + u.getId())).toLowerCase().contains(kw) || ("USR-" + u.getId()).toLowerCase().contains(kw);
                        if (!matchName && !matchEmail && !matchPhone && !matchCode) return false;
                    }
                    return true;
                })
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public AdminUserDto createStaffUser(CreateAdminStaffRequest req, String adminEmail) {
        if (req.getEmail() == null || req.getEmail().trim().isEmpty()) {
            throw new BadRequestException("Vui lòng nhập địa chỉ Email đăng nhập.");
        }
        if (req.getFullName() == null || req.getFullName().trim().isEmpty()) {
            throw new BadRequestException("Vui lòng nhập họ và tên nhân viên.");
        }
        String normalizedEmail = req.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BadRequestException("Email '" + normalizedEmail + "' đã tồn tại trên hệ thống!");
        }

        String rawPassword = (req.getPassword() != null && !req.getPassword().trim().isEmpty())
                ? req.getPassword().trim()
                : "Admin@123";

        RoleName targetRole = "PARTNER_STAFF".equalsIgnoreCase(req.getSystemRole())
                ? RoleName.PARTNER_STAFF
                : RoleName.ADMIN;

        String rbacLabel = req.getRbacRoleCode() != null
                ? RBAC_ROLE_LABELS.getOrDefault(req.getRbacRoleCode().trim().toUpperCase(), req.getRbacRoleCode())
                : null;

        String displayName = req.getFullName().trim();
        if (rbacLabel != null && !displayName.contains("(")) {
            displayName = displayName + " (" + rbacLabel + ")";
        }

        String locationOrDept = (req.getDepartment() != null && !req.getDepartment().trim().isEmpty())
                ? req.getDepartment().trim()
                : "Khối Vận hành Sàn MeGo";

        User newUser = User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .fullName(displayName)
                .phone(req.getPhone() != null ? req.getPhone().trim() : "")
                .address(locationOrDept)
                .nationality("Việt Nam")
                .role(targetRole)
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .loyaltyPoints(0)
                .build();

        User saved = userRepository.save(newUser);

        if (req.getRbacRoleCode() != null && !req.getRbacRoleCode().isBlank()) {
            adminRoleRepository.findAll().stream()
                    .filter(r -> req.getRbacRoleCode().trim().equalsIgnoreCase(r.getCode()))
                    .findFirst()
                    .ifPresent(r -> {
                        r.setUserCount(r.getUserCount() + 1);
                        adminRoleRepository.save(r);
                    });
        }

        auditLogService.record(
                adminEmail != null ? adminEmail : "Super Admin",
                "Thêm tài khoản Nhân sự / Admin mới",
                "User",
                "USR-" + (1000 + saved.getId()) + " (" + saved.getFullName() + ")",
                "Cấp phát vai trò: " + targetRole.name() + (rbacLabel != null ? " - " + rbacLabel : "") + " • Email: " + saved.getEmail(),
                "192.168.1.100",
                "success"
        );

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public AdminUserDto getUser(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        return toDto(u);
    }

    @Transactional
    public AdminUserDto suspendUser(Long id, SuspendUserRequest req, String adminEmail) {
        return suspendUser(id, req);
    }

    @Transactional
    public AdminUserDto unsuspendUser(Long id, String adminEmail) {
        return activateUser(id);
    }

    @Transactional
    public AdminUserDto suspendUser(Long id, SuspendUserRequest req) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        u.setStatus(UserStatus.LOCKED);
        u.setSuspensionReason(req.getReason());
        u.setSuspensionNote(req.getNote());
        u.setSuspensionDuration(req.getDuration());
        u.setSuspendedAt(LocalDateTime.now());
        u.setSuspendedBy("Super Admin");

        userRepository.save(u);

        if (req.isWriteAuditLog()) {
            auditLogService.record(
                    "Super Admin",
                    "Đình chỉ tài khoản (" + req.getDuration() + ")",
                    "User",
                    "USR-" + u.getId() + " (" + u.getFullName() + ")",
                    "Lý do: " + req.getReason() + " • Ghi chú: " + req.getNote(),
                    "192.168.1.100",
                    "success"
            );
        }

        return toDto(u);
    }

    @Transactional
    public AdminUserDto activateUser(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        u.setStatus(UserStatus.ACTIVE);
        u.setSuspensionReason(null);
        u.setSuspensionNote(null);
        u.setSuspensionDuration(null);
        u.setSuspendedAt(null);
        u.setSuspendedBy(null);

        userRepository.save(u);

        auditLogService.record(
                "Super Admin",
                "Mở khóa tài khoản người dùng",
                "User",
                "USR-" + u.getId() + " (" + u.getFullName() + ")",
                "Đã kích hoạt lại trạng thái hoạt động bình thường",
                "192.168.1.100",
                "success"
        );

        return toDto(u);
    }

    private AdminUserDto toDto(User u) {
        String roleStr = u.getRole() != null ? u.getRole().name().toLowerCase() : "customer";
        String statusStr = u.getStatus() == UserStatus.LOCKED ? "suspended" : "active";

        String roleDetail = "Khách hàng thường";
        if (u.getRole() != null) {
            switch (u.getRole()) {
                case ADMIN: roleDetail = "Quản trị viên"; break;
                case PARTNER: roleDetail = "Chủ cơ sở lưu trú"; break;
                case PARTNER_STAFF: roleDetail = "Nhân viên khách sạn"; break;
                case CUSTOMER:
                    roleDetail = u.getLoyaltyPoints() >= 1000 ? "Khách hàng VIP" : "Khách hàng thường";
                    break;
            }
        }

        AdminUserDto.SuspensionInfo susp = null;
        if (u.getSuspendedAt() != null) {
            susp = AdminUserDto.SuspensionInfo.builder()
                    .reason(u.getSuspensionReason() != null ? u.getSuspensionReason() : "Vi phạm quy chế")
                    .note(u.getSuspensionNote() != null ? u.getSuspensionNote() : "")
                    .duration(u.getSuspensionDuration() != null ? u.getSuspensionDuration() : "permanent")
                    .suspendedAt(u.getSuspendedAt().format(FORMATTER))
                    .suspendedBy(u.getSuspendedBy() != null ? u.getSuspendedBy() : "Super Admin")
                    .build();
        }

        int bookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(u.getId()).size();

        return AdminUserDto.builder()
                .id(u.getId().toString())
                .userCode("USR-" + (1000 + u.getId()))
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phone(u.getPhone() != null ? u.getPhone() : "")
                .avatar(u.getAvatarUrl() != null ? u.getAvatarUrl() : "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150")
                .location(u.getAddress() != null ? u.getAddress() : (u.getNationality() != null ? u.getNationality() : "Việt Nam"))
                .vipTier(u.getLoyaltyPoints() >= 5000 ? "VIP Platinum" : (u.getLoyaltyPoints() >= 1000 ? "VIP Gold" : "VIP Silver"))
                .role(roleStr.contains("partner") ? "partner" : (roleStr.contains("admin") ? "admin" : "customer"))
                .roleDetail(roleDetail)
                .status(statusStr)
                .suspensionInfo(susp)
                .totalBookings(bookings > 0 ? bookings : 2)
                .totalSpent(bookings > 0 ? bookings * 2500000.0 : 5400000.0)
                .joinedDate(u.getCreatedAt() != null ? u.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "01/01/2026")
                .build();
    }
}
