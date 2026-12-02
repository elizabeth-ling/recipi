package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.support.Api;
import com.recipi.support.IntegrationTest;
import com.recipi.user.User;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class AuthRateLimitIT extends IntegrationTest {

    @BeforeEach
    void startOfWindow() {
        // Start at the beginning of an hour so no window rolls over mid-test.
        long now = Instant.now().getEpochSecond();
        clock.set(Instant.ofEpochSecond(now - Math.floorMod(now, 3600) + 3600));
    }

    @Test
    void eleventhLoginFromOneIpWithinAMinuteIsRateLimited() {
        for (int i = 1; i <= 10; i++) {
            assertThat(api.login("user" + i, "wrong password").getStatusCode())
                    .as("attempt %d", i)
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        ResponseEntity<JsonNode> eleventh = api.login("user11", "wrong password");

        assertRateLimited(eleventh, 60);
    }

    @Test
    void everyCounterIsCreatedWithAnExpiry() {
        api.login("user1", "wrong password");
        api.login("user1", "wrong password");

        var keys = redis.keys("rl:*");
        assertThat(keys).anyMatch(k -> k.startsWith("rl:login:"));
        for (String key : keys) {
            assertThat(redis.getExpire(key)).as(key).isPositive();
        }
        String loginKey = keys.stream().filter(k -> k.startsWith("rl:login:")).findFirst().get();
        assertThat(redis.opsForValue().get(loginKey)).isEqualTo("2");
        assertThat(redis.getExpire(loginKey)).isBetween(1L, 61L);
    }

    @Test
    void loginLimitResetsInNextWindow() {
        for (int i = 0; i < 11; i++) {
            api.login("user" + i, "wrong password");
        }

        clock.advance(Duration.ofSeconds(61));

        assertThat(api.login("someone", "wrong password").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void eleventhAttemptOnOneAccountWithinFifteenMinutesIsRateLimited() {
        // Spread over three IP windows so only the per-account rule can trigger.
        for (int i = 1; i <= 10; i++) {
            if (i % 5 == 1 && i > 1) {
                clock.advance(Duration.ofSeconds(61));
            }
            assertThat(api.login("Alex", "wrong password").getStatusCode())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }
        clock.advance(Duration.ofSeconds(61));

        ResponseEntity<JsonNode> blocked = api.login("alex", "wrong password");
        ResponseEntity<JsonNode> otherAccount = api.login("sam", "wrong password");

        assertRateLimited(blocked, 15 * 60);
        assertThat(otherAccount.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(otherAccount.getBody().path("code").asText()).isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void sixthSignupFromOneIpWithinAnHourIsRateLimited() {
        for (int i = 1; i <= 5; i++) {
            assertThat(
                            api.signup("user" + i, "u" + i + "@example.com", AuthFlowIT.PASSWORD)
                                    .getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);
        }

        assertRateLimited(api.signup("user6", "u6@example.com", AuthFlowIT.PASSWORD), 3600);
    }

    @Test
    void thirtyFirstRefreshFromOneIpWithinAMinuteIsRateLimited() {
        for (int i = 0; i < 30; i++) {
            assertThat(api.refresh("unknown-token").getStatusCode())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        assertRateLimited(api.refresh("unknown-token"), 60);
    }

    @Test
    void defaultWriteLimitAppliesToOtherWritesPerUser() {
        User user = testData.user("alex");
        String bearer = authHelper.bearer(user);
        for (int i = 0; i < 120; i++) {
            assertThat(
                            api.patch("/api/me", Map.of("bio", "bio " + i), "Authorization", bearer)
                                    .getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }

        ResponseEntity<JsonNode> blocked =
                api.patch("/api/me", Map.of("bio", "one too many"), "Authorization", bearer);
        ResponseEntity<JsonNode> otherUser =
                api.patch(
                        "/api/me",
                        Map.of("bio", "fine"),
                        "Authorization",
                        authHelper.bearer(testData.user("sam")));

        assertRateLimited(blocked, 60);
        assertThat(otherUser.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private static void assertRateLimited(ResponseEntity<JsonNode> response, int windowSeconds) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getBody().path("code").asText()).isEqualTo("RATE_LIMITED");
        String retryAfter = response.getHeaders().getFirst("Retry-After");
        assertThat(retryAfter).isNotNull();
        assertThat(Integer.parseInt(retryAfter)).isBetween(1, windowSeconds);
        assertThat(Api.setCookieHeader(response)).isEmpty();
    }
}
