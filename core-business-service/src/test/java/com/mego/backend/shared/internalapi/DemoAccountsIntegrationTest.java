package com.mego.backend.shared.internalapi;

import com.mego.backend.auth.internal.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Các tài khoản mẫu dùng để test (khách, đối tác, quản trị) phải luôn có sẵn với đúng mật khẩu quen thuộc
 * khi dữ liệu mẫu bật (mặc định), kể cả khi triển khai lên link internet để thử nghiệm.
 */
@SpringBootTest
class DemoAccountsIntegrationTest {

    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;

    private static final Map<String, String> DEMO = Map.of(
            "customer@mego.vn", "Customer@123",
            "khachhang@gmail.com", "12345678",
            "partner@mego.vn", "Partner@123",
            "partner@sunrise-danang.vn", "MeGo@2025",
            "partner.pending@mego.vn", "Partner@123",
            "partner.rejected@mego.vn", "Partner@123",
            "admin@mego.vn", "Admin@123");

    @Test
    void sampleAccountsExistWithTheirKnownPasswords() {
        DEMO.forEach((email, password) -> {
            var user = users.findByEmail(email);
            assertThat(user).as("thiếu tài khoản mẫu %s", email).isPresent();
            assertThat(encoder.matches(password, user.get().getPasswordHash())).as("sai mật khẩu mẫu của %s", email).isTrue();
        });
        assertThat(users.findByEmail("admin@mego.vn").orElseThrow().getRole().name()).isEqualTo("ADMIN");
    }
}
