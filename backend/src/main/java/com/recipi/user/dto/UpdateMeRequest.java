package com.recipi.user.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.common.CodePointLength;
import com.recipi.common.Text;

/**
 * PATCH /api/me; every field optional ({@code null} = unchanged). {@code avatarMediaId} is a {@link
 * JsonNode} only so the service can tell "absent" ({@code null}) from "present" (any value,
 * including JSON {@code null}) and reject it until M03.
 */
public record UpdateMeRequest(
        @CodePointLength(min = 1, max = 50) String displayName,
        @CodePointLength(max = 280) String bio,
        JsonNode avatarMediaId) {

    public UpdateMeRequest {
        displayName = Text.trim(displayName);
        bio = Text.trim(bio);
    }
}
