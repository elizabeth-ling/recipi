package com.recipi.auth.dto;

import com.recipi.common.Text;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /api/auth/login. {@code login} is a username or an email. */
public record LoginRequest(
        @NotBlank @Size(max = 254) String login, @NotNull @Size(max = 128) String password) {

    public LoginRequest {
        login = Text.trim(login);
    }
}
