package com.request2w1n.core.dto;


import com.request2w1n.core.models.enums.RoleType;

/**
 * Текущий пользователь, извлечённый из access-токена.
 * Лежит в SecurityContext и подставляется в аргументы контроллера.
 */
public record UserPrincipal(
    Long id,
    RoleType role
) {
}
