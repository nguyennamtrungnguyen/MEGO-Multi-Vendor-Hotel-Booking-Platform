package com.mego.backend.partner.internal.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.auth.internal.service.AuthService;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.dto.ApplicationDocumentDto;
import com.mego.backend.partner.internal.dto.OnboardingRequest;
import com.mego.backend.partner.internal.dto.PartnerApplicationDto;
import com.mego.backend.partner.internal.entity.PartnerApplication;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerApplicationRepository;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.shared.dto.UploadResponseDto;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import com.mego.backend.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Đăng ký đối tác: tạo tài khoản PARTNER (chờ xác minh email bằng OTP), hồ sơ đối tác và hồ sơ đăng ký
 * kèm giấy tờ thật. Đối tác đăng nhập được sau khi xác minh OTP, nhưng chỉ xem được trạng thái hồ sơ
 * cho đến khi admin duyệt ({@link PartnerAuthHelper} chặn các API quản lý).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerOnboardingService {

    /** Các giấy tờ bắt buộc (khớp REQUIRED_DOCUMENTS ở frontend). */
    public static final List<String> REQUIRED_DOCUMENTS = List.of("ID_FRONT", "ID_BACK", "BUSINESS_LICENSE", "FIRE_SAFETY");
    private static final Set<String> DOCUMENT_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");
    private static final long MAX_DOCUMENT_BYTES = 15L * 1024 * 1024;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("^(0|\\+84)(3|5|7|8|9)\\d{8}$");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final PartnerApplicationRepository applicationRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PartnerAuthHelper authHelper;
    private final FileStorageService fileStorageService;
    private final AuthService authService;

    /**
     * @param documents file giấy tờ theo loại (ID_FRONT, ID_BACK, BUSINESS_LICENSE, FIRE_SAFETY)
     */
    @Transactional
    public PartnerApplicationDto submitApplication(OnboardingRequest req, Map<String, MultipartFile> documents) {
        validate(req);
        String email = req.getEmail().trim().toLowerCase();
        int totalRooms = Integer.parseInt(req.getTotalRooms().trim());

        // Giấy tờ: đủ 4 loại, đúng định dạng / dung lượng
        Map<String, MultipartFile> docs = documents != null ? documents : Map.of();
        List<String> missing = REQUIRED_DOCUMENTS.stream()
                .filter(c -> docs.get(c) == null || docs.get(c).isEmpty()).toList();
        if (!missing.isEmpty()) {
            throw new BadRequestException("Thiếu giấy tờ bắt buộc: " + String.join(", ", missing) + ".");
        }

        Optional<User> existing = userRepository.findByEmail(email);
        User user;
        boolean newAccount;
        if (existing.isPresent()) {
            // Chỉ cho nộp lại khi hồ sơ trước bị từ chối / yêu cầu bổ sung, và phải đúng mật khẩu chủ tài khoản
            user = existing.get();
            PartnerApplication last = applicationRepository.findTopByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
            boolean canResubmit = user.getRole() == RoleName.PARTNER && last != null
                    && (last.getStatus() == PartnerApprovalStatus.REJECTED
                        || (last.getStatus() == PartnerApprovalStatus.PENDING && last.getRejectReason() != null));
            if (!canResubmit) {
                throw new BadRequestException("Email này đã được đăng ký cho một cơ sở lưu trú khác. Vui lòng đăng nhập hoặc dùng email khác.");
            }
            if (!passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
                throw new BadRequestException("Email đã có tài khoản đối tác: vui lòng nhập đúng mật khẩu hiện tại để nộp lại hồ sơ.");
            }
            newAccount = false;
        } else {
            user = userRepository.save(User.builder()
                    .email(email)
                    .passwordHash(passwordEncoder.encode(req.getPassword()))
                    .fullName(req.getRepresentativeName().trim())
                    .phone(req.getPhone().replaceAll("\\s+", ""))
                    .role(RoleName.PARTNER)
                    .status(UserStatus.PENDING_VERIFICATION)
                    .emailVerified(false)
                    .build());
            newAccount = true;
        }

        List<ApplicationDocumentDto> storedDocs = storeDocuments(docs);

        PartnerProfile profile = partnerProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> PartnerProfile.builder().userId(user.getId()).build());
        profile.setBusinessName(req.getPropertyName().trim());
        profile.setAddress(req.getAddress().trim());
        profile.setContactPhone(req.getPhone().replaceAll("\\s+", ""));
        profile.setBankName(req.getBankCode());
        profile.setBankAccountNumber(req.getAccountNumber());
        profile.setBankAccountHolder(req.getAccountHolder().trim());
        profile.setApprovalStatus(PartnerApprovalStatus.PENDING);
        profile.setRejectReason(null);
        profile.setLegalDocumentUrls(new ArrayList<>(storedDocs.stream().map(ApplicationDocumentDto::getUrl).toList()));
        partnerProfileRepository.save(profile);

        PartnerApplication app = applicationRepository.save(PartnerApplication.builder()
                .code("MG-TMP-" + UUID.randomUUID().toString().substring(0, 12))
                .userId(user.getId())
                .representativeName(req.getRepresentativeName().trim())
                .email(email)
                .propertyName(req.getPropertyName().trim())
                .hotelCategory(req.getHotelCategory())
                .totalRooms(totalRooms)
                .submittedAt(LocalDateTime.now())
                .slaDueAt(LocalDateTime.now().plusHours(24))
                .status(PartnerApprovalStatus.PENDING)
                .formSnapshot(toJson(snapshotOf(req)))
                .documentsJson(toJson(storedDocs))
                .build());
        // Mã hồ sơ theo id → không trùng (trước đây random 4 chữ số)
        app.setCode("MG-VN-%d-%04d".formatted(LocalDate.now().getYear(), app.getId()));
        applicationRepository.save(app);

        if (newAccount) {
            // OTP xác minh email (luồng /api/auth/verify-otp có sẵn) → sau đó đăng nhập được
            authService.resendOtp(email);
        }
        log.info("[PartnerOnboarding] Hồ sơ {} của {} đã gửi ({} giấy tờ)", app.getCode(), email, storedDocs.size());
        return toDto(app);
    }

    /** Hồ sơ gần nhất của tài khoản đang đăng nhập (kể cả khi chưa được duyệt); chưa có → 404. */
    @Transactional(readOnly = true)
    public PartnerApplicationDto getMyApplication() {
        User user = authHelper.getCurrentUser();
        PartnerApplication app = applicationRepository.findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .or(() -> applicationRepository.findTopByEmailOrderByCreatedAtDesc(user.getEmail()))
                .orElseThrow(() -> new ResourceNotFoundException("Chưa có hồ sơ đăng ký đối tác."));
        return toDto(app);
    }

    // ── Nội bộ ───────────────────────────────────────────────────────────────

    private void validate(OnboardingRequest r) {
        if (r == null) throw new BadRequestException("Thiếu dữ liệu hồ sơ.");
        if (blank(r.getRepresentativeName()) || r.getRepresentativeName().trim().length() < 4) {
            throw new BadRequestException("Vui lòng nhập họ tên người đại diện pháp luật.");
        }
        if (blank(r.getPhone()) || !PHONE.matcher(r.getPhone().replaceAll("\\s+", "")).matches()) {
            throw new BadRequestException("Số điện thoại Việt Nam gồm 10 số, bắt đầu bằng 03/05/07/08/09.");
        }
        if (blank(r.getEmail()) || !EMAIL.matcher(r.getEmail().trim()).matches()) {
            throw new BadRequestException("Email không hợp lệ.");
        }
        String pw = r.getPassword();
        if (pw == null || pw.length() < 10 || !pw.matches(".*[A-Z].*") || !pw.matches(".*\\d.*") || !pw.matches(".*[^A-Za-z0-9].*")) {
            throw new BadRequestException("Mật khẩu tối thiểu 10 ký tự, gồm chữ hoa, chữ số và ký tự đặc biệt.");
        }
        if (blank(r.getPropertyName())) throw new BadRequestException("Vui lòng nhập tên cơ sở lưu trú.");
        if (blank(r.getHotelCategory())) throw new BadRequestException("Vui lòng chọn loại hình cơ sở lưu trú.");
        if (blank(r.getAddress()) || r.getAddress().trim().length() < 10) throw new BadRequestException("Vui lòng nhập địa chỉ chi tiết.");
        if (blank(r.getTotalRooms()) || !r.getTotalRooms().trim().matches("\\d{1,4}")
                || Integer.parseInt(r.getTotalRooms().trim()) < 1 || Integer.parseInt(r.getTotalRooms().trim()) > 5000) {
            throw new BadRequestException("Số phòng phải là số nguyên từ 1 đến 5.000.");
        }
        if (blank(r.getBankCode()) || blank(r.getAccountHolder())) throw new BadRequestException("Vui lòng nhập đầy đủ thông tin ngân hàng.");
        if (blank(r.getAccountNumber()) || !r.getAccountNumber().matches("\\d{6,19}")) throw new BadRequestException("Số tài khoản gồm 6–19 chữ số.");
        if (!r.isAcceptedTerms()) throw new BadRequestException("Bạn cần đồng ý điều khoản hợp tác.");
    }

    private List<ApplicationDocumentDto> storeDocuments(Map<String, MultipartFile> docs) {
        List<ApplicationDocumentDto> result = new ArrayList<>();
        for (String category : REQUIRED_DOCUMENTS) {
            UploadResponseDto stored = fileStorageService.store(docs.get(category), DOCUMENT_EXTENSIONS, MAX_DOCUMENT_BYTES);
            result.add(ApplicationDocumentDto.builder()
                    .category(category)
                    .fileName(stored.getOriginalName())
                    .size(stored.getSize())
                    .mimeType(stored.getContentType())
                    .url(stored.getUrl())
                    .build());
        }
        return result;
    }

    /** Dữ liệu form để mở lại khi cần bổ sung (không lưu mật khẩu). */
    private static Map<String, Object> snapshotOf(OnboardingRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("representativeName", r.getRepresentativeName());
        m.put("phone", r.getPhone());
        m.put("email", r.getEmail());
        m.put("propertyName", r.getPropertyName());
        m.put("starRating", r.getStarRating());
        m.put("hotelCategory", r.getHotelCategory());
        m.put("address", r.getAddress());
        m.put("totalRooms", r.getTotalRooms());
        m.put("bankCode", r.getBankCode());
        m.put("accountNumber", r.getAccountNumber());
        m.put("accountHolder", r.getAccountHolder());
        m.put("bankBranch", r.getBankBranch());
        m.put("payoutCycle", r.getPayoutCycle());
        m.put("acceptedTerms", r.isAcceptedTerms());
        return m;
    }

    public static List<ApplicationDocumentDto> readDocuments(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new TypeReference<List<ApplicationDocumentDto>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private static Map<String, Object> readSnapshot(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return JSON.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("Không ghi được dữ liệu hồ sơ", e);
        }
    }

    private static boolean blank(String v) {
        return v == null || v.isBlank();
    }

    private PartnerApplicationDto toDto(PartnerApplication app) {
        return PartnerApplicationDto.builder()
                .code(app.getCode())
                .representativeName(app.getRepresentativeName())
                .email(app.getEmail())
                .propertyName(app.getPropertyName())
                .hotelCategory(app.getHotelCategory())
                .totalRooms(app.getTotalRooms())
                .documents(readDocuments(app.getDocumentsJson()))
                .submittedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().toString() : null)
                .slaDueAt(app.getSlaDueAt() != null ? app.getSlaDueAt().toString() : null)
                .status(app.getStatus())
                .rejectReason(app.getRejectReason())
                .formSnapshot(readSnapshot(app.getFormSnapshot()))
                .build();
    }
}
