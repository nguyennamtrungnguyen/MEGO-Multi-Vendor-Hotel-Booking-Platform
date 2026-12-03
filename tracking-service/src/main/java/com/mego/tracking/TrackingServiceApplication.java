package com.mego.tracking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Điểm khởi chạy chính của dịch vụ Tracking (tracking-service) thu thập và thống kê hành vi người dùng trên MongoDB.
 */
@SpringBootApplication
public class TrackingServiceApplication {

    /**
     * Hàm main khởi động ứng dụng Spring Boot cho tracking-service.
     */
    public static void main(String[] args) {
        SpringApplication.run(TrackingServiceApplication.class, args);
    }
}

