package com.mego.ai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Profile production không được có token nội bộ mặc định: thiếu biến môi trường thì dịch vụ phải từ chối khởi động,
 * không được chạy bằng token công khai trong mã nguồn.
 */
class ProdProfileConfigTest {

    @Test
    void productionProfileRequiresInternalTokenFromTheEnvironment() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-prod.yml"));
        Properties props = yaml.getObject();
        assertThat(props).isNotNull();
        // "${TEN_BIEN}" không kèm ":mac-dinh"
        assertThat(props.getProperty("ai.core.internal-token")).matches("\\$\\{[A-Z_]+}");
    }
}
