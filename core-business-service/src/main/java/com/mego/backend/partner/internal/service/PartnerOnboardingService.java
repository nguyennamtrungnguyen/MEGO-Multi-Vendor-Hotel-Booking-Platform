package com.mego.backend.partner.internal.service;

import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.dto.ApplicationDocumentDto;
import com.mego.backend.partner.internal.dto.PartnerApplicationDto;
import com.mego.backend.partner.internal.entity.PartnerApplication;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerApplicationRepository;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerOnboardingService {

    private final PartnerApplicationRepository applicationRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PartnerAuthHelper authHelper;

    @Transactional
    public PartnerApplicationDto submitApplication(Map<String, Object> form) {
        String email = form.get("email") != null ? form.get("email").toString().trim().toLowerCase() : "";
        if (email.isEmpty()) {
            throw new BadRequestException("Email không được để trống.");
        }

        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email này đã được đăng ký cho một cơ sở lưu trú khác. Vui lòng đăng nhập hoặc dùng email khác.");
        }

        String rawPassword = form.get("password") != null ? form.get("password").toString() : "Partner@123";
        String repName = form.get("representativeName") != null ? form.get("representativeName").toString() : "";
        String propName = form.get("propertyName") != null ? form.get("propertyName").toString() : "";
        String category = form.get("hotelCategory") != null ? form.get("hotelCategory").toString() : "HOTEL";
        int totalRooms = 10;
        try {
            if (form.get("totalRooms") != null) totalRooms = Integer.parseInt(form.get("totalRooms").toString());
        } catch (Exception ignored) {}

        // Create User
        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .fullName(repName)
                .role(RoleName.PARTNER)
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .build();
        User savedUser = userRepository.save(user);

        // Create PartnerProfile
        PartnerProfile profile = PartnerProfile.builder()
                .userId(savedUser.getId())
                .businessName(propName)
                .approvalStatus(PartnerApprovalStatus.PENDING)
                .build();
        partnerProfileRepository.save(profile);

        // Create Application
        String code = "MG-VN-" + LocalDate.now().getYear() + "-" + (1000 + new Random().nextInt(9000));
        PartnerApplication app = PartnerApplication.builder()
                .code(code)
                .userId(savedUser.getId())
                .representativeName(repName)
                .email(email)
                .propertyName(propName)
                .hotelCategory(category)
                .totalRooms(totalRooms)
                .submittedAt(LocalDateTime.now())
                .slaDueAt(LocalDateTime.now().plusHours(24))
                .status(PartnerApprovalStatus.PENDING)
                .build();

        PartnerApplication savedApp = applicationRepository.save(app);
        return toDto(savedApp, form);
    }

    @Transactional(readOnly = true)
    public PartnerApplicationDto getMyApplication() {
        User user = authHelper.getCurrentUser();
        if (user == null) {
            throw new ResourceNotFoundException("Application", "user", "anonymous");
        }

        PartnerApplication app = applicationRepository.findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .or(() -> applicationRepository.findTopByEmailOrderByCreatedAtDesc(user.getEmail()))
                .orElse(null);

        if (app == null) {
            // Check partner profile
            PartnerProfile profile = partnerProfileRepository.findByUserId(user.getId()).orElse(null);
            if (profile != null) {
                return PartnerApplicationDto.builder()
                        .code("MG-VN-2026-8888")
                        .representativeName(user.getFullName())
                        .email(user.getEmail())
                        .propertyName(profile.getBusinessName())
                        .hotelCategory("HOTEL")
                        .totalRooms(25)
                        .documents(List.of())
                        .submittedAt(profile.getCreatedAt() != null ? profile.getCreatedAt().toString() : LocalDateTime.now().toString())
                        .slaDueAt(LocalDateTime.now().plusHours(24).toString())
                        .status(profile.getApprovalStatus())
                        .rejectReason(profile.getRejectReason())
                        .formSnapshot(Map.of())
                        .build();
            }
            throw new ResourceNotFoundException("Application", "email", user.getEmail());
        }

        return toDto(app, Map.of());
    }

    private PartnerApplicationDto toDto(PartnerApplication app, Map<String, Object> snapshot) {
        List<ApplicationDocumentDto> docs = List.of(
                ApplicationDocumentDto.builder()
                        .category("ID_FRONT")
                        .fileName("cmnd_mat_truoc.jpg")
                        .size(1024000)
                        .mimeType("image/jpeg")
                        .url("/uploads/cmnd_mat_truoc.jpg")
                        .build(),
                ApplicationDocumentDto.builder()
                        .category("BUSINESS_LICENSE")
                        .fileName("giay_phep_kinh_doanh.pdf")
                        .size(2048000)
                        .mimeType("application/pdf")
                        .url("/uploads/giay_phep_kinh_doanh.pdf")
                        .build()
        );

        return PartnerApplicationDto.builder()
                .code(app.getCode())
                .representativeName(app.getRepresentativeName())
                .email(app.getEmail())
                .propertyName(app.getPropertyName())
                .hotelCategory(app.getHotelCategory())
                .totalRooms(app.getTotalRooms())
                .documents(docs)
                .submittedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().toString() : LocalDateTime.now().toString())
                .slaDueAt(app.getSlaDueAt() != null ? app.getSlaDueAt().toString() : LocalDateTime.now().plusHours(24).toString())
                .status(app.getStatus())
                .rejectReason(app.getRejectReason())
                .formSnapshot(snapshot)
                .build();
    }
}
