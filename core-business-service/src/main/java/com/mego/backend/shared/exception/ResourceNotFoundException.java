package com.mego.backend.shared.exception;

/**
 * Ngoại lệ biểu thị không tìm thấy bản ghi tài nguyên yêu cầu trong cơ sở dữ liệu (ánh xạ sang HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Khởi tạo ngoại lệ không tìm thấy tài nguyên theo tên thực thể, tên trường và giá trị tra cứu.
     */
    public ResourceNotFoundException(String resourceName, String fieldName, Object fieldValue) {
        super(String.format("%s không tồn tại với %s : '%s'", resourceName, fieldName, fieldValue));
    }

    /**
     * Khởi tạo ngoại lệ không tìm thấy tài nguyên với câu thông báo tùy chỉnh.
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

