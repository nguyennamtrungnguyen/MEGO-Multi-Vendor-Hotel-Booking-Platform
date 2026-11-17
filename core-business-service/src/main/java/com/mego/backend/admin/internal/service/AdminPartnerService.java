package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminPartnerDto;
import com.mego.backend.admin.internal.dto.PartnerVerificationActionRequest;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.entity.PartnerApplication;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerApplicationRepository;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.partner.internal.service.PartnerOnboardingService;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminPartnerService {

    private final PartnerApplicationRepository applicationRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final AdminAuditLogService auditLogService;
    private final UserRepository userRepository;
    private final com.mego.backend.partner.internal.service.PartnerHotelProvisioningService hotelProvisioningService;

    private static final String NOT_PROVIDED = "Chưa cung cấp";

    private static final java.util.Map<String, String> DOCUMENT_TITLES = java.util.Map.of(
            "ID_FRONT", "CCCD / Hộ chiếu người đại diện (mặt trước)",
            "ID_BACK", "CCCD / Hộ chiếu người đại diện (mặt sau)",
            "BUSINESS_LICENSE", "Giấy chứng nhận đăng ký doanh nghiệp",
            "FIRE_SAFETY", "Giấy chứng nhận đủ điều kiện PCCC");

    @Transactional
    public List<AdminPartnerDto> getVerificationPartners() {
        return listPartners(null, null);
    }

    @Transactional
    public AdminPartnerDto verifyPartner(String idStr, PartnerVerificationActionRequest req, String adminEmail) {
        Long id;
        try {
            String cleaned = idStr.trim()
                    .replace("app-", "")
                    .replace("p-0", "")
                    .replace("p-", "")
                    .replace("PT-", "");
            id = Long.parseLong(cleaned);
        } catch (Exception e) {
            throw new BadRequestException("Mã hồ sơ không hợp lệ: " + idStr);
        }
        return processVerification(id, req);
    }

    @Transactional
    public List<AdminPartnerDto> listPartners(String search, String status) {
        List<PartnerApplication> all = applicationRepository.findAll();
        if (all.isEmpty()) {
            seedDefaultApplications();
            all = applicationRepository.findAll();
        }

        return all.stream()
                .filter(app -> {
                    String s = mapStatus(app.getStatus());
                    if (status != null && !status.equalsIgnoreCase("all") && !s.equalsIgnoreCase(status)) {
                        return false;
                    }
                    if (search != null && !search.trim().isEmpty()) {
                        String kw = search.trim().toLowerCase();
                        boolean matchName = app.getPropertyName() != null && app.getPropertyName().toLowerCase().contains(kw);
                        boolean matchRep = app.getRepresentativeName() != null && app.getRepresentativeName().toLowerCase().contains(kw);
                        boolean matchCode = app.getCode() != null && app.getCode().toLowerCase().contains(kw);
                        if (!matchName && !matchRep && !matchCode) return false;
                    }
                    return true;
                })
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AdminPartnerDto getPartner(Long id) {
        PartnerApplication app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerApplication", "id", id));
        return toDto(app);
    }

    @Transactional
    public AdminPartnerDto processVerification(Long id, PartnerVerificationActionRequest req) {
        PartnerApplication app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerApplication", "id", id));

        if (req.getAction() == null || req.getAction().isBlank()) {
            throw new BadRequestException("Thiếu thao tác duyệt (approve / reject / request_docs).");
        }
        String action = req.getAction().trim().toLowerCase();
        if ("approve".equals(action)) {
            app.setStatus(PartnerApprovalStatus.APPROVED);
            app.setRejectReason(null);
            // Sync with profile if exists
            if (app.getUserId() != null) {
                partnerProfileRepository.findByUserId(app.getUserId()).ifPresent(p -> {
                    p.setApprovalStatus(PartnerApprovalStatus.APPROVED);
                    p.setRejectReason(null);
                    partnerProfileRepository.save(p);
                    // Đối tác mới chưa có khách sạn → tạo khách sạn nháp (chờ admin duyệt mở bán) để quản lý được ngay
                    hotelProvisioningService.provisionDraftHotel(app, p);
                });
                // Admin đã thẩm định: kích hoạt tài khoản nếu đối tác chưa xác minh OTP
                userRepository.findById(app.getUserId()).ifPresent(u -> {
                    if (u.getStatus() == UserStatus.PENDING_VERIFICATION || !u.isEmailVerified()) {
                        u.setStatus(UserStatus.ACTIVE);
                        u.setEmailVerified(true);
                        userRepository.save(u);
                    }
                });
            }
            auditLogService.record("Super Admin", "Phê duyệt hồ sơ đối tác", "Partner", app.getCode() + " (" + app.getPropertyName() + ")", "Xác thực thành công tài liệu pháp lý & Giấy phép PCCC", "192.168.1.100", "success");
        } else if ("reject".equals(action)) {
            app.setStatus(PartnerApprovalStatus.REJECTED);
            app.setRejectReason(req.getReason() != null ? req.getReason() : "Hồ sơ không đáp ứng tiêu chuẩn");
            if (app.getUserId() != null) {
                partnerProfileRepository.findByUserId(app.getUserId()).ifPresent(p -> {
                    p.setApprovalStatus(PartnerApprovalStatus.REJECTED);
                    p.setRejectReason(app.getRejectReason());
                    partnerProfileRepository.save(p);
                });
            }
            auditLogService.record("Super Admin", "Từ chối hồ sơ đối tác", "Partner", app.getCode() + " (" + app.getPropertyName() + ")", "Lý do: " + app.getRejectReason(), "192.168.1.100", "warning");
        } else if ("request_docs".equals(action)) {
            app.setStatus(PartnerApprovalStatus.PENDING);
            app.setRejectReason("Yêu cầu bổ sung tài liệu: " + req.getNote());
            auditLogService.record("Super Admin", "Yêu cầu bổ sung tài liệu", "Partner", app.getCode(), req.getNote(), "192.168.1.100", "warning");
        } else {
            throw new BadRequestException("Thao tác duyệt không hợp lệ: " + req.getAction());
        }

        applicationRepository.save(app);
        return toDto(app);
    }

    private String mapStatus(PartnerApprovalStatus status) {
        if (status == null) return "pending";
        switch (status) {
            case APPROVED: return "approved";
            case REJECTED: return "rejected";
            case SUSPENDED: return "rejected";
            default: return "pending";
        }
    }

    private AdminPartnerDto toDto(PartnerApplication app) {
        String s = mapStatus(app.getStatus());
        String sLabel = "Chờ duyệt thẩm định";
        String sColor = "bg-blue-50 text-blue-700 border-blue-200";
        if ("approved".equals(s)) {
            sLabel = "Đã phê duyệt đối tác";
            sColor = "bg-emerald-50 text-emerald-700 border-emerald-200";
        } else if ("rejected".equals(s)) {
            sLabel = "Từ chối hồ sơ";
            sColor = "bg-rose-50 text-rose-700 border-rose-200";
        } else if (app.getRejectReason() != null && !app.getRejectReason().isBlank()) {
            // PENDING kèm lý do = admin đã yêu cầu bổ sung giấy tờ
            s = "need_docs";
            sLabel = "Cần bổ sung hồ sơ";
            sColor = "bg-amber-50 text-amber-700 border-amber-200";
        }

        // Hồ sơ đăng ký chưa có ảnh cơ sở; giấy tờ là file thật đối tác đã nộp
        List<AdminPartnerDto.ImageItem> images = List.of();
        List<AdminPartnerDto.DocumentItem> docs = PartnerOnboardingService.readDocuments(app.getDocumentsJson()).stream()
                .map(d -> AdminPartnerDto.DocumentItem.builder()
                        .title(DOCUMENT_TITLES.getOrDefault(d.getCategory(), d.getCategory()))
                        .filename(d.getFileName())
                        .size(String.format("%.1f MB", d.getSize() / (1024.0 * 1024.0)))
                        .url(d.getUrl())
                        .build())
                .toList();
        PartnerProfile profile = app.getUserId() != null
                ? partnerProfileRepository.findByUserId(app.getUserId()).orElse(null) : null;

        String resolvedAddress = (profile != null && profile.getAddress() != null && !profile.getAddress().isBlank())
                ? profile.getAddress()
                : inferRegionFromName(app.getPropertyName());

        return AdminPartnerDto.builder()
                .id(app.getId().toString())
                .code(app.getCode() != null ? app.getCode() : "#PRQ-" + app.getId())
                .hotelName(app.getPropertyName())
                .category(app.getHotelCategory() != null ? app.getHotelCategory() : "—")
                .repName(app.getRepresentativeName())
                // Form đăng ký chưa thu MST / số CCCD: hiển thị trung thực thay vì số giả, admin xem ở giấy tờ đính kèm
                .companyName(profile != null && profile.getBusinessName() != null ? profile.getBusinessName() : app.getPropertyName())
                .taxCode(profile != null && profile.getTaxCode() != null && !profile.getTaxCode().isBlank() ? profile.getTaxCode() : NOT_PROVIDED)
                .idCardNumber("Xem ảnh CCCD đính kèm")
                .idCardDate("")
                .phone(profile != null && profile.getContactPhone() != null ? profile.getContactPhone() : "")
                .email(app.getEmail())
                .address(resolvedAddress)
                .roomCount(app.getTotalRooms())
                .priceRange(NOT_PROVIDED)
                .channelManager(NOT_PROVIDED)
                .bankAccount(profile != null && profile.getBankAccountNumber() != null ? profile.getBankAccountNumber() : "")
                .bankName(profile != null && profile.getBankName() != null ? profile.getBankName() : "")
                .bankAccountOwner(profile != null && profile.getBankAccountHolder() != null ? profile.getBankAccountHolder()
                        : (app.getRepresentativeName() != null ? app.getRepresentativeName().toUpperCase() : ""))
                .legalScore(docs.size() * 100.0 / PartnerOnboardingService.REQUIRED_DOCUMENTS.size())
                .legalCount("Đã nộp " + docs.size() + "/" + PartnerOnboardingService.REQUIRED_DOCUMENTS.size() + " tài liệu pháp lý")
                .submittedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().toString().substring(0, 10) : "Hôm nay")
                .status(s)
                .statusLabel(sLabel)
                .statusBadgeColor(sColor)
                .priorityNote(docs.size() >= PartnerOnboardingService.REQUIRED_DOCUMENTS.size()
                        ? "Đã nộp đủ giấy tờ bắt buộc" : "Thiếu giấy tờ bắt buộc")
                .warningText(app.getRejectReason())
                .images(images)
                .documents(docs)
                .build();
    }

    private String inferRegionFromName(String name) {
        if (name == null) return "Toàn quốc";
        String lower = name.toLowerCase();
        if (lower.contains("phú quốc") || lower.contains("phu quoc")) return "Phú Quốc";
        if (lower.contains("đà nẵng") || lower.contains("da nang") || lower.contains("danang")) return "Đà Nẵng";
        if (lower.contains("nha trang")) return "Nha Trang";
        if (lower.contains("đà lạt") || lower.contains("da lat") || lower.contains("dalat")) return "Đà Lạt";
        if (lower.contains("sa pa") || lower.contains("sapa")) return "Sa Pa";
        if (lower.contains("hạ long") || lower.contains("ha long")) return "Hạ Long";
        return "Việt Nam";
    }

    private void seedDefaultApplications() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        List<PartnerApplication> samples = List.of(
                PartnerApplication.builder()
                        .code("PT-0021")
                        .representativeName("Nguyễn Mai Chi")
                        .email("seaside.danang@mego.vn")
                        .propertyName("Seaside Paradise Boutique Đà Nẵng")
                        .hotelCategory("Boutique Hotel")
                        .totalRooms(45)
                        .submittedAt(now.minusHours(3))
                        .slaDueAt(now.plusHours(21))
                        .status(PartnerApprovalStatus.PENDING)
                        .build(),
                PartnerApplication.builder()
                        .code("PT-0022")
                        .representativeName("Lê Thanh Hùng")
                        .email("sunsand.phuquoc@mego.vn")
                        .propertyName("Sun & Sand Resort Phú Quốc")
                        .hotelCategory("Resort 5 sao")
                        .totalRooms(120)
                        .submittedAt(now.minusHours(5))
                        .slaDueAt(now.plusHours(19))
                        .status(PartnerApprovalStatus.PENDING)
                        .build(),
                PartnerApplication.builder()
                        .code("PT-0020")
                        .representativeName("Phạm Thu Ngân")
                        .email("highland.dalat@mego.vn")
                        .propertyName("Highland Cloud Eco Lodge Đà Lạt")
                        .hotelCategory("Eco Lodge")
                        .totalRooms(28)
                        .submittedAt(now.minusDays(1))
                        .slaDueAt(now.plusHours(8))
                        .status(PartnerApprovalStatus.PENDING)
                        .rejectReason("Thiếu biên bản nghiệm thu PCCC cấp mới năm 2026")
                        .build(),
                PartnerApplication.builder()
                        .code("PT-0025")
                        .representativeName("Đặng Quốc Khánh")
                        .email("bluelagoon.nhatrang@mego.vn")
                        .propertyName("Blue Lagoon Hotel Nha Trang")
                        .hotelCategory("Khách sạn 4 sao")
                        .totalRooms(68)
                        .submittedAt(now.minusDays(1))
                        .slaDueAt(now.plusHours(12))
                        .status(PartnerApprovalStatus.PENDING)
                        .build()
        );
        applicationRepository.saveAll(samples);
    }
}
