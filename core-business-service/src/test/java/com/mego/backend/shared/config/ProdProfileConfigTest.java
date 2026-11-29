package com.mego.backend.shared.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Profile production không được có giá trị mặc định cho khóa bí mật và địa chỉ web:
 * thiếu biến môi trường thì dịch vụ phải từ chối khởi động, không được chạy bằng khóa công khai trong mã nguồn.
 */
class ProdProfileConfigTest {

    @Test
    void productionProfileRequiresSecretsFromTheEnvironment() throws Exception {
        Properties props = new Properties();
        try (InputStream in = new ClassPathResource("application-prod.properties").getInputStream()) {
            props.load(in);
        }
        for (String key : List.of("jwt.secret", "app.internal.token", "app.cors.allowed-origins", "app.frontend-url")) {
            // "${TEN_BIEN}" không kèm ":mac-dinh"
            assertThat(props.getProperty(key)).as("Khóa %s phải bắt buộc lấy từ biến môi trường", key).matches("\\$\\{[A-Z_]+}");
        }
    }
}
