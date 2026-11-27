package com.request2w1n.core.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Регистрация по email/паролю. Роль клиент не выбирает — при регистрации всегда USER.
 */
public record UserCreateDto(
    @NotBlank(message = "Email не может быть пустым")
    @Email(message = "Некорректный email")
    String email,

    @NotBlank(message = "Пароль не может быть пустым")
    @Size(min = 8, max = 64, message = "Пароль должен быть от 8 до 64 символов")
    String password
) {

    @JsonCreator
    public UserCreateDto(
        @JsonProperty("email") String email,
        @JsonProperty("password") String password
    ) {
        this.email = (email != null) ? email.trim().toLowerCase() : null;
        this.password = password;
    }
}
