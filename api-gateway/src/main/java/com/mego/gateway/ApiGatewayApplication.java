package com.mego.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Điểm khởi chạy chính của dịch vụ API Gateway (Spring Cloud Gateway).
 */
@SpringBootApplication
public class ApiGatewayApplication {

    /**
     * Hàm main khởi động ứng dụng API Gateway lắng nghe các request từ phía Client.
     */
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}

