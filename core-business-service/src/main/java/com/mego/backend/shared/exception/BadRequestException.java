package com.mego.backend.shared.exception;

/**
 * Ngoại lệ biểu thị dữ liệu hoặc yêu cầu đầu vào từ phía client không hợp lệ (ánh xạ sang HTTP 400).
 */
public class BadRequestException extends RuntimeException {

    /**
     * Khởi tạo ngoại lệ BadRequestException với thông báo lỗi chi tiết cho người dùng.
     */
    public BadRequestException(String message) {
        super(message);
    }
}

