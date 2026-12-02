package com.recipi.auth.dto;

import com.recipi.common.Text;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * POST /api/auth/login. {@code login} is a username or an email. The password has no length check
 * here: {@code @Size} counts UTF-16 units, which would reject valid passwords of up to 128 code
 * points, and an over-long password simply fails to match (ADR 0003 A15). The body limit caps it.
 */
public record LoginRequest(@NotBlank @Size(max = 254) String login, @NotNull String password) {

    public LoginRequest {
        login = Text.trim(login);
    }
}
