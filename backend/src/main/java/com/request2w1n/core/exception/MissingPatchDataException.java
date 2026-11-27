package com.request2w1n.core.exception;

import org.springframework.http.HttpStatus;

/**
 * PATCH-запрос без данных: все поля DTO равны null (400).
 */
public class MissingPatchDataException extends ApiException {

    public MissingPatchDataException(String message) {
        super(HttpStatus.BAD_REQUEST, "MISSING_PATCH_DATA", message);
    }
}
