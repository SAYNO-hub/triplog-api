package com.triplog.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * 전역 예외 처리 핸들러
 *
 * Spring Security의 authenticationEntryPoint가 모든 예외를 401로 변환하는 문제 해결:
 * - Validation 에러 (MethodArgumentNotValidException) → 400 Bad Request
 * - 비즈니스 로직 에러 (IllegalArgumentException) → 400 Bad Request
 * - 리소스 없음 (EntityNotFoundException 등) → 404 Not Found
 *
 * 이 핸들러가 없으면 SecurityConfig의 authenticationEntryPoint가
 * 모든 예외를 가로채서 401 Unauthorized로 변환함
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * @Valid 검증 실패 처리 (DTO 필드 검증)
     * 예: @NotBlank, @Positive, @Max 등의 어노테이션 위반
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationExceptions(
            MethodArgumentNotValidException ex) {

        Map<String, Object> response = new HashMap<>();
        Map<String, String> errors = new HashMap<>();

        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });

        response.put("error", "Validation failed");
        response.put("errors", errors);

        log.warn("Validation 실패: {}", errors);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    /**
     * 비즈니스 로직 예외 처리
     * 예: "선택된 위시리스트 항목이 없습니다" 등의 IllegalArgumentException
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgumentException(
            IllegalArgumentException ex) {

        Map<String, Object> response = new HashMap<>();
        response.put("error", "Bad Request");
        response.put("message", ex.getMessage());

        log.warn("잘못된 요청: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    /**
     * 리소스를 찾을 수 없을 때 예외 처리
     * 예: repository.findById(id).orElseThrow() 시 발생하는 NoSuchElementException
     */
    @ExceptionHandler(java.util.NoSuchElementException.class)
    public ResponseEntity<Map<String, Object>> handleNoSuchElementException(
            java.util.NoSuchElementException ex) {

        Map<String, Object> response = new HashMap<>();
        response.put("error", "Not Found");
        response.put("message", ex.getMessage() != null ? ex.getMessage() : "요청한 리소스를 찾을 수 없습니다");

        log.warn("리소스를 찾을 수 없음: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(response);
    }

    /**
     * 일반 예외 처리 (fallback)
     * 위의 특정 핸들러에서 처리되지 않은 예외들
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneralException(Exception ex) {

        Map<String, Object> response = new HashMap<>();
        response.put("error", "Internal Server Error");
        response.put("message", ex.getMessage());

        log.error("처리되지 않은 예외 발생", ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(response);
    }
}
