package com.recipi.auth;

import java.util.UUID;

/** Principal set by {@link JwtAuthFilter}: the caller's user id. */
public record AuthenticatedUser(UUID id) {}
