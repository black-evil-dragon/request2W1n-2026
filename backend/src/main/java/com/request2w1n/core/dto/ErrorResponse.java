package com.request2w1n.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Map;

/**
 * Плоский ответ об ошибке
 * <p>
 * Пример:
 * <pre>{@code
 * {
 *   "code": "VALIDATION_ERROR",
 *   "message": "Ошибка валидации полей",
 *   "details": { "email": "Email не может быть пустым" }
 * }
 * }</pre>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Getter
@AllArgsConstructor
public class ErrorResponse {

    private final String code;             // текстовый код (UNAUTHORIZED, VALIDATION_ERROR)
    private final String message;          // описание
    private final Map<String, Object> details; // детали (например, ошибки полей)

    public ErrorResponse(String code) {
        this(code, null, null);
    }

    public ErrorResponse(String code, String message) {
        this(code, message, null);
    }
}
