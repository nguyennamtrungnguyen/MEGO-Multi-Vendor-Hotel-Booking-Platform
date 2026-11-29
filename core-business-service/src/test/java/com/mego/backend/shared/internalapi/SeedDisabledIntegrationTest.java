package com.mego.backend.shared.internalapi;

import com.mego.backend.auth.internal.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khi tắt dữ liệu mẫu (app.seed.enabled=false, dùng cho production thật): không có tài khoản hay khách sạn mẫu,
 * dữ liệu tham chiếu vẫn đầy đủ, và quản trị viên đầu tiên được tạo từ biến môi trường (chỉ khi chưa tồn tại).
 * Dùng CSDL H2 riêng để không ảnh hưởng các test khác.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:seed_disabled_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "app.seed.enabled=false",
        "app.bootstrap-admin.email=Chu.He.Thong@Example.com",
        "app.bootstrap-admin.password=Mot-Mat-Khau-Rat-Dai-123"
})
class SeedDisabledIntegrationTest {

    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void noSampleAccountsOrHotelsButReferenceDataAndBootstrapAdminExist() {
        assertThat(users.findByEmail("admin@mego.vn")).isEmpty();
        assertThat(users.findByEmail("customer@mego.vn")).isEmpty();
        assertThat(count("hotel_hotels")).isZero();

        // Dữ liệu tham chiếu ứng dụng cần để chạy
        assertThat(count("promotion_member_tiers")).isPositive();
        assertThat(count("hotel_catalog_amenities")).isPositive();
        assertThat(count("hotel_destinations")).isPositive();

        // Quản trị viên đầu tiên: email chuẩn hóa chữ thường, mật khẩu băm, vai trò ADMIN
        var boss = users.findByEmail("chu.he.thong@example.com").orElseThrow();
        assertThat(boss.getRole().name()).isEqualTo("ADMIN");
        assertThat(boss.isEmailVerified()).isTrue();
        assertThat(encoder.matches("Mot-Mat-Khau-Rat-Dai-123", boss.getPasswordHash())).isTrue();
    }

    private int count(String table) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return n == null ? 0 : n;
    }
}
