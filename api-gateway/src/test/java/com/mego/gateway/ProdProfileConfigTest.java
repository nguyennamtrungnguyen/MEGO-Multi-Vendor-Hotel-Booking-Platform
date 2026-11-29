package com.mego.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Profile production không được có giá trị mặc định cho khóa JWT và địa chỉ web:
 * thiếu biến môi trường thì gateway phải từ chối khởi động, không được chạy bằng khóa công khai trong mã nguồn.
 */
class ProdProfileConfigTest {

    @Test
    void productionProfileRequiresSecretsFromTheEnvironment() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-prod.yml"));
        Properties props = yaml.getObject();
        assertThat(props).isNotNull();
        for (String key : List.of("jwt.secret", "app.cors.allowed-origins")) {
            // "${TEN_BIEN}" không kèm ":mac-dinh"
            assertThat(props.getProperty(key)).as("Khóa %s phải bắt buộc lấy từ biến môi trường", key).matches("\\$\\{[A-Z_]+}");
        }
    }
}
