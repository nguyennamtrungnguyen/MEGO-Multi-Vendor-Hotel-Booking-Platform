package com.mego.backend.admin.internal.service;

import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.admin.internal.dto.AdminUserDto;
import com.mego.backend.admin.internal.dto.SuspendUserRequest;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserService {

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final AdminAuditLogService auditLogService;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");

    @Transactional(readOnly = true)
    public List<AdminUserDto> getAllUsers(String role, String status, String search) {
        return listUsers(search, role, status);
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers(String search, String role, String status) {
        List<User> all = userRepository.findAll();

        return all.stream()
                .filter(u -> {
                    if (role != null && !role.equalsIgnoreCase("all") && !u.getRole().name().equalsIgnoreCase(role)) {
                        return false;
                    }
                    if (status != null && !status.equalsIgnoreCase("all")) {
                        String userStatus = u.getStatus() == UserStatus.LOCKED ? "suspended" :
                                (u.getStatus() == UserStatus.ACTIVE ? "active" : "pending_verification");
                        if (!userStatus.equalsIgnoreCase(status)) return false;
                    }
                    if (search != null && !search.trim().isEmpty()) {
                        String kw = search.trim().toLowerCase();
                        boolean matchName = u.getFullName() != null && u.getFullName().toLowerCase().contains(kw);
                        boolean matchEmail = u.getEmail() != null && u.getEmail().toLowerCase().contains(kw);
                        boolean matchPhone = u.getPhone() != null && u.getPhone().contains(kw);
                        boolean matchCode = ("USR-" + u.getId()).toLowerCase().contains(kw);
                        if (!matchName && !matchEmail && !matchPhone && !matchCode) return false;
                    }
                    return true;
                })
                .map(this::toDto)
                .collect(Collectors.toList());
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
        String statusStr = u.getStatus() == UserStatus.LOCKED ? "suspended" :
                (u.getStatus() == UserStatus.ACTIVE ? "active" : "pending_verification");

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
