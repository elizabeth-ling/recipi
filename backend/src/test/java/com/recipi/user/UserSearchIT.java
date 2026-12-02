package com.recipi.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class UserSearchIT extends IntegrationTest {

    @Test
    void returnsPrefixMatchesOrderedByUsername() {
        User viewer = testData.user("viewer");
        for (String name : List.of("alfie", "alex", "sam", "al_pastor", "hal", "albert")) {
            testData.user(name);
        }

        ResponseEntity<JsonNode> response =
                api.get("/api/users/search?q=al", "Authorization", authHelper.bearer(viewer));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(usernames(response)).containsExactly("al_pastor", "albert", "alex", "alfie");
        JsonNode first = response.getBody().path("items").get(0);
        assertThat(first.path("id").asText()).isNotBlank();
        assertThat(first.path("displayName").asText()).isEqualTo("Test al_pastor");
        assertThat(first.get("avatarUrl").isNull()).isTrue();
        assertThat(first.path("viewerIsFollowing").asBoolean()).isFalse();
    }

    @Test
    void queryIsLowercasedAndUnderscoreIsLiteral() {
        User viewer = testData.user("viewer");
        testData.user("al_x");
        testData.user("alxx");

        ResponseEntity<JsonNode> response =
                api.get("/api/users/search?q=AL_", "Authorization", authHelper.bearer(viewer));

        assertThat(usernames(response)).containsExactly("al_x");
    }

    @Test
    void returnsAtMostTwentyEvenIfMoreRequested() {
        User viewer = testData.user("viewer");
        for (int i = 10; i < 35; i++) {
            testData.user("cook" + i);
        }

        ResponseEntity<JsonNode> defaults =
                api.get("/api/users/search?q=cook", "Authorization", authHelper.bearer(viewer));
        ResponseEntity<JsonNode> tooMany =
                api.get(
                        "/api/users/search?q=cook&limit=50",
                        "Authorization",
                        authHelper.bearer(viewer));
        ResponseEntity<JsonNode> five =
                api.get(
                        "/api/users/search?q=cook&limit=5",
                        "Authorization",
                        authHelper.bearer(viewer));

        assertThat(usernames(defaults)).hasSize(20).startsWith("cook10").endsWith("cook29");
        assertThat(usernames(tooMany)).hasSize(20);
        assertThat(usernames(five))
                .containsExactly("cook10", "cook11", "cook12", "cook13", "cook14");
    }

    @Test
    void rejectsInvalidQueries() {
        User viewer = testData.user("viewer");

        for (String q : List.of("", "a%25", "a b", "x".repeat(21))) {
            ResponseEntity<JsonNode> response =
                    api.get("/api/users/search?q=" + q, "Authorization", authHelper.bearer(viewer));

            assertThat(response.getStatusCode()).as(q).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().path("code").asText()).isEqualTo("VALIDATION_FAILED");
        }
    }

    @Test
    void noMatchesIsEmptyList() {
        User viewer = testData.user("viewer");

        ResponseEntity<JsonNode> response =
                api.get("/api/users/search?q=zzz", "Authorization", authHelper.bearer(viewer));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("items").isEmpty()).isTrue();
    }

    private static List<String> usernames(ResponseEntity<JsonNode> response) {
        return response.getBody().path("items").findValuesAsText("username");
    }
}
