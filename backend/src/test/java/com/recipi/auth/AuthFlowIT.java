package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.recipi.support.Api;
import com.recipi.support.IntegrationTest;
import java.net.HttpCookie;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

class AuthFlowIT extends IntegrationTest {

    static final String PASSWORD = "correct horse battery";
    static final String TIMESTAMP = "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z$";

    @Test
    void signupReturns201WithRefreshCookieAndContractBody() {
        ResponseEntity<JsonNode> response = api.signup("alex", "alex@example.com", PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String setCookie = Api.setCookieHeader(response).orElseThrow();
        assertThat(setCookie)
                .contains("Path=/api/auth")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Max-Age=2592000")
                .doesNotContain("Secure"); // COOKIE_SECURE=false in tests
        assertThat(Api.refreshCookie(response).getValue()).matches("^[A-Za-z0-9_-]{43}$");

        JsonNode body = response.getBody();
        assertThat(body.path("accessToken").asText()).isNotBlank();
        assertThat(body.path("expiresIn").asLong()).isEqualTo(900);
        JsonNode user = body.path("user");
        assertThat(fieldNames(user))
                .containsExactlyInAnyOrder(
                        "id", "email", "username", "displayName", "bio", "avatar", "createdAt");
        assertThat(user.path("email").asText()).isEqualTo("alex@example.com");
        assertThat(user.path("username").asText()).isEqualTo("alex");
        assertThat(user.path("displayName").asText()).isEqualTo("Name alex");
        assertThat(user.path("bio").asText()).isEmpty();
        assertThat(user.get("avatar").isNull()).isTrue();
        assertThat(user.path("createdAt").asText()).matches(TIMESTAMP);
    }

    @Test
    void signupStoresUsernameLowercase() {
        ResponseEntity<JsonNode> response = api.signup("Alex", "alex@example.com", PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().path("user").path("username").asText()).isEqualTo("alex");
        assertThat(jdbc.queryForObject("SELECT username FROM users", String.class))
                .isEqualTo("alex");
    }

    @Test
    void signupRejectsInvalidAndReservedUsernamesWithFieldErrors() {
        for (String username : List.of("ad min", "ab", "admin", "Settings", "search")) {
            ResponseEntity<JsonNode> response =
                    api.signup(username, "x" + username.length() + "@example.com", PASSWORD);

            assertThat(response.getStatusCode()).as(username).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().path("code").asText()).isEqualTo("VALIDATION_FAILED");
            assertThat(fields(response.getBody())).as(username).containsExactly("username");
        }
        assertThat(userCount()).isZero();
    }

    @Test
    void signupRejectsCommonShortAndSelfPasswords() {
        assertPasswordRejected("1234567890", "is too common");
        assertPasswordRejected("short", "must be between 10 and 128 characters");
        assertPasswordRejected(
                "longenoughname", "must not be your username or email", "longenoughname");
    }

