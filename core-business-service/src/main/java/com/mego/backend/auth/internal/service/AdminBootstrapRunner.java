package com.mego.backend.auth.internal.service;

import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Tạo tài khoản quản trị đầu tiên cho môi trường mới (production không có tài khoản mẫu), từ biến môi trường
 * BOOTSTRAP_ADMIN_EMAIL và BOOTSTRAP_ADMIN_PASSWORD. Chỉ TẠO khi email chưa tồn tại; không bao giờ đổi mật khẩu
 * hay vai trò của tài khoản đã có. Không đặt hai biến này thì không làm gì.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrapRunner implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 12;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap-admin.email:}")
    private String email;

    @Value("${app.bootstrap-admin.password:}")
    private String password;

    @Value("${app.bootstrap-admin.name:Quản trị viên MeGo}")
    private String fullName;

    @Override
    public void run(ApplicationArguments args) {
        boolean hasEmail = email != null && !email.isBlank();
        boolean hasPassword = password != null && !password.isBlank();
        if (!hasEmail && !hasPassword) {
            return;
        }
        if (!hasEmail || !hasPassword) {
            log.warn("[AdminBootstrap] Cần đặt CẢ BOOTSTRAP_ADMIN_EMAIL và BOOTSTRAP_ADMIN_PASSWORD; bỏ qua việc tạo quản trị viên.");
            return;
        }
        String normalized = email.trim().toLowerCase();
        if (password.length() < MIN_PASSWORD_LENGTH) {
            // Dừng khởi động: không để hệ thống chạy với một mật khẩu quản trị yếu mà người vận hành tưởng là đã đặt
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD phải dài từ " + MIN_PASSWORD_LENGTH + " ký tự.");
        }
        if (userRepository.findByEmail(normalized).isPresent()) {
            log.info("[AdminBootstrap] Tài khoản {} đã tồn tại, giữ nguyên.", normalized);
            return;
        }
        userRepository.save(User.builder()
                .email(normalized)
                .passwordHash(passwordEncoder.encode(password))
                .fullName(fullName == null || fullName.isBlank() ? "Quản trị viên MeGo" : fullName.trim())
                .phone("")
                .nationality("Việt Nam")
                .role(RoleName.ADMIN)
                .status(UserStatus.ACTIVE)
                .emailVerified(true)
                .loyaltyPoints(0)
                .build());
        log.info("[AdminBootstrap] Đã tạo tài khoản quản trị {}.", normalized);
    }
}
