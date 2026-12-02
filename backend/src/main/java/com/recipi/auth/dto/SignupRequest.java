package com.recipi.auth.dto;

import com.recipi.common.CodePointLength;
import com.recipi.common.Text;
import com.recipi.user.Usernames;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * POST /api/auth/signup. Email and display name are trimmed, username trimmed and lowercased. The
 * password is never trimmed; its rules (including null) live in {@code PasswordPolicy}. Validated
 * by {@code AuthService}, not {@code @Valid}, so every field error is reported at once.
 */
public record SignupRequest(
        @NotBlank @Email @CodePointLength(max = 254) String email,
        @NotNull @Pattern(regexp = Usernames.REGEX, message = Usernames.MESSAGE) String username,
        @NotBlank @CodePointLength(min = 1, max = 50) String displayName,
        String password) {

    public SignupRequest {
        email = Text.trim(email);
        username = Usernames.normalize(username);
        displayName = Text.trim(displayName);
    }
}
