package com.mego.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Điểm khởi chạy chính của dịch vụ AI (ai-service) phụ trách AI Chatbox RAG và AI Vector Search.
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
public class AiServiceApplication {

    /**
     * Hàm main khởi động ứng dụng Spring Boot cho ai-service.
     */
    public static void main(String[] args) {
        SpringApplication.run(AiServiceApplication.class, args);
    }
}