    @Test
    void signupValidatesEmailAndDisplayName() {
        ResponseEntity<JsonNode> response =
                api.post(
                        "/api/auth/signup",
                        Map.of(
                                "email", "not-an-email",
                                "username", "alex",
                                "displayName", "   ",
                                "password", PASSWORD));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fields(response.getBody())).contains("email", "displayName");
    }

    @Test
    void signupReportsFormatReservedAndPasswordErrorsTogether() {
        ResponseEntity<JsonNode> response =
                api.post(
                        "/api/auth/signup",
                        Map.of(
                                "email", "not-an-email",
                                "username", "admin",
                                "displayName", "🍅".repeat(51),
                                "password", "1234567890"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(fields(response.getBody()))
                .containsExactly("email", "displayName", "username", "password");
        assertThat(userCount()).isZero();
    }

    @Test
    void signupWithMissingFieldsIsValidationFailedNotServerError() {
        ResponseEntity<JsonNode> response = api.post("/api/auth/signup", Map.of());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(fields(response.getBody()))
                .containsExactlyInAnyOrder("email", "username", "displayName", "password");
    }

    @Test
    void displayNameLengthCountsCharactersNotUtf16Units() {
        ResponseEntity<JsonNode> response =
                api.post(
                        "/api/auth/signup",
                        Map.of(
                                "email",
                                "alex@example.com",
                                "username",
                                "alex",
                                "displayName",
                                "🍅".repeat(50),
                                "password",
                                PASSWORD));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void duplicateEmailAndUsernameAreConflicts() {
        api.signup("alex", "alex@example.com", PASSWORD);

        ResponseEntity<JsonNode> email = api.signup("other", "ALEX@Example.com", PASSWORD);
        ResponseEntity<JsonNode> username = api.signup("ALEX", "new@example.com", PASSWORD);

        assertThat(email.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(email.getBody().path("code").asText()).isEqualTo("EMAIL_TAKEN");
        assertThat(username.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(username.getBody().path("code").asText()).isEqualTo("USERNAME_TAKEN");
        assertThat(email.getBody().path("errors").isEmpty()).isTrue();
    }

    @Test
    void loginWorksWithUsernameOrEmail() {
        api.signup("alex", "alex@example.com", PASSWORD);

        for (String login : List.of("alex", "ALEX", "alex@example.com", "Alex@EXAMPLE.com")) {
            ResponseEntity<JsonNode> response = api.login(login, PASSWORD);

            assertThat(response.getStatusCode()).as(login).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().path("user").path("username").asText()).isEqualTo("alex");
            assertThat(response.getBody().path("accessToken").asText()).isNotBlank();
            assertThat(Api.setCookieHeader(response)).isPresent();
        }
    }

    @Test
    void passwordsOver72BytesSignUpAndLogIn() {
        // BCrypt's limit is 72 bytes; the contract allows 128 characters (ADR 0003 A15).
        String ascii = "k".repeat(120) + "-ascii!!";
        String multibyte = "🍅".repeat(127) + "é"; // 128 code points, 510 UTF-8 bytes
        Map<String, String> accounts = Map.of("longascii", ascii, "longemoji", multibyte);

        accounts.forEach((username, password) -> {
            ResponseEntity<JsonNode> signup =
                    api.signup(username, username + "@example.com", password);
            assertThat(signup.getStatusCode()).as(username).isEqualTo(HttpStatus.CREATED);

            ResponseEntity<JsonNode> login = api.login(username, password);
            assertThat(login.getStatusCode()).as(username).isEqualTo(HttpStatus.OK);

            // Same first 72 bytes, different tail: must not log in.
            String changedTail =
                    password.substring(0, password.length() - 1)
                            + (password.endsWith("!") ? "?" : "è");
            ResponseEntity<JsonNode> wrong = api.login(username, changedTail);
            assertThat(wrong.getStatusCode()).as(username).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(wrong.getBody().path("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        });
    }

    @Test
    void wrongPasswordAndUnknownUserReturnIdenticalBodies() {
        api.signup("alex", "alex@example.com", PASSWORD);

        ResponseEntity<JsonNode> wrongPassword = api.login("alex", "wrong password here");
        ResponseEntity<JsonNode> unknownUser = api.login("nobody", PASSWORD);
        ResponseEntity<JsonNode> unknownEmail = api.login("nobody@example.com", PASSWORD);

        for (ResponseEntity<JsonNode> response :
                List.of(wrongPassword, unknownUser, unknownEmail)) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getBody().path("code").asText()).isEqualTo("INVALID_CREDENTIALS");
            assertThat(Api.setCookieHeader(response)).isEmpty();
        }
        assertThat(withoutRequestId(wrongPassword.getBody()))
                .isEqualTo(withoutRequestId(unknownUser.getBody()))
                .isEqualTo(withoutRequestId(unknownEmail.getBody()));
    }

    @Test
    void meReturnsCallerWithAccessToken() {
        String token =
                api.signup("alex", "alex@example.com", PASSWORD)
                        .getBody()
                        .path("accessToken")
                        .asText();

        ResponseEntity<JsonNode> me = api.get("/api/me", "Authorization", Api.bearer(token));

        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody().path("username").asText()).isEqualTo("alex");
        assertThat(me.getBody().path("email").asText()).isEqualTo("alex@example.com");
        assertThat(me.getHeaders().getCacheControl()).contains("no-store");
    }

    @Test
    void protectedEndpointWithoutTokenIsUnauthenticated() {
        ResponseEntity<JsonNode> response = api.get("/api/me");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(
                        response.getHeaders()
                                .getContentType()
                                .isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .isTrue();
        JsonNode body = response.getBody();
        assertThat(body.path("code").asText()).isEqualTo("UNAUTHENTICATED");
        assertThat(body.path("status").asInt()).isEqualTo(401);
        assertThat(body.path("type").asText()).isEqualTo("about:blank");
        assertThat(body.path("errors").isArray()).isTrue();
        assertThat(body.path("requestId").asText())
                .isEqualTo(response.getHeaders().getFirst("X-Request-Id"));
    }

    @Test
    void protectedEndpointWithInvalidTokenIsUnauthenticated() {
        ResponseEntity<JsonNode> response =
                api.get("/api/me", "Authorization", "Bearer not.a.token");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path("code").asText()).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    void protectedEndpointWithExpiredTokenIsTokenExpired() {
        String token =
                api.signup("alex", "alex@example.com", PASSWORD)
                        .getBody()
                        .path("accessToken")
                        .asText();

        clock.advance(Duration.ofMinutes(16));
        ResponseEntity<JsonNode> response = api.get("/api/me", "Authorization", Api.bearer(token));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path("code").asText()).isEqualTo("TOKEN_EXPIRED");
    }

    @Test
    void logoutRevokesRefreshTokenAndClearsCookie() {
        ResponseEntity<JsonNode> signup = api.signup("alex", "alex@example.com", PASSWORD);
        HttpCookie cookie = Api.refreshCookie(signup);

        ResponseEntity<JsonNode> logout = api.logout(cookie.getValue());

        assertThat(logout.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(Api.setCookieHeader(logout).orElseThrow()).contains("Max-Age=0");
        assertThat(api.refresh(cookie.getValue()).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NULL",
                                Integer.class))
                .isZero();
    }

    @Test
    void logoutWithoutCookieIsStillNoContent() {
        ResponseEntity<JsonNode> response =
                api.post(
                        "/api/auth/logout",
                        null,
                        "X-Requested-With",
                        "recipi-web",
                        "Origin",
                        Api.WEB_ORIGIN);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void malformedJsonAndNulCharactersAreMalformedRequests() {
        ResponseEntity<JsonNode> broken =
                http.post()
                        .uri("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"email\": ")
                        .retrieve()
                        .toEntity(JsonNode.class);
        ResponseEntity<JsonNode> nul =
                api.post(
                        "/api/auth/signup",
                        Map.of(
                                "email", "alex@example.com",
                                "username", "alex",
                                "displayName", "Al\u0000ex",
                                "password", PASSWORD));
        ResponseEntity<JsonNode> wrongType =
                api.post("/api/auth/login", Map.of("login", List.of("alex"), "password", 5));

        for (ResponseEntity<JsonNode> response : List.of(broken, nul, wrongType)) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().path("code").asText()).isEqualTo("MALFORMED_REQUEST");
        }
        assertThat(userCount()).isZero();
    }

    @Test
    void bodiesOver64KbAreRejected() {
        ResponseEntity<JsonNode> response =
                api.post(
                        "/api/auth/login",
                        Map.of("login", "x".repeat(70 * 1024), "password", PASSWORD));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody().path("code").asText()).isEqualTo("PAYLOAD_TOO_LARGE");
    }

    @Test
    void unknownApiPathIsNotFoundForAuthenticatedCaller() {
        String token =
                api.signup("alex", "alex@example.com", PASSWORD)
                        .getBody()
                        .path("accessToken")
                        .asText();

        ResponseEntity<JsonNode> response =
                api.get("/api/nothing-here", "Authorization", Api.bearer(token));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().path("code").asText()).isEqualTo("NOT_FOUND");
    }

    @Test
    void unacceptableAcceptHeaderIsMalformedRequestNotServerError() {
        String token =
                api.signup("alex", "alex@example.com", PASSWORD)
                        .getBody()
                        .path("accessToken")
                        .asText();

        ResponseEntity<JsonNode> response =
                api.get("/api/me", "Authorization", Api.bearer(token), "Accept", "text/plain");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("code").asText()).isEqualTo("MALFORMED_REQUEST");
    }

    private void assertPasswordRejected(String password, String message) {
        assertPasswordRejected(password, message, "alex");
    }

    private void assertPasswordRejected(String password, String message, String username) {
        ResponseEntity<JsonNode> response =
                api.signup(username, username + "@example.com", password);

        assertThat(response.getStatusCode()).as(password).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("code").asText()).isEqualTo("VALIDATION_FAILED");
        JsonNode error = response.getBody().path("errors").get(0);
        assertThat(error.path("field").asText()).isEqualTo("password");
        assertThat(error.path("message").asText()).isEqualTo(message);
    }

    private int userCount() {
        return jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
    }

    static List<String> fields(JsonNode problem) {
        return problem.path("errors").findValuesAsText("field");
    }

    static List<String> fieldNames(JsonNode node) {
        List<String> names = new java.util.ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    static JsonNode withoutRequestId(JsonNode body) {
        ObjectNode copy = body.deepCopy();
        copy.remove("requestId");
        return copy;
    }
}
