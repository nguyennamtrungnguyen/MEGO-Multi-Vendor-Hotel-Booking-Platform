package com.mego.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm tra migration Flyway khớp entity trên MariaDB THẬT: chạy toàn bộ db/migration trên CSDL trống rồi để Hibernate
 * validate. Thêm hoặc sửa entity mà quên viết migration thì test này đỏ với thông báo "missing column/table".
 *
 * Chỉ chạy khi có biến môi trường MEGO_TEST_MARIADB_URL (CI bật MariaDB dịch vụ và đặt biến này); ở máy dev không có thì
 * bị bỏ qua. Chạy thử trên máy: đặt MEGO_TEST_MARIADB_URL=jdbc:mariadb://localhost:3306/mego_ci (CSDL phải TRỐNG),
 * MEGO_TEST_MARIADB_USER và MEGO_TEST_MARIADB_PASSWORD.
 */
@EnabledIfEnvironmentVariable(named = "MEGO_TEST_MARIADB_URL", matches = ".+")
@SpringBootTest
class SchemaMigrationTest {

    @DynamicPropertySource
    static void realMariaDb(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("MEGO_TEST_MARIADB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("MEGO_TEST_MARIADB_USER", "root"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("MEGO_TEST_MARIADB_PASSWORD", ""));
        registry.add("spring.datasource.driver-class-name", () -> "org.mariadb.jdbc.Driver");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.MariaDBDialect");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void migrationsApplyOnAnEmptyDatabaseAndMatchTheEntities() {
        // Nếu tới đây thì context đã lên: Flyway đã chạy mọi migration và Hibernate validate không báo thiếu gì
        Integer failed = jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0", Integer.class);
        Integer applied = jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1", Integer.class);
        assertThat(failed).isZero();
        assertThat(applied).isGreaterThanOrEqualTo(1);
    }
}
