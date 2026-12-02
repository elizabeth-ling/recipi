package com.recipi.auth.dto;

import com.recipi.common.CodePointLength;
import com.recipi.common.Text;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * POST /api/auth/login. {@code login} is a username or an email. The password has no length check
 * here: a length cap would duplicate {@code PasswordPolicy}, and an over-long password simply fails
 * to match (ADR 0003 A15). The body limit caps it.
 */
public record LoginRequest(
        @NotBlank @CodePointLength(max = 254) String login, @NotNull String password) {

    public LoginRequest {
        login = Text.trim(login);
    }
}
