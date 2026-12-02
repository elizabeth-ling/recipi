package com.recipi.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.support.IntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class MeControllerIT extends IntegrationTest {

    @Test
    void getMeReturnsOwnAccount() {
        User alex = testData.user("alex", "alex@example.com", "Alex Kim");

        ResponseEntity<JsonNode> response =
                api.get("/api/me", "Authorization", authHelper.bearer(alex));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = response.getBody();
        assertThat(body.path("id").asText()).isEqualTo(alex.getId().toString());
        assertThat(body.path("email").asText()).isEqualTo("alex@example.com");
        assertThat(body.path("displayName").asText()).isEqualTo("Alex Kim");
        assertThat(body.path("bio").asText()).isEmpty();
        assertThat(body.get("avatar").isNull()).isTrue();
    }

    @Test
    void patchUpdatesDisplayNameAndBioTrimmed() {
        User alex = testData.user("alex");

        ResponseEntity<JsonNode> response =
                api.patch(
                        "/api/me",
                        Map.of("displayName", "  Alex K.  ", "bio", " Weeknight cook. "),
                        "Authorization",
                        authHelper.bearer(alex));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("displayName").asText()).isEqualTo("Alex K.");
        assertThat(response.getBody().path("bio").asText()).isEqualTo("Weeknight cook.");
        JsonNode reloaded = api.get("/api/me", "Authorization", authHelper.bearer(alex)).getBody();
        assertThat(reloaded.path("displayName").asText()).isEqualTo("Alex K.");
        assertThat(reloaded.path("bio").asText()).isEqualTo("Weeknight cook.");
    }

    @Test
    void patchWithOnlyOneFieldLeavesTheOther() {
        User alex = testData.user("alex", "alex@example.com", "Alex Kim");
        String bearer = authHelper.bearer(alex);
        api.patch("/api/me", Map.of("bio", "Hello"), "Authorization", bearer);

        ResponseEntity<JsonNode> response =
                api.patch("/api/me", Map.of("displayName", "Alex"), "Authorization", bearer);

        assertThat(response.getBody().path("bio").asText()).isEqualTo("Hello");
        assertThat(response.getBody().path("displayName").asText()).isEqualTo("Alex");
    }

    @Test
    void bioCanBeClearedWithEmptyString() {
        User alex = testData.user("alex");
        String bearer = authHelper.bearer(alex);
        api.patch("/api/me", Map.of("bio", "Hello"), "Authorization", bearer);

        ResponseEntity<JsonNode> response =
                api.patch("/api/me", Map.of("bio", ""), "Authorization", bearer);

        assertThat(response.getBody().path("bio").asText()).isEmpty();
    }

    @Test
    void patchValidatesDisplayNameAndBio() {
        User alex = testData.user("alex", "alex@example.com", "Alex Kim");
        String bearer = authHelper.bearer(alex);

        for (Map<String, Object> body :
                List.<Map<String, Object>>of(
                        Map.of("displayName", "   "),
                        Map.of("displayName", "x".repeat(51)),
                        Map.of("displayName", "🍅".repeat(51)),
                        Map.of("bio", "b".repeat(281)),
                        Map.of("bio", "🍅".repeat(281)))) {
            ResponseEntity<JsonNode> response = api.patch("/api/me", body, "Authorization", bearer);

            assertThat(response.getStatusCode())
                    .as(body.toString())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().path("code").asText()).isEqualTo("VALIDATION_FAILED");
            assertThat(response.getBody().path("errors").findValuesAsText("field"))
                    .containsExactly(body.keySet().iterator().next());
        }
        assertThat(
                        api.get("/api/me", "Authorization", bearer)
                                .getBody()
                                .path("displayName")
                                .asText())
                .isEqualTo("Alex Kim");
    }

    @Test
    void patchAcceptsMaximumLengths() {
        User alex = testData.user("alex");

        ResponseEntity<JsonNode> response =
                api.patch(
                        "/api/me",
                        Map.of("displayName", "x".repeat(50), "bio", "b".repeat(280)),
                        "Authorization",
                        authHelper.bearer(alex));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void lengthsCountCharactersNotUtf16Units() {
        // Like the DB's char_length: an emoji is one character (two UTF-16 units).
        User alex = testData.user("alex");

        ResponseEntity<JsonNode> response =
                api.patch(
                        "/api/me",
                        Map.of("displayName", "🍅".repeat(50), "bio", "🍅".repeat(280)),
                        "Authorization",
                        authHelper.bearer(alex));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("displayName").asText()).isEqualTo("🍅".repeat(50));
        assertThat(response.getBody().path("bio").asText()).isEqualTo("🍅".repeat(280));
    }

    @Test
    void avatarMediaIdIsRejectedUntilAvatarsExist() {
        User alex = testData.user("alex");
        Map<String, Object> withNull = new HashMap<>();
        withNull.put("avatarMediaId", null);

        for (Map<String, Object> body :
                List.<Map<String, Object>>of(
                        Map.of("avatarMediaId", "9a1d5a52-0000-4000-8000-000000000001"),
                        withNull)) {
            ResponseEntity<JsonNode> response =
                    api.patch("/api/me", body, "Authorization", authHelper.bearer(alex));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().path("errors").findValuesAsText("field"))
                    .containsExactly("avatarMediaId");
        }
    }

    @Test
    void unknownFieldsAreIgnored() {
        User alex = testData.user("alex");

        ResponseEntity<JsonNode> response =
                api.patch(
                        "/api/me",
                        Map.of("bio", "Hi", "username", "hacker", "email", "x@example.com"),
                        "Authorization",
                        authHelper.bearer(alex));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("username").asText()).isEqualTo("alex");
        assertThat(response.getBody().path("email").asText()).isEqualTo("alex@example.com");
    }

    @Test
    void profileReturnsUserWithZeroCountsAndViewerFlags() {
        User alex = testData.user("alex", "alex@example.com", "Alex Kim");
        User sam = testData.user("sam");
        api.patch(
                "/api/me",
                Map.of("bio", "Weeknight cook."),
                "Authorization",
                authHelper.bearer(alex));

        ResponseEntity<JsonNode> asSam =
                api.get("/api/users/alex", "Authorization", authHelper.bearer(sam));
        ResponseEntity<JsonNode> asSelf =
                api.get("/api/users/ALEX", "Authorization", authHelper.bearer(alex));

        assertThat(asSam.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode user = asSam.getBody().path("user");
        assertThat(user.path("id").asText()).isEqualTo(alex.getId().toString());
        assertThat(user.path("username").asText()).isEqualTo("alex");
        assertThat(user.path("displayName").asText()).isEqualTo("Alex Kim");
        assertThat(user.path("bio").asText()).isEqualTo("Weeknight cook.");
        assertThat(user.get("avatarUrl").isNull()).isTrue();
        assertThat(user.path("createdAt").asText()).endsWith("Z");
        assertThat(user.has("email")).isFalse();
        JsonNode counts = asSam.getBody().path("counts");
        for (String count : List.of("followers", "following", "made", "toMake")) {
            assertThat(counts.path(count).asInt()).as(count).isZero();
        }
        JsonNode viewer = asSam.getBody().path("viewer");
        assertThat(viewer.path("isSelf").asBoolean()).isFalse();
        assertThat(viewer.path("isFollowing").asBoolean()).isFalse();
        assertThat(viewer.path("followsYou").asBoolean()).isFalse();
        assertThat(viewer.path("canMessage").asBoolean()).isFalse();
        assertThat(asSelf.getBody().path("viewer").path("isSelf").asBoolean()).isTrue();
    }

    @Test
    void unknownUsernameIsNotFound() {
        User alex = testData.user("alex");

        ResponseEntity<JsonNode> response =
                api.get("/api/users/nobody", "Authorization", authHelper.bearer(alex));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().path("code").asText()).isEqualTo("NOT_FOUND");
    }
}
