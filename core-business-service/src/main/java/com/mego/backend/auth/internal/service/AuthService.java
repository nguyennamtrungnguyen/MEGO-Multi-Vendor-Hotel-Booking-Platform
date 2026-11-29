package com.mego.backend.auth.internal.service;

import com.mego.backend.shared.security.JwtProvider;
import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.dto.request.ForgotPasswordRequest;
import com.mego.backend.auth.internal.dto.request.LoginRequest;
import com.mego.backend.auth.internal.dto.request.RegisterRequest;
import com.mego.backend.auth.internal.dto.request.ResetPasswordRequest;
import com.mego.backend.auth.internal.dto.request.VerifyOtpRequest;
import com.mego.backend.auth.internal.dto.response.AuthResponse;
import com.mego.backend.auth.internal.dto.response.ForgotPasswordResponse;
import com.mego.backend.auth.internal.dto.response.ResetPasswordResponse;
import com.mego.backend.auth.internal.entity.EmailOtpCode;
import com.mego.backend.auth.internal.entity.PasswordResetToken;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.EmailOtpCodeRepository;
import com.mego.backend.auth.internal.repository.PasswordResetTokenRepository;
import com.mego.backend.auth.internal.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Service xử lý nghiệp vụ đăng ký và đăng nhập cho MeGo.
 *
 * <h3>Luồng đăng ký:</h3>
 * <ol>
 *   <li>Kiểm tra email chưa tồn tại.</li>
 *   <li>Tạo User với status {@code PENDING_VERIFICATION}.</li>
 *   <li>Tạo OTP 6 số, lưu DB, gửi email bất đồng bộ.</li>
 *   <li>Client gọi {@code /verify-otp} → kích hoạt tài khoản → trả JWT.</li>
 * </ol>
 *
 * <h3>Luồng đăng nhập:</h3>
 * <ol>
 *   <li>Xác thực email + password qua {@link AuthenticationManager}.</li>
 *   <li>Kiểm tra tài khoản ACTIVE và emailVerified.</li>
 *   <li>Trả JWT ngay (không cần OTP lần 2).</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final int OTP_EXPIRY_MINUTES = 10;

    private final UserRepository          userRepository;
    private final EmailOtpCodeRepository  otpRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder         passwordEncoder;
    private final AuthenticationManager   authenticationManager;
    private final JwtProvider             jwtProvider;
    private final EmailService            emailService;
    private final JdbcTemplate            jdbcTemplate;

    /** Địa chỉ frontend dùng trong link email (đặt lại mật khẩu, lời mời nhân viên). */
    @org.springframework.beans.factory.annotation.Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    /** Lời mời nhân viên có hiệu lực 72 giờ (link đặt lại mật khẩu thường chỉ 30 phút). */
    private static final int STAFF_INVITE_HOURS = 72;

    // -----------------------------------------------------------------------
    // ĐĂNG KÝ – Bước 1: Tạo tài khoản & gửi OTP
    // -----------------------------------------------------------------------

    /**
     * Tạo tài khoản mới và gửi OTP xác minh email.
     *
     * @throws IllegalArgumentException nếu email đã tồn tại
     */
    @Transactional
    public void register(RegisterRequest req) {
        // 1. Kiểm tra email trùng
        if (userRepository.existsByEmail(req.getEmail())) {
            throw new IllegalArgumentException("Email '" + req.getEmail() + "' đã được đăng ký.");
        }

        // 2. Tạo User với status PENDING_VERIFICATION
        User user = User.builder()
                .email(req.getEmail())
                .passwordHash(passwordEncoder.encode(req.getPassword()))
                .fullName(req.getFullName())
                .phone(req.getPhone())
                .role(RoleName.CUSTOMER)
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .loyaltyPoints(0)
                .build();
        userRepository.save(user);
        log.info("[AuthService] Đã tạo user: {}", req.getEmail());

        // 3. Gửi OTP xác minh
        sendOtp(req.getEmail(), req.getFullName());
    }

    // -----------------------------------------------------------------------
    // ĐĂNG KÝ – Bước 2: Xác minh OTP → kích hoạt + trả JWT
    // -----------------------------------------------------------------------

    /**
     * Xác minh OTP đăng ký. Nếu đúng → kích hoạt tài khoản → trả JWT.
     *
     * @throws IllegalArgumentException nếu OTP sai, hết hạn, hoặc email không tồn tại
     */
    @Transactional
    public AuthResponse verifyOtp(VerifyOtpRequest req) {
        // 1. Tìm OTP hợp lệ
        EmailOtpCode otpCode = otpRepository.findLatestValidOtp(req.getEmail(), LocalDateTime.now())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Mã OTP không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu gửi lại."));

        // 2. So sánh OTP
        if (!otpCode.getOtpCode().equals(req.getOtp())) {
            throw new IllegalArgumentException("Mã OTP không đúng.");
        }

        // 3. Đánh dấu OTP đã dùng
        otpCode.setUsed(true);
        otpRepository.save(otpCode);

        // 4. Kích hoạt tài khoản
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại."));
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);
        userRepository.save(user);
        log.info("[AuthService] Kích hoạt tài khoản: {}", req.getEmail());

        // 5. Tạo JWT và trả về (nhúng userId và role cho API Gateway)
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                user.getEmail(), null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                        "ROLE_" + user.getRole().name()))
        );
        String jwt = jwtProvider.generateToken(authentication, user.getId(), user.getRole().name());

        return AuthResponse.builder()
                .jwt(jwt)
                .message("Xác minh thành công! Chào mừng bạn đến với MeGo.")
                .role(user.getRole())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .avatarUrl(user.getAvatarUrl())
                // Đối tác vừa đăng ký xác minh OTP: frontend cần trạng thái duyệt để đưa về trang theo dõi hồ sơ
                .approvalStatus(partnerApprovalStatus(user))
                .build();
    }

    /** Trạng thái duyệt hồ sơ đối tác (PENDING / APPROVED / REJECTED...) cho tài khoản PARTNER; vai trò khác → null. */
    private String partnerApprovalStatus(User user) {
        if (user.getRole() != RoleName.PARTNER || user.getId() == null) return null;
        try {
            java.util.List<String> statuses = jdbcTemplate.queryForList(
                    "SELECT approval_status FROM partner_profiles WHERE user_id = ? LIMIT 1",
                    String.class,
                    user.getId()
            );
            return statuses.isEmpty() ? null : statuses.get(0);
        } catch (Exception ex) {
            log.debug("[AuthService] Không lấy được approval_status cho partner {}: {}", user.getEmail(), ex.getMessage());
            return null;
        }
    }

    // -----------------------------------------------------------------------
    // GỬI LẠI OTP
    // -----------------------------------------------------------------------

    /**
     * Gửi lại OTP cho email (vô hiệu OTP cũ trước khi gửi mới).
     *
     * @throws IllegalArgumentException nếu email không tồn tại hoặc đã xác minh
     */
    @Transactional
    public void resendOtp(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại."));

        if (user.isEmailVerified()) {
            throw new IllegalArgumentException("Tài khoản đã được xác minh rồi.");
        }

        sendOtp(email, user.getFullName());
    }

    // -----------------------------------------------------------------------
    // ĐĂNG NHẬP
    // -----------------------------------------------------------------------

    /**
     * Đăng nhập bằng email + password. Trả JWT nếu thành công.
     *
     * @throws org.springframework.security.core.AuthenticationException nếu sai thông tin
     * @throws IllegalStateException nếu tài khoản chưa xác minh hoặc bị khóa
     */
    public AuthResponse login(LoginRequest req) {
        // 1. Kiểm tra email tồn tại trước để đưa ra thông báo rõ ràng
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Email hoặc mật khẩu không đúng."));

        // 2. Kiểm tra trạng thái tài khoản
        if (!user.isEmailVerified() || user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException(
                    "Tài khoản chưa xác minh email. Vui lòng kiểm tra hộp thư và nhập mã OTP.");
        }
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new IllegalStateException(
                    "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ hỗ trợ.");
        }

        // 3. Xác thực email + password (Spring Security kiểm tra password hash)
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.getEmail(), req.getPassword())
        );

        // 4. Sinh JWT (nhúng userId và role cho API Gateway)
        String jwt = jwtProvider.generateToken(authentication, user.getId(), user.getRole().name());
        try {
            // Chỉ là thông tin phụ: không để việc ghi giờ đăng nhập làm hỏng một lần đăng nhập đã xác thực đúng
            userRepository.touchLastLogin(user.getId(), LocalDateTime.now());
        } catch (Exception e) {
            log.warn("[AuthService] Không ghi được giờ đăng nhập của {}: {}", req.getEmail(), e.getMessage());
        }
        log.info("[AuthService] Đăng nhập thành công: {}", req.getEmail());

        String approvalStatus = partnerApprovalStatus(user);

        return AuthResponse.builder()
                .jwt(jwt)
                .message("Đăng nhập thành công!")
                .role(user.getRole())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .avatarUrl(user.getAvatarUrl())
                .approvalStatus(approvalStatus)
                .build();
    }

    // -----------------------------------------------------------------------
    // QUÊN VÀ ĐẶT LẠI MẬT KHẨU
    // -----------------------------------------------------------------------

    /**
     * Gửi yêu cầu đặt lại mật khẩu. Luôn trả lời trung tính vì lý do bảo mật.
     */
    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        userRepository.findByEmail(email).ifPresent(user -> {
            // Vô hiệu token cũ
            passwordResetTokenRepository.invalidateAllByEmail(email);

            // Tạo token mới
            String token = UUID.randomUUID().toString().replace("-", "");
            PasswordResetToken resetToken = PasswordResetToken.builder()
                    .email(email)
                    .token(token)
                    .expiredAt(LocalDateTime.now().plusMinutes(30))
                    .used(false)
                    .build();
            passwordResetTokenRepository.save(resetToken);

            String resetLink = frontendUrl + "/reset-password?token=" + token;
            emailService.sendPasswordResetEmail(email, resetLink, user.getFullName());
            log.info("[AuthService] Đã tạo reset token cho email: {}", email);
        });

        return ForgotPasswordResponse.builder()
                .success(true)
                .message("Nếu email tồn tại trên hệ thống, chúng tôi đã gửi liên kết khôi phục mật khẩu.")
                .cooldownSeconds(60)
                .build();
    }

    /**
     * Gửi (hoặc gửi lại) lời mời cho nhân viên đối tác: tạo token đặt mật khẩu hạn 72 giờ và email link
     * {@code /reset-password?token=...}. Nhân viên đặt mật khẩu xong thì tài khoản được kích hoạt ({@link #resetPassword}).
     */
    @Transactional
    public void sendStaffInvite(String email, String fullName, String partnerName) {
        String normalized = email.trim().toLowerCase();
        passwordResetTokenRepository.invalidateAllByEmail(normalized);
        String token = UUID.randomUUID().toString().replace("-", "");
        passwordResetTokenRepository.save(PasswordResetToken.builder()
                .email(normalized)
                .token(token)
                .expiredAt(LocalDateTime.now().plusHours(STAFF_INVITE_HOURS))
                .used(false)
                .build());
        String link = frontendUrl + "/reset-password?token=" + token;
        emailService.sendStaffInviteEmail(normalized, link, fullName, partnerName, STAFF_INVITE_HOURS);
        log.info("[AuthService] Đã gửi lời mời nhân viên tới: {}", normalized);
    }

    /**
     * Xác minh token khôi phục mật khẩu.
     */
    public boolean validateResetToken(String token) {
        if (token == null || token.isBlank()) return false;
        return passwordResetTokenRepository.findValidToken(token, LocalDateTime.now()).isPresent();
    }

    /**
     * Đặt lại mật khẩu với token.
     */
    @Transactional
    public ResetPasswordResponse resetPassword(ResetPasswordRequest req) {
        PasswordResetToken resetToken = passwordResetTokenRepository
                .findValidToken(req.getToken(), LocalDateTime.now())
                .orElseThrow(() -> new IllegalArgumentException("Mã khôi phục không hợp lệ hoặc đã hết hạn."));

        if (!req.getNewPassword().equals(req.getConfirmPassword()) && req.getConfirmPassword() != null) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }

        User user = userRepository.findByEmail(resetToken.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại."));

        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        // Nhân viên đối tác được mời: đặt mật khẩu qua link email = đã xác minh email → kích hoạt tài khoản
        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            user.setStatus(UserStatus.ACTIVE);
            user.setEmailVerified(true);
        }
        userRepository.save(user);

        resetToken.setUsed(true);
        passwordResetTokenRepository.save(resetToken);

        log.info("[AuthService] Đã đặt lại mật khẩu thành công cho: {}", user.getEmail());

        return ResetPasswordResponse.builder()
                .success(true)
                .message("Mật khẩu đã được cập nhật thành công. Vui lòng đăng nhập bằng mật khẩu mới.")
                .build();
    }

    // -----------------------------------------------------------------------
    // Private helper
    // -----------------------------------------------------------------------

    /**
     * Tạo OTP mới, vô hiệu OTP cũ, lưu DB, gửi email (async).
     */
    private void sendOtp(String email, String fullName) {
        // Vô hiệu OTP cũ chưa dùng
        otpRepository.invalidateAllByEmail(email);

        // Tạo OTP mới bằng SecureRandom (an toàn hơn java.util.Random)
        String otp = generateSecureOtp();

        EmailOtpCode otpCode = EmailOtpCode.builder()
                .email(email)
                .otpCode(otp)
                .expiredAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES))
                .used(false)
                .build();
        otpRepository.save(otpCode);

        // Gửi email (bất đồng bộ – không block luồng chính)
        emailService.sendOtpEmail(email, otp, fullName);
        log.info("[AuthService] Đã gửi OTP tới: {}", email);
    }

    /** Tạo chuỗi OTP 6 chữ số bằng SecureRandom (không dùng java.util.Random). */
    private String generateSecureOtp() {
        SecureRandom random = new SecureRandom();
        int otpValue = 100000 + random.nextInt(900000); // 100000 – 999999
        return String.valueOf(otpValue);
    }
}
