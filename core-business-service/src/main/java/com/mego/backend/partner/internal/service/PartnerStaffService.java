package com.mego.backend.partner.internal.service;

import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.PartnerStaff;
import com.mego.backend.partner.internal.repository.PartnerStaffRepository;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerStaffService {

    private final PartnerStaffRepository partnerStaffRepository;
    private final UserRepository userRepository;
    private final PartnerAuthHelper authHelper;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<PartnerStaffDto> listStaff() {
        PartnerProfile profile = authHelper.getCurrentPartnerProfile();
        List<PartnerStaff> staffs = partnerStaffRepository.findByPartnerProfileId(profile.getId());
        return staffs.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PartnerStaffDto getStaff(Long id) {
        PartnerStaff s = partnerStaffRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerStaff", "id", id));
        authHelper.assertSameProfile(s.getPartnerProfile() != null ? s.getPartnerProfile().getId() : null);
        return toDto(s);
    }

    @Transactional
    public PartnerStaffDto createStaff(StaffRequest req) {
        if (req.getHotelId() != null) authHelper.assertOwnsHotel(req.getHotelId());
        String email = req.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email này đã được dùng cho một tài khoản khác.");
        }

        PartnerProfile profile = authHelper.getCurrentPartnerProfile();

        User user = User.builder()
                .email(email)
                .fullName(req.getFullName())
                .phone(req.getPhone())
                .passwordHash(passwordEncoder.encode(UUID.randomUUID().toString()))
                .role(RoleName.PARTNER_STAFF)
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .build();
        User savedUser = userRepository.save(user);

        PartnerStaff staff = PartnerStaff.builder()
                .partnerProfile(profile)
                .userId(savedUser.getId())
                .position(req.getPosition())
                .hotelId(req.getHotelId())
                .permissions(req.getPermissions() != null ? new ArrayList<>(req.getPermissions()) : new ArrayList<>())
                .build();

        PartnerStaff savedStaff = partnerStaffRepository.save(staff);
        return toDto(savedStaff);
    }

    @Transactional
    public PartnerStaffDto updateStaff(Long id, StaffRequest req) {
        if (req.getHotelId() != null) authHelper.assertOwnsHotel(req.getHotelId());
        PartnerStaff s = partnerStaffRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerStaff", "id", id));
        authHelper.assertSameProfile(s.getPartnerProfile() != null ? s.getPartnerProfile().getId() : null);

        User user = userRepository.findById(s.getUserId()).orElse(null);
        if (user != null) {
            user.setFullName(req.getFullName());
            user.setPhone(req.getPhone());
            userRepository.save(user);
        }

        s.setPosition(req.getPosition());
        s.setHotelId(req.getHotelId());
        if (req.getPermissions() != null) {
            s.setPermissions(new ArrayList<>(req.getPermissions()));
        }

        partnerStaffRepository.save(s);
        return toDto(s);
    }

    @Transactional
    public PartnerStaffDto updateStatus(Long id, String statusStr) {
        PartnerStaff s = partnerStaffRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerStaff", "id", id));
        authHelper.assertSameProfile(s.getPartnerProfile() != null ? s.getPartnerProfile().getId() : null);

        User user = userRepository.findById(s.getUserId()).orElse(null);
        if (user != null) {
            try {
                user.setStatus(UserStatus.valueOf(statusStr));
                userRepository.save(user);
            } catch (Exception e) {
                log.warn("Invalid user status: {}", statusStr);
            }
        }

        return toDto(s);
    }

    @Transactional
    public void inviteStaff(Long id) {
        PartnerStaff s = partnerStaffRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerStaff", "id", id));
        authHelper.assertSameProfile(s.getPartnerProfile() != null ? s.getPartnerProfile().getId() : null);
        log.info("Invite re-sent to staff id: {}", s.getId());
    }

    @Transactional
    public void deleteStaff(Long id) {
        PartnerStaff s = partnerStaffRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerStaff", "id", id));
        authHelper.assertSameProfile(s.getPartnerProfile() != null ? s.getPartnerProfile().getId() : null);
        partnerStaffRepository.delete(s);
        userRepository.deleteById(s.getUserId());
    }

    @Transactional
    public PartnerStaffDto updatePermissions(Long id, List<String> permissions) {
        PartnerStaff s = partnerStaffRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerStaff", "id", id));
        authHelper.assertSameProfile(s.getPartnerProfile() != null ? s.getPartnerProfile().getId() : null);
        s.setPermissions(permissions != null ? new ArrayList<>(permissions) : new ArrayList<>());
        partnerStaffRepository.save(s);
        return toDto(s);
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
                .status(u != null ? u.getStatus() : UserStatus.ACTIVE)
                .lastLoginAt(u != null ? u.getLastLoginAt() : null)
                .permissions(s.getPermissions() != null ? new ArrayList<>(s.getPermissions()) : List.of())
                .build();
    }
}

