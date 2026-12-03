package com.mego.backend.shared.exception;

import com.mego.backend.shared.dto.MessageResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

/**
 * Xử lý tập trung tất cả exception trong MeGo backend.
 * Trả về JSON thống nhất thay vì Spring's default HTML error page.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Lỗi validation Bean Validation (@Valid) – trả 400 với danh sách field lỗi. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError err : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(err.getField(), err.getDefaultMessage());
        }
        Map<String, Object> body = new HashMap<>();
        body.put("status", 400);
        body.put("error", "Dữ liệu không hợp lệ");
        body.put("fields", fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Ràng buộc trên entity (@Min, @DecimalMin...) bị vi phạm khi lưu – trả 400 thay vì 500.
     * Hibernate có thể bọc trong TransactionSystemException nên handler chung bên dưới cũng gỡ lớp bọc.
     */
    @ExceptionHandler(jakarta.validation.ConstraintViolationException.class)
    public ResponseEntity<MessageResponse> handleConstraintViolation(jakarta.validation.ConstraintViolationException ex) {
        return ResponseEntity.badRequest().body(new MessageResponse(constraintMessage(ex)));
    }

    /**
     * Gom danh sách các lỗi vi phạm ràng buộc trên Entity thành một chuỗi thông báo tiếng Việt dễ đọc.
     */
    private static String constraintMessage(jakarta.validation.ConstraintViolationException ex) {
        return ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .sorted()
                .reduce((a, b) -> a + "; " + b)
                .map(s -> "Dữ liệu không hợp lệ – " + s)
                .orElse("Dữ liệu không hợp lệ.");
    }

    /** Lỗi không tìm thấy tài nguyên – trả 404. */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<MessageResponse> handleResourceNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new MessageResponse(ex.getMessage()));
    }

    /** Lỗi yêu cầu không hợp lệ – trả 400. */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<MessageResponse> handleBadRequest(BadRequestException ex) {
        return ResponseEntity.badRequest().body(new MessageResponse(ex.getMessage()));
    }

    /** Xung đột trạng thái hoặc cập nhật đồng thời – trả 409 kèm latestStatus nếu có. */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(ConflictException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("message", ex.getMessage());
        if (ex.getLatestStatus() != null) {
            body.put("latestStatus", ex.getLatestStatus());
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    /** Xung đột ghi đồng thời (@Version) – trả 409. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleOptimisticLock(OptimisticLockingFailureException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("message", "Trạng thái đơn đã thay đổi, vui lòng tải lại và kiểm tra lại.");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    /** Lỗi nghiệp vụ (email trùng, OTP sai...) – trả 400. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<MessageResponse> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new MessageResponse(ex.getMessage()));
    }

    /** Tài khoản bị khóa hoặc chưa xác minh – trả 403. */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<MessageResponse> handleIllegalState(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new MessageResponse(ex.getMessage()));
    }

    /** Sai email/password – trả 401. */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<MessageResponse> handleBadCredentials(BadCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new MessageResponse("Email hoặc mật khẩu không đúng."));
    }

    /** Tài khoản bị disable (chưa verify email) – Spring Security ném khi login. */
    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<MessageResponse> handleDisabled(DisabledException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new MessageResponse("Tài khoản chưa xác minh email. Vui lòng nhập mã OTP."));
    }

    /** Tài khoản bị khóa – Spring Security ném khi login. */
    @ExceptionHandler(LockedException.class)
    public ResponseEntity<MessageResponse> handleLocked(LockedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new MessageResponse("Tài khoản đã bị khóa. Vui lòng liên hệ hỗ trợ."));
    }

    /** Gọi API cần đăng nhập mà không có/không xác định được người dùng – trả 401. */
    @ExceptionHandler(org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<MessageResponse> handleNotAuthenticated(Exception ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new MessageResponse(ex.getMessage()));
    }

    /** Đã đăng nhập nhưng không đủ quyền (VD: không phải đối tác) – trả 403. */
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<MessageResponse> handleAccessDenied(Exception ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new MessageResponse(ex.getMessage()));
    }

    /** Body JSON sai cú pháp, sai kiểu hoặc thiếu trường bắt buộc kiểu nguyên thủy – trả 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<MessageResponse> handleNotReadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest()
                .body(new MessageResponse("Dữ liệu gửi lên không đúng định dạng hoặc thiếu trường bắt buộc."));
    }

    /** Tham số đường dẫn / query sai kiểu (VD: id không phải số) – trả 400. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<MessageResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest()
                .body(new MessageResponse("Tham số \"" + ex.getName() + "\" không hợp lệ."));
    }

    /**
     * Catch-all.
     * Lỗi của Spring đã mang sẵn mã HTTP ({@link ErrorResponse}: route không tồn tại, sai method,
     * thiếu tham số, {@link ResponseStatusException}...) giữ nguyên mã đó; còn lại là lỗi hệ thống – trả 500 và ghi log.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<MessageResponse> handleGeneral(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            String reason = ex instanceof ResponseStatusException rse ? rse.getReason() : null;
            return ResponseEntity.status(status)
                    .body(new MessageResponse(reason != null && !reason.isBlank() ? reason : clientErrorMessage(status)));
        }
        // Vi phạm ràng buộc entity bị bọc khi commit (TransactionSystemException → RollbackException → ...)
        for (Throwable c = ex.getCause(); c != null; c = c.getCause()) {
            if (c instanceof jakarta.validation.ConstraintViolationException cve) {
                return ResponseEntity.badRequest().body(new MessageResponse(constraintMessage(cve)));
            }
        }
        log.error("Lỗi không xác định", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new MessageResponse("Lỗi hệ thống. Vui lòng thử lại sau."));
    }

    /**
     * Chuyển mã HTTP lỗi (400, 404, 405, 413, 415, 5xx) sang thông báo tiếng Việt mặc định tương ứng.
     */
    private static String clientErrorMessage(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "Yêu cầu không hợp lệ.";
            case 404 -> "Không tìm thấy đường dẫn API.";
            case 405 -> "Phương thức HTTP không được hỗ trợ cho đường dẫn này.";
            case 413 -> "Tệp tải lên vượt quá dung lượng cho phép.";
            case 415 -> "Định dạng nội dung (Content-Type) không được hỗ trợ.";
            default -> status.is5xxServerError() ? "Lỗi hệ thống. Vui lòng thử lại sau." : "Yêu cầu không hợp lệ.";
        };
    }
}
