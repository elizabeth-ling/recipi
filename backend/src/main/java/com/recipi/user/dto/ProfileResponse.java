package com.recipi.user.dto;

import java.time.Instant;

/** GET /api/users/{username}. */
public record ProfileResponse(ProfileUser user, Counts counts, Viewer viewer) {

    public record ProfileUser(
            String id,
            String username,
            String displayName,
            String bio,
            String avatarUrl,
            Instant createdAt) {}

    public record Counts(long followers, long following, long made, long toMake) {}

    public record Viewer(
            boolean isSelf, boolean isFollowing, boolean followsYou, boolean canMessage) {}
}
