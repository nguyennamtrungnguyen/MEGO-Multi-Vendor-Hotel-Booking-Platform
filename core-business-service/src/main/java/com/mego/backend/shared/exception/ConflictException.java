package com.mego.backend.shared.exception;

import lombok.Getter;

/**
 * Ngoại lệ biểu thị xung đột dữ liệu hoặc trạng thái đơn đã thay đổi bởi tiến trình khác (ánh xạ sang HTTP 409).
 */
@Getter
public class ConflictException extends RuntimeException {

    private final String latestStatus;

    /**
     * Khởi tạo ngoại lệ xung đột chỉ kèm thông báo lỗi.
     */
    public ConflictException(String message) {
        super(message);
        this.latestStatus = null;
    }

    /**
     * Khởi tạo ngoại lệ xung đột kèm trạng thái mới nhất (latestStatus) để Frontend đồng bộ lại giao diện.
     */
    public ConflictException(String message, String latestStatus) {
        super(message);
        this.latestStatus = latestStatus;
    }
}
