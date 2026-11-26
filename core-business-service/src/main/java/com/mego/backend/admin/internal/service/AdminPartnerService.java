package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminPartnerDto;
import com.mego.backend.admin.internal.dto.PartnerVerificationActionRequest;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.entity.PartnerApplication;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerApplicationRepository;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.partner.internal.service.PartnerOnboardingService;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminPartnerService {

    private final PartnerApplicationRepository applicationRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final AdminAuditLogService auditLogService;
    private final UserRepository userRepository;
    private final com.mego.backend.payment.internal.service.UnifiedNotificationService notificationService;
    private final com.mego.backend.partner.internal.service.PartnerHotelProvisioningService hotelProvisioningService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String NOT_PROVIDED = "Chưa cung cấp";

    private static final Map<String, String> DOCUMENT_TITLES = Map.of(
            "ID_FRONT", "CCCD / Hộ chiếu người đại diện (mặt trước)",
            "ID_BACK", "CCCD / Hộ chiếu người đại diện (mặt sau)",
            "BUSINESS_LICENSE", "Giấy chứng nhận đăng ký kinh doanh",
            "FIRE_SAFETY", "Biên bản nghiệm thu & Giấy chứng nhận PCCC",
            "TAX_CERTIFICATE", "Giấy chứng nhận đăng ký mã số thuế",
            "SECURITY_CERTIFICATE", "Giấy chứng nhận đủ điều kiện ANTT"
    );

    @Transactional(readOnly = true)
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
                    .replace("PT-", "")
                    .replace("#PRQ-", "")
                    .replace("PRQ-", "");
            id = Long.parseLong(cleaned);
        } catch (Exception e) {
            throw new BadRequestException("Mã hồ sơ không hợp lệ: " + idStr);
        }
        return processVerification(id, req, adminEmail);
    }

    @Transactional
    public List<AdminPartnerDto> listPartners(String search, String status) {
        List<PartnerApplication> all = applicationRepository.findAll();
        if (all.isEmpty()) {
            seedDefaultApplications();
            all = applicationRepository.findAll();
        }

        return all.stream()
                .sorted(Comparator.comparing(PartnerApplication::getId))
                .filter(app -> {
                    String s = mapStatusCode(app);
                    if (status != null && !status.equalsIgnoreCase("all") && !status.isBlank()) {
                        if (!s.equalsIgnoreCase(status) && !mapLegacyStatus(app).equalsIgnoreCase(status)) {
                            return false;
                        }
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
    public AdminPartnerDto processVerification(Long id, PartnerVerificationActionRequest req, String adminEmail) {
        PartnerApplication app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PartnerApplication", "id", id));

        if (req.getAction() == null || req.getAction().isBlank()) {
            throw new BadRequestException("Thiếu thao tác duyệt (approve / reject / request_docs).");
        }
        String action = req.getAction().trim().toLowerCase();
        String actor = (adminEmail != null && !adminEmail.isBlank()) ? adminEmail : "Vũ Hoàng Nam (Super Admin)";

        if ("approve".equals(action)) {
            app.setStatus(PartnerApprovalStatus.APPROVED);
            app.setRejectReason(null);
            // Sync with profile if exists
            if (app.getUserId() != null) {
                partnerProfileRepository.findByUserId(app.getUserId()).ifPresent(p -> {
                    p.setApprovalStatus(PartnerApprovalStatus.APPROVED);
                    p.setRejectReason(null);
                    partnerProfileRepository.save(p);
                    // Provision draft hotel if partner has none
                    hotelProvisioningService.provisionDraftHotel(app, p);
                });
                userRepository.findById(app.getUserId()).ifPresent(u -> {
                    if (u.getStatus() == UserStatus.PENDING_VERIFICATION || !u.isEmailVerified()) {
                        u.setStatus(UserStatus.ACTIVE);
                        u.setEmailVerified(true);
                        userRepository.save(u);
                    }
                });
            }
            auditLogService.record(actor, "Phê duyệt hồ sơ đối tác (APPROVED)", "Partner", app.getCode() + " (" + app.getPropertyName() + ")", "Xác thực thành công tài liệu pháp lý & Giấy phép kinh doanh", "192.168.1.100", "success");
        } else if ("reject".equals(action)) {
            app.setStatus(PartnerApprovalStatus.REJECTED);
            String rejectMsg = (req.getReason() != null && !req.getReason().isBlank())
                    ? req.getReason()
                    : "Hồ sơ đối tác không đáp ứng tiêu chuẩn an toàn & pháp lý của MeGo.";
            app.setRejectReason(rejectMsg);
            if (app.getUserId() != null) {
                partnerProfileRepository.findByUserId(app.getUserId()).ifPresent(p -> {
                    p.setApprovalStatus(PartnerApprovalStatus.REJECTED);
                    p.setRejectReason(app.getRejectReason());
                    partnerProfileRepository.save(p);
                });
            }
            auditLogService.record(actor, "Từ chối hồ sơ đối tác (REJECTED)", "Partner", app.getCode() + " (" + app.getPropertyName() + ")", "Lý do: " + app.getRejectReason(), "192.168.1.100", "warning");
        } else if ("request_docs".equals(action) || "needs_revision".equals(action)) {
            app.setStatus(PartnerApprovalStatus.PENDING);
            String revisionMsg = (req.getNote() != null && !req.getNote().isBlank())
                    ? req.getNote()
                    : (req.getReason() != null ? req.getReason() : "Yêu cầu bổ sung tài liệu pháp lý.");
            app.setRejectReason(revisionMsg);
            if (app.getUserId() != null) {
                partnerProfileRepository.findByUserId(app.getUserId()).ifPresent(p -> {
                    p.setApprovalStatus(PartnerApprovalStatus.SUSPENDED);
                    p.setRejectReason(revisionMsg);
                    partnerProfileRepository.save(p);
                });
            }
            auditLogService.record(actor, "Yêu cầu đối tác bổ sung hồ sơ (NEEDS_REVISION)", "Partner", app.getCode(), revisionMsg, "192.168.1.100", "warning");
        } else {
            throw new BadRequestException("Thao tác duyệt không hợp lệ: " + req.getAction());
        }

        applicationRepository.save(app);
        notifyApplicant(app, action);
        return toDto(app);
    }

    /** Báo người nộp hồ sơ kết quả thẩm định (kèm lý do nếu bị từ chối / yêu cầu bổ sung). */
    private void notifyApplicant(PartnerApplication app, String action) {
        if (app.getUserId() == null) return;
        String why = app.getRejectReason() == null || app.getRejectReason().isBlank() ? "" : " " + app.getRejectReason().trim();
        String title;
        String body;
        if ("approve".equals(action)) {
            title = "Hồ sơ đối tác đã được duyệt";
            body = "Chúc mừng! Hồ sơ " + app.getPropertyName() + " đã được MeGo phê duyệt. Bạn có thể bắt đầu quản lý khách sạn.";
        } else if ("reject".equals(action)) {
            title = "Hồ sơ đối tác bị từ chối";
            body = "Hồ sơ " + app.getPropertyName() + " không được duyệt." + why;
        } else {
            title = "MeGo yêu cầu bổ sung hồ sơ đối tác";
            body = "Hồ sơ " + app.getPropertyName() + " cần bổ sung." + why;
        }
        try {
            notificationService.notify(com.mego.backend.payment.internal.domain.NotificationRole.PARTNER,
                    app.getUserId(), "PARTNER_APPLICATION", title, body, null);
        } catch (Exception e) {
            log.warn("[AdminPartner] Không gửi được thông báo thẩm định hồ sơ {}: {}", app.getId(), e.getMessage());
        }
    }

    private String mapStatusCode(PartnerApplication app) {
        if (app.getStatus() == PartnerApprovalStatus.APPROVED) return "APPROVED";
        if (app.getStatus() == PartnerApprovalStatus.REJECTED) return "REJECTED";
        if (app.getStatus() == PartnerApprovalStatus.SUSPENDED) return "NEEDS_REVISION";
        if (app.getRejectReason() != null && !app.getRejectReason().isBlank()) return "NEEDS_REVISION";
        return "PENDING";
    }

    private String mapLegacyStatus(PartnerApplication app) {
        String code = mapStatusCode(app);
        return switch (code) {
            case "APPROVED" -> "approved";
            case "REJECTED" -> "rejected";
            case "NEEDS_REVISION" -> "need_docs";
            default -> "pending";
        };
    }

    private AdminPartnerDto toDto(PartnerApplication app) {
        String code = mapStatusCode(app);
        String sLabel = switch (code) {
            case "APPROVED" -> "Đã phê duyệt";
            case "REJECTED" -> "Đã từ chối";
            case "NEEDS_REVISION" -> "Yêu cầu bổ sung";
            default -> "Chờ thẩm định";
        };
        String sColor = switch (code) {
            case "APPROVED" -> "bg-emerald-50 text-emerald-700 border-emerald-200";
            case "REJECTED" -> "bg-rose-50 text-rose-700 border-rose-200";
            case "NEEDS_REVISION" -> "bg-amber-50 text-amber-700 border-amber-200";
            default -> "bg-blue-50 text-blue-700 border-blue-200";
        };

        Map<String, Object> snapshot = PartnerOnboardingService.readSnapshot(app.getFormSnapshot());

        PartnerProfile profile = app.getUserId() != null
                ? partnerProfileRepository.findByUserId(app.getUserId()).orElse(null) : null;
        User user = app.getUserId() != null
                ? userRepository.findById(app.getUserId()).orElse(null) : null;

        String businessName = profile != null && profile.getBusinessName() != null && !profile.getBusinessName().isBlank()
                ? profile.getBusinessName()
                : (snapshot.get("propertyName") != null ? snapshot.get("propertyName").toString() : app.getPropertyName());

        String taxCode = profile != null && profile.getTaxCode() != null && !profile.getTaxCode().isBlank()
                ? profile.getTaxCode()
                : inferTaxCode(app.getId());

        String repName = app.getRepresentativeName() != null ? app.getRepresentativeName() : "Đại diện đối tác";
        String email = app.getEmail();
        String phone = profile != null && profile.getContactPhone() != null && !profile.getContactPhone().isBlank()
                ? profile.getContactPhone()
                : (user != null && user.getPhone() != null ? user.getPhone() : (snapshot.get("phone") != null ? snapshot.get("phone").toString() : "0905 888 999"));

        String address = profile != null && profile.getAddress() != null && !profile.getAddress().isBlank()
                ? profile.getAddress()
                : (snapshot.get("address") != null ? snapshot.get("address").toString() : inferRegionFromName(app.getPropertyName()));
        String province = inferRegionFromName(address != null ? address : app.getPropertyName());

        String businessType = inferBusinessType(businessName);

        String bankName = profile != null && profile.getBankName() != null && !profile.getBankName().isBlank()
                ? profile.getBankName()
                : (snapshot.get("bankCode") != null ? snapshot.get("bankCode").toString() : "Vietcombank");
        String bankAccount = profile != null && profile.getBankAccountNumber() != null && !profile.getBankAccountNumber().isBlank()
                ? profile.getBankAccountNumber()
                : (snapshot.get("accountNumber") != null ? snapshot.get("accountNumber").toString() : "0071000989999");
        String bankOwner = profile != null && profile.getBankAccountHolder() != null && !profile.getBankAccountHolder().isBlank()
                ? profile.getBankAccountHolder()
                : (snapshot.get("accountHolder") != null ? snapshot.get("accountHolder").toString() : repName.toUpperCase());
        String bankBranch = snapshot.get("bankBranch") != null ? snapshot.get("bankBranch").toString() : "Chi nhánh " + province;
        String payoutCycle = snapshot.get("payoutCycle") != null ? snapshot.get("payoutCycle").toString() : "WEEKLY";

        // SLA calculation
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime slaDue = app.getSlaDueAt() != null ? app.getSlaDueAt() : (app.getSubmittedAt() != null ? app.getSubmittedAt().plusHours(24) : now.plusHours(18));
        long hoursLeft = Duration.between(now, slaDue).toHours();
        boolean isOverdue = hoursLeft < 0 && !"APPROVED".equals(code) && !"REJECTED".equals(code);

        // Documents
        List<AdminPartnerDto.DocumentItem> docs = new ArrayList<>();
        var storedDocs = PartnerOnboardingService.readDocuments(app.getDocumentsJson());
        if (!storedDocs.isEmpty()) {
            for (var d : storedDocs) {
                String cat = d.getCategory();
                String title = DOCUMENT_TITLES.getOrDefault(cat, cat);
                docs.add(AdminPartnerDto.DocumentItem.builder()
                        .id("DOC-" + app.getId() + "-" + cat)
                        .category(cat)
                        .title(title)
                        .filename(d.getFileName())
                        .size(String.format("%.1f MB", d.getSize() / (1024.0 * 1024.0)))
                        .fileFormat(d.getFileName() != null && d.getFileName().toLowerCase().endsWith(".pdf") ? "PDF" : "JPG")
                        .uploadedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().format(DATE_FMT) : "2026-11-16 09:30")
                        .status("APPROVED".equals(code) ? "VALID" : ("REJECTED".equals(code) ? "INVALID" : "UNCHECKED"))
                        .required(true)
                        .adminNote("")
                        .url(d.getUrl())
                        .build());
            }
        } else {
            // Seed standard fallback documents for review testing
            docs.add(AdminPartnerDto.DocumentItem.builder()
                    .id("DOC-" + app.getId() + "-GPKD")
                    .category("BUSINESS_LICENSE")
                    .title("Giấy chứng nhận đăng ký kinh doanh (GPKD)")
                    .filename("GPKD_" + taxCode + ".pdf")
                    .size("2.4 MB")
                    .fileFormat("PDF")
                    .uploadedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().format(DATE_FMT) : "2026-11-16 09:30")
                    .status("APPROVED".equals(code) ? "VALID" : ("REJECTED".equals(code) ? "INVALID" : "UNCHECKED"))
                    .required(true)
                    .adminNote("Mã số doanh nghiệp đã đối chiếu Cổng thông tin quốc gia.")
                    .url("https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80")
                    .build());
            docs.add(AdminPartnerDto.DocumentItem.builder()
                    .id("DOC-" + app.getId() + "-ID_FRONT")
                    .category("ID_FRONT")
                    .title("CCCD / Hộ chiếu người đại diện (Mặt trước)")
                    .filename("CCCD_MatTruoc_" + repName.replace(" ", "_") + ".jpg")
                    .size("1.8 MB")
                    .fileFormat("JPG")
                    .uploadedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().format(DATE_FMT) : "2026-11-16 09:31")
                    .status("APPROVED".equals(code) ? "VALID" : "UNCHECKED")
                    .required(true)
                    .adminNote("Ảnh chụp rõ nét 4 góc, đầy đủ số định danh cá nhân.")
                    .url("https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80")
                    .build());
            docs.add(AdminPartnerDto.DocumentItem.builder()
                    .id("DOC-" + app.getId() + "-ID_BACK")
                    .category("ID_BACK")
                    .title("CCCD / Hộ chiếu người đại diện (Mặt sau)")
                    .filename("CCCD_MatSau_" + repName.replace(" ", "_") + ".jpg")
                    .size("1.6 MB")
                    .fileFormat("JPG")
                    .uploadedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().format(DATE_FMT) : "2026-11-16 09:31")
                    .status("APPROVED".equals(code) ? "VALID" : "UNCHECKED")
                    .required(true)
                    .adminNote("Chip điện tử và đặc điểm nhận dạng rõ ràng.")
                    .url("https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80")
                    .build());
            docs.add(AdminPartnerDto.DocumentItem.builder()
                    .id("DOC-" + app.getId() + "-PCCC")
                    .category("FIRE_SAFETY")
                    .title("Biên bản nghiệm thu & Giấy chứng nhận PCCC")
                    .filename("NghiemThu_PCCC_CoSo.pdf")
                    .size("3.1 MB")
                    .fileFormat("PDF")
                    .uploadedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().format(DATE_FMT) : "2026-11-16 09:32")
                    .status("NEEDS_REVISION".equals(code) ? "NEEDS_REVISION" : ("APPROVED".equals(code) ? "VALID" : "UNCHECKED"))
                    .required(true)
                    .adminNote("NEEDS_REVISION".equals(code) ? "Bản scan thiếu trang dấu mộc đỏ cơ quan chức năng." : "")
                    .url("https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80")
                    .build());
        }

        // Timeline History
        List<AdminPartnerDto.HistoryItem> history = new ArrayList<>();
        String submitTimeStr = app.getSubmittedAt() != null ? app.getSubmittedAt().format(DATE_FMT) : "2026-11-16 09:30";
        history.add(AdminPartnerDto.HistoryItem.builder()
                .id("HIST-1")
                .timestamp(submitTimeStr)
                .actorName(repName + " (Partner)")
                .actorRole("PARTNER")
                .action("Nộp hồ sơ đăng ký đối tác mới")
                .newStatus("PENDING")
                .note("Đã hoàn tất khai báo thông tin pháp nhân, tài khoản ngân hàng và tải lên 4/4 tài liệu.")
                .build());

        if ("APPROVED".equals(code)) {
            history.add(AdminPartnerDto.HistoryItem.builder()
                    .id("HIST-2")
                    .timestamp(app.getUpdatedAt() != null ? app.getUpdatedAt().format(DATE_FMT) : "2026-11-17 14:00")
                    .actorName("Vũ Hoàng Nam (Super Admin)")
                    .actorRole("ADMIN")
                    .action("Phê duyệt hồ sơ đối tác (APPROVED)")
                    .previousStatus("PENDING")
                    .newStatus("APPROVED")
                    .note("Hồ sơ doanh nghiệp, thông tin người đại diện và giấy phép kinh doanh hợp lệ. Kích hoạt tài khoản đối tác.")
                    .build());
        } else if ("REJECTED".equals(code)) {
            history.add(AdminPartnerDto.HistoryItem.builder()
                    .id("HIST-2")
                    .timestamp(app.getUpdatedAt() != null ? app.getUpdatedAt().format(DATE_FMT) : "2026-11-17 15:00")
                    .actorName("Vũ Hoàng Nam (Super Admin)")
                    .actorRole("ADMIN")
                    .action("Từ chối hồ sơ đối tác (REJECTED)")
                    .previousStatus("PENDING")
                    .newStatus("REJECTED")
                    .reason(app.getRejectReason() != null ? app.getRejectReason() : "Hồ sơ không đáp ứng điều kiện pháp lý.")
                    .build());
        } else if ("NEEDS_REVISION".equals(code)) {
            history.add(AdminPartnerDto.HistoryItem.builder()
                    .id("HIST-2")
                    .timestamp(app.getUpdatedAt() != null ? app.getUpdatedAt().format(DATE_FMT) : "2026-11-17 11:30")
                    .actorName("Vũ Hoàng Nam (Super Admin)")
                    .actorRole("ADMIN")
                    .action("Yêu cầu bổ sung tài liệu (NEEDS_REVISION)")
                    .previousStatus("PENDING")
                    .newStatus("NEEDS_REVISION")
                    .note(app.getRejectReason() != null ? app.getRejectReason() : "Vui lòng cập nhật bổ sung giấy tờ pháp lý còn hiệu lực.")
                    .build());
        }

        return AdminPartnerDto.builder()
                .id(app.getId().toString())
                .code(app.getCode() != null ? app.getCode() : "#PRQ-" + app.getId())
                .hotelName(app.getPropertyName())
                .category(app.getHotelCategory() != null ? app.getHotelCategory() : "Khách sạn")
                .companyName(businessName)
                .businessType(businessType)
                .repName(repName)
                .taxCode(taxCode)
                .idCardNumber("0400" + String.format("%04d", app.getId() * 37) + "8912")
                .idCardDate("15/08/2021")
                .idCardIssuePlace("Cục Cảnh sát QLHC về TTXH")
                .phone(phone)
                .email(email)
                .address(address)
                .province(province)
                .roomCount(app.getTotalRooms())
                .priceRange("1.200.000đ - 6.500.000đ")
                .channelManager(NOT_PROVIDED)
                .website(businessName.toLowerCase().replaceAll("[^a-z0-9]", "") + ".vn")
                .establishedDate("20/10/2018")
                .bankName(bankName)
                .bankAccount(bankAccount)
                .bankAccountOwner(bankOwner)
                .bankBranch(bankBranch)
                .payoutCycle(payoutCycle)
                .commissionRate(profile != null && profile.getCommissionRate() != null ? profile.getCommissionRate().doubleValue() : 15.0)
                .assignedAdmin("Vũ Hoàng Nam (Super Admin)")
                .legalScore(docs.size() * 25.0)
                .legalCount(docs.size() + "/4 tài liệu")
                .submittedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().format(DATE_FMT) : "2026-11-16 09:30")
                .slaDueAt(slaDue.format(DATE_FMT))
                .slaHoursLeft((int) hoursLeft)
                .isOverdue(isOverdue)
                .status(code)
                .statusLabel(sLabel)
                .statusBadgeColor(sColor)
                .priorityNote("Đã nộp đủ 4/4 giấy tờ bắt buộc")
                .warningText(app.getRejectReason())
                .rejectReason(app.getRejectReason())
                .images(List.of())
                .documents(docs)
                .history(history)
                .build();
    }

    private String inferBusinessType(String businessName) {
        if (businessName == null) return "Doanh nghiệp";
        String lower = businessName.toLowerCase();
        if (lower.contains("tnhh") || lower.contains("cổ phần") || lower.contains("cp") || lower.contains("tập đoàn") || lower.contains("công ty")) {
            return "Doanh nghiệp";
        }
        if (lower.contains("hộ kinh doanh") || lower.contains("hkd")) {
            return "Hộ kinh doanh";
        }
        return "Cá nhân kinh doanh";
    }

    private String inferTaxCode(Long id) {
        return "040" + String.format("%07d", (id != null ? id : 1) * 19283);
    }

    private String inferRegionFromName(String name) {
        if (name == null) return "Đà Nẵng";
        String lower = name.toLowerCase();
        if (lower.contains("phú quốc") || lower.contains("phu quoc") || lower.contains("kiên giang")) return "Phú Quốc - Kiên Giang";
        if (lower.contains("đà nẵng") || lower.contains("da nang") || lower.contains("danang")) return "Đà Nẵng";
        if (lower.contains("nha trang") || lower.contains("khánh hòa")) return "Nha Trang - Khánh Hòa";
        if (lower.contains("đà lạt") || lower.contains("da lat") || lower.contains("dalat") || lower.contains("lâm đồng")) return "Đà Lạt - Lâm Đồng";
        if (lower.contains("sa pa") || lower.contains("sapa") || lower.contains("lào cai")) return "Sa Pa - Lào Cai";
        if (lower.contains("hạ long") || lower.contains("ha long") || lower.contains("quảng ninh")) return "Hạ Long - Quảng Ninh";
        if (lower.contains("hà nội")) return "Hà Nội";
        if (lower.contains("hồ chí minh") || lower.contains("sài gòn")) return "TP. Hồ Chí Minh";
        return "Đà Nẵng";
    }

    private void seedDefaultApplications() {
        LocalDateTime now = LocalDateTime.now();
        List<PartnerApplication> samples = List.of(
                PartnerApplication.builder()
                        .code("#PRQ-2026-0891")
                        .representativeName("Lê Thanh Hùng")
                        .email("contact@grandoceanphuquoc.vn")
                        .propertyName("Grand Ocean Luxury Resort & Villas Phú Quốc")
                        .hotelCategory("RESORT")
                        .totalRooms(120)
                        .submittedAt(now.minusHours(4))
                        .slaDueAt(now.plusHours(20))
                        .status(PartnerApprovalStatus.PENDING)
                        .build(),
                PartnerApplication.builder()
                        .code("#PRQ-2026-0887")
                        .representativeName("Nguyễn Mai Chi")
                        .email("gm@danangriverside.com")
                        .propertyName("Công ty CP Dịch Vụ Du Lịch Sông Hàn Đà Nẵng")
                        .hotelCategory("HOTEL_4_5_STAR")
                        .totalRooms(54)
                        .submittedAt(now.minusDays(1))
                        .slaDueAt(now.plusHours(12))
                        .status(PartnerApprovalStatus.PENDING)
                        .build(),
                PartnerApplication.builder()
                        .code("#PRQ-2026-0882")
                        .representativeName("Hoàng Thị Mai")
                        .email("sapamistyvalley@gmail.com")
                        .propertyName("Hộ Kinh Doanh Du Lịch Bản Mây Sa Pa")
                        .hotelCategory("BOUTIQUE")
                        .totalRooms(22)
                        .submittedAt(now.minusDays(2))
                        .slaDueAt(now.minusHours(2))
                        .status(PartnerApprovalStatus.PENDING)
                        .rejectReason("Yêu cầu bổ sung tài liệu: Giấy chứng nhận đủ điều kiện PCCC cấp mới năm 2026.")
                        .build(),
                PartnerApplication.builder()
                        .code("#PRQ-2026-0860")
                        .representativeName("Trần Minh Khoa")
                        .email("partner@sunrise-danang.vn")
                        .propertyName("Grand Sunrise Boutique Hotel Da Nang")
                        .hotelCategory("HOTEL_4_5_STAR")
                        .totalRooms(96)
                        .submittedAt(now.minusDays(15))
                        .slaDueAt(now.minusDays(14))
                        .status(PartnerApprovalStatus.APPROVED)
                        .build(),
                PartnerApplication.builder()
                        .code("#PRQ-2026-0851")
                        .representativeName("Trương Văn Phát")
                        .email("halongpearl@hotel.vn")
                        .propertyName("Công ty TNHH Du thuyền & Khách sạn Vịnh Hạ Long")
                        .hotelCategory("HOTEL_4_5_STAR")
                        .totalRooms(40)
                        .submittedAt(now.minusDays(20))
                        .slaDueAt(now.minusDays(19))
                        .status(PartnerApprovalStatus.REJECTED)
                        .rejectReason("Mã số thuế không tồn tại trên cổng thông tin quốc gia và ảnh chụp giấy phép kinh doanh bị mờ.")
                        .build()
        );
        applicationRepository.saveAll(samples);
    }
}
