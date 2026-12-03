package com.mego.backend.shared.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Cấu hình Spring Web MVC phục vụ tài nguyên tĩnh (ảnh và tệp đã tải lên trong thư mục `/uploads/**`).
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${mego.upload.dir:./uploads}")
    private String uploadDir;

    /**
     * Ánh xạ đường dẫn URL `/uploads/**` trỏ trực tiếp tới thư mục lưu trữ tệp vật lý trên máy chủ.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        if (!uploadPath.endsWith("/")) {
            uploadPath += "/";
        }
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(uploadPath);
    }
}

