package com.request2w1n.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;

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
 *
 * @param code    текстовый код (UNAUTHORIZED, VALIDATION_ERROR)
 * @param message описание
 * @param details детали (например, ошибки полей)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, Map<String, Object> details) {

    public ErrorResponse(String code, String message) {
        this(code, message, null);
    }
}
