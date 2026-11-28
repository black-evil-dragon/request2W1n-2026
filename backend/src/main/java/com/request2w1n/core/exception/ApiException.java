package com.request2w1n.core.exception;

import org.springframework.http.HttpStatus;

/**
 * Ошибка, которой соответствует конкретный HTTP-статус (401/403/404 и т.д.).
 * Отдельные классы под каждую бизнес-ошибку не нужны: сервисы бросают
 * {@code new ApiException(...)} или фабрики ниже, а {@link GlobalExceptionHandler}
 * единообразно превращает это в {@link com.request2w1n.core.dto.ErrorResponse}.
 */
public class ApiException extends RuntimeException {

    private final String code;
    private final HttpStatus status;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    // * ======================== Фабрики для типовых ошибок ========================

    public static ApiException unauthorized(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }
}
