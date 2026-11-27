package com.request2w1n.core.dto;


import com.request2w1n.core.models.enums.RoleType;

/**
 * Профиль текущего пользователя — ответ на `GET /api/users/me`.
 * <p>
 * Никаких кастомных полей: под задачу хакатона сюда добавляется One-to-One профиль.
 */
public record UserResponse(
    Long id,
    String email,
    RoleType role
) {
}
