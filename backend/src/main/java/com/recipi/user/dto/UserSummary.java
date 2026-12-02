package com.recipi.user.dto;

/** UserSummary plus {@code viewerIsFollowing} (search results). */
public record UserSummary(
        String id,
        String username,
        String displayName,
        String avatarUrl,
        boolean viewerIsFollowing) {}
