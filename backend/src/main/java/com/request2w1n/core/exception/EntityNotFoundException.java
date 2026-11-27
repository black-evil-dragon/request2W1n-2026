package com.request2w1n.core.exception;

import org.springframework.http.HttpStatus;

/**
 * Сущность не найдена (404).
 * Используется как фабрика в {@code getNotFoundExceptionFactory()} базовых сервисов.
 */
public class EntityNotFoundException extends ApiException {

    public EntityNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
