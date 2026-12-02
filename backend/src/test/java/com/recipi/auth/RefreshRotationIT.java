package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.support.Api;
import com.recipi.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class RefreshRotationIT extends IntegrationTest {

    @Autowired RefreshTokenCleanupJob cleanupJob;

    @Test
    void refreshRotatesCookieAndReturnsNewAccessToken() {
        ResponseEntity<JsonNode> signup = signup();
        String first = Api.refreshCookie(signup).getValue();

        ResponseEntity<JsonNode> refreshed = api.refresh(first);

        assertThat(refreshed.getStatusCode()).isEqualTo(HttpStatus.OK);
        String second = Api.refreshCookie(refreshed).getValue();
        assertThat(second).isNotEqualTo(first).matches("^[A-Za-z0-9_-]{43}$");
        assertThat(Api.setCookieHeader(refreshed).orElseThrow())
                .contains("Max-Age=2592000")
                .contains("HttpOnly")
                .contains("Path=/api/auth");
        JsonNode body = refreshed.getBody();
        assertThat(body.path("expiresIn").asLong()).isEqualTo(900);
        assertThat(body.path("user").path("username").asText()).isEqualTo("alex");
        String accessToken = body.path("accessToken").asText();
        assertThat(api.get("/api/me", "Authorization", Api.bearer(accessToken)).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        // Old row revoked and linked to its replacement, in the same family.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NOT NULL"
                                        + " AND replaced_by IS NOT NULL",
                                Integer.class))
                .isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(DISTINCT family_id) FROM refresh_tokens",
                                Integer.class))
                .isEqualTo(1);
        // Only the hash is stored.
        assertThat(
                        jdbc.queryForObject(
                                "SELECT octet_length(token_hash) FROM refresh_tokens LIMIT 1",
                                Integer.class))
                .isEqualTo(32);
    }

    @Test
    void reusingRotatedTokenRevokesWholeFamilyIncludingNewest() {
        String first = Api.refreshCookie(signup()).getValue();
        String second = Api.refreshCookie(api.refresh(first)).getValue();
        String third = Api.refreshCookie(api.refresh(second)).getValue();

        ResponseEntity<JsonNode> reuse = api.refresh(first);

        assertThat(reuse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(reuse.getBody().path("code").asText()).isEqualTo("REFRESH_TOKEN_INVALID");
        assertThat(Api.setCookieHeader(reuse).orElseThrow()).contains("Max-Age=0");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NULL",
                                Integer.class))
                .isZero();
        ResponseEntity<JsonNode> newest = api.refresh(third);
        assertThat(newest.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(newest.getBody().path("code").asText()).isEqualTo("REFRESH_TOKEN_INVALID");
    }

    @Test
    void reuseRevokesOnlyThatFamily() {
        String laptop = Api.refreshCookie(signup()).getValue();
        String phone = Api.refreshCookie(api.login("alex", AuthFlowIT.PASSWORD)).getValue();
        api.refresh(laptop);

        api.refresh(laptop); // reuse

        assertThat(api.refresh(phone).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void expiredRefreshTokenIsInvalid() {
        String token = Api.refreshCookie(signup()).getValue();

        clock.advance(Duration.ofDays(30).plusSeconds(1));
        ResponseEntity<JsonNode> response = api.refresh(token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path("code").asText()).isEqualTo("REFRESH_TOKEN_INVALID");
        assertThat(Api.setCookieHeader(response).orElseThrow()).contains("Max-Age=0");
    }

    @Test
    void refreshTokenStillValidJustBeforeExpiry() {
        String token = Api.refreshCookie(signup()).getValue();

        clock.advance(Duration.ofDays(30).minusMinutes(1));

        assertThat(api.refresh(token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void missingOrUnknownCookieIsInvalid() {
        ResponseEntity<JsonNode> missing =
                api.post(
                        "/api/auth/refresh",
                        null,
                        "X-Requested-With",
                        "recipi-web",
                        "Origin",
                        Api.WEB_ORIGIN);
        ResponseEntity<JsonNode> unknown = api.refresh("A".repeat(43));

        for (ResponseEntity<JsonNode> response : java.util.List.of(missing, unknown)) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getBody().path("code").asText()).isEqualTo("REFRESH_TOKEN_INVALID");
            assertThat(Api.setCookieHeader(response).orElseThrow()).contains("Max-Age=0");
        }
    }

    @Test
    void cleanupDeletesTokensExpiredMoreThanSevenDaysAgo() {
        UUID userId = UUID.fromString(signup().getBody().path("user").path("id").asText());
        Instant now = clock.instant();
        insertToken(userId, now.minus(Duration.ofDays(8)));
        insertToken(userId, now.minus(Duration.ofDays(6)));

        cleanupJob.run();

        // The signup token (valid) and the one expired 6 days ago remain.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Integer.class))
                .isEqualTo(2);
    }

    private void insertToken(UUID userId, Instant expiresAt) {
        jdbc.update(
                "INSERT INTO refresh_tokens (user_id, family_id, token_hash, expires_at)"
                        + " VALUES (?, ?, ?, ?)",
                userId,
                UUID.randomUUID(),
                UUID.randomUUID().toString().getBytes(),
                java.sql.Timestamp.from(expiresAt));
    }

    private ResponseEntity<JsonNode> signup() {
        ResponseEntity<JsonNode> response =
                api.signup("alex", "alex@example.com", AuthFlowIT.PASSWORD);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response;
    }
}
