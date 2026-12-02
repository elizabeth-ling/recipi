package com.recipi.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** 08-security.md: own account is self-only; profiles need authentication. */
class UserAuthorizationIT extends IntegrationTest {

    @Test
    void patchMeOnlyChangesTheCaller() {
        User alex = testData.user("alex", "alex@example.com", "Alex Kim");
        User sam = testData.user("sam", "sam@example.com", "Sam Lee");

        api.patch(
                "/api/me",
                Map.of(
                        "displayName",
                        "Changed",
                        "bio",
                        "Changed bio",
                        "id",
                        sam.getId().toString()),
                "Authorization",
                authHelper.bearer(alex));

        assertThat(jdbc.queryForMap("SELECT display_name, bio FROM users WHERE username = 'sam'"))
                .containsEntry("display_name", "Sam Lee")
                .containsEntry("bio", "");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT display_name FROM users WHERE username = 'alex'",
                                String.class))
                .isEqualTo("Changed");
    }

    @Test
    void thereIsNoEndpointToUpdateAnotherUser() {
        User alex = testData.user("alex");
        testData.user("sam", "sam@example.com", "Sam Lee");

        for (HttpMethod method : List.of(HttpMethod.PATCH, HttpMethod.PUT)) {
            ResponseEntity<JsonNode> response =
                    api.send(
                            method,
                            "/api/users/sam",
                            Map.of("displayName", "Hacked"),
                            "Authorization",
                            authHelper.bearer(alex));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody().path("code").asText()).isEqualTo("NOT_FOUND");
        }
        assertThat(
                        jdbc.queryForObject(
                                "SELECT display_name FROM users WHERE username = 'sam'",
                                String.class))
                .isEqualTo("Sam Lee");
    }

    @Test
    void userEndpointsRequireAuthentication() {
        testData.user("sam");

        for (String path : List.of("/api/me", "/api/users/sam", "/api/users/search?q=s")) {
            ResponseEntity<JsonNode> response = api.get(path);

            assertThat(response.getStatusCode()).as(path).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getBody().path("code").asText()).isEqualTo("UNAUTHENTICATED");
        }
        ResponseEntity<JsonNode> patch = api.patch("/api/me", Map.of("bio", "x"));
        assertThat(patch.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(patch.getBody().path("code").asText()).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    void profileOfAnotherUserNeverIncludesTheirEmail() {
        User alex = testData.user("alex");
        testData.user("sam", "sam@example.com", "Sam Lee");

        JsonNode body =
                api.get("/api/users/sam", "Authorization", authHelper.bearer(alex)).getBody();

        assertThat(body.toString()).doesNotContain("sam@example.com");
    }
}
