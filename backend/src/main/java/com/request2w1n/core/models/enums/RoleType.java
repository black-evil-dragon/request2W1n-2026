package com.request2w1n.core.models.enums;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Роли приложения
 */
public enum RoleType {
    USER("user"),
    ADMIN("admin");
    private final String value;

    RoleType(String value) {
        this.value = value;
    }
    @JsonValue
    public String getValue() {
        return value;
    }
    /**
     * Маппинг строкового значения из БД / запроса обратно в enum.
     */
    public static RoleType fromValue(String value) {
        if (value == null) {
            return null;
        }
        for (RoleType role : values()) {
            if (role.value.equalsIgnoreCase(value) || role.name().equalsIgnoreCase(value)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Неизвестная роль: " + value);
    }
}