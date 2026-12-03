package com.mego.tracking.config;


import com.mego.tracking.dto.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bộ xử lý ngoại lệ tập trung (Global Exception Handler) chuẩn hóa cấu trúc phản hồi lỗi JSON cho tracking-service.
 */
@RestControllerAdvice
public class TrackingExceptionHandler {

    /**
     * Bắt lỗi tham số nghiệp vụ không hợp lệ (IllegalArgumentException) và trả về mã HTTP 400 Bad Request.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * Bắt lỗi kiểm tra dữ liệu đầu vào (@Valid) và trích xuất thông báo lỗi trường đầu tiên trả về HTTP 400.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .orElse("Dữ liệu đầu vào không hợp lệ");
        return buildResponse(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Bắt ngoại lệ trạng thái HTTP (ResponseStatusException) như 401/403 và trả về JSON đồng nhất.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        return buildResponse(status, ex.getReason() != null ? ex.getReason() : status.getReasonPhrase());
    }

    /**
     * Đóng gói mã trạng thái HTTP, tên lỗi và thông báo chi tiết thành đối tượng ResponseEntity JSON.
     */
    private ResponseEntity<Map<String, Object>> buildResponse(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}

