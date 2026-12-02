package com.recipi.auth;

import com.recipi.common.ApiException;
import com.recipi.common.ErrorCode;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Reads the caller from the security context. */
public final class CurrentUser {

    private CurrentUser() {}

    public static Optional<UUID> idIfPresent() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user.id());
        }
        return Optional.empty();
    }

    public static UUID id() {
        return idIfPresent()
                .orElseThrow(
                        () -> new ApiException(ErrorCode.UNAUTHENTICATED, "Log in to continue."));
    }
}
