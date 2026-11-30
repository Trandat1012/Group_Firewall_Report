package com.gymmanagement.api.shared.exception;

import com.gymmanagement.api.auth.service.AuthenticationFailedException;
import java.time.Instant;
import java.util.LinkedHashMap;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(annotations = RestController.class)
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AuthenticationFailedException.class)
    ResponseEntity<ApiError> handleAuthentication(AuthenticationFailedException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.of("AUTHENTICATION_FAILED", exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> handleBadRequest(IllegalArgumentException exception, HttpServletRequest request) {
        return ResponseEntity.badRequest()
                .body(ApiError.of("BAD_REQUEST", exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(DuplicateResourceException.class)
    ResponseEntity<ApiError> handleDuplicate(DuplicateResourceException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of("RESOURCE_ALREADY_EXISTS", exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ApiError> handleConflict(IllegalStateException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of("BUSINESS_RULE_VIOLATION", exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("RESOURCE_NOT_FOUND", exception.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiError.of("ACCESS_DENIED", "Bạn không có quyền thực hiện thao tác này",
                        request.getRequestURI()));
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiError> handleSecurityAuthentication(
            AuthenticationException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.of("UNAUTHORIZED", "Vui lòng đăng nhập để tiếp tục", request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        var errors = new LinkedHashMap<String, String>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(),
                        vietnameseValidationMessage(error.getField(), error.getDefaultMessage())));
        ApiError response = new ApiError("VALIDATION_FAILED", "Dữ liệu gửi lên không hợp lệ", errors,
                Instant.now(), request.getRequestURI());
        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        LOGGER.error("Unexpected error while handling {} {}", request.getMethod(), request.getRequestURI(), exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau.", request);
    }

    private String vietnameseValidationMessage(String field, String message) {
        if (message == null || message.isBlank()) return "Giá trị không hợp lệ";
        if (message.matches(".*[À-ỹ].*")) return message;
        String label = switch (field) {
            case "phone" -> "Số điện thoại";
            case "email" -> "Email";
            case "password", "newPassword" -> "Mật khẩu";
            case "fullName" -> "Họ tên";
            case "startDate" -> "Ngày bắt đầu";
            case "endDate" -> "Ngày kết thúc";
            case "reason" -> "Lý do";
            case "weightKg" -> "Cân nặng";
            case "bodyFatPercent" -> "Tỷ lệ mỡ";
            case "muscleMassKg" -> "Khối lượng cơ";
            case "bodyWaterPercent" -> "Tỷ lệ nước";
            case "proteinPercent" -> "Tỷ lệ protein";
            default -> "Trường " + field;
        };
        String lower = message.toLowerCase();
        if (lower.contains("must not be blank") || lower.contains("must not be null") || lower.contains("required")) {
            return "Vui lòng nhập " + label.toLowerCase();
        }
        if (lower.contains("email")) return "Email không đúng định dạng";
        if (lower.contains("greater than or equal") || lower.contains("positive")) return label + " phải lớn hơn hoặc bằng 0";
        if (lower.contains("less than or equal")) return label + " vượt quá giá trị cho phép";
        if (lower.contains("size must be between")) return label + " có độ dài không hợp lệ";
        return label + " không hợp lệ";
    }

    private ResponseEntity<ApiError> response(HttpStatus status, String message, HttpServletRequest request) {
        ApiError error = ApiError.of(status.name(), message, request.getRequestURI());
        return ResponseEntity.status(status).body(error);
    }
}
