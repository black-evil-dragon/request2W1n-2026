package com.request2w1n.core.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;


public record EmailLoginRequest(
    @NotBlank(message = "Email не может быть пустым") @Email String email,
    @NotBlank(message = "Пароль не может быть пустым") String password
) {

    @JsonCreator
    public EmailLoginRequest(
        @JsonProperty("email") String email,
        @JsonProperty("password") String password
    ) {
        this.email = (email != null) ? email.trim().toLowerCase() : null;
        this.password = password;
    }
}
