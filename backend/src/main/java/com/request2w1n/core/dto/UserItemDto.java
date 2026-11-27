package com.request2w1n.core.dto;


import com.request2w1n.core.models.enums.RoleType;

/**
 * Основное представление пользователя (item) — уходит в ответах и в JWT.
 */
public record UserItemDto(
    Long id,
    String email,
    RoleType role
) {
}
