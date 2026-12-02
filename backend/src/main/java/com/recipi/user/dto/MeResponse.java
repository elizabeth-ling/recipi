package com.recipi.user.dto;

import java.time.Instant;

/** GET /api/me and the {@code user} of auth responses. */
public record MeResponse(
        String id,
        String email,
        String username,
        String displayName,
        String bio,
        // TODO(M03): Media object once avatars exist; always null until then.
        Object avatar,
        Instant createdAt) {}
