package com.recipi.support;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.HttpCookie;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

/** Terse HTTP helpers for integration tests. */
public final class Api {

    public static final String WEB_ORIGIN = "http://localhost:3000";
    public static final String COOKIE = "recipi_rt";

    private final RestClient http;

    Api(RestClient http) {
        this.http = http;
    }

    public ResponseEntity<JsonNode> post(String path, Object body, String... headers) {
        return send(HttpMethod.POST, path, body, headers);
    }

    public ResponseEntity<JsonNode> patch(String path, Object body, String... headers) {
        return send(HttpMethod.PATCH, path, body, headers);
    }

    public ResponseEntity<JsonNode> get(String path, String... headers) {
        return send(HttpMethod.GET, path, null, headers);
    }

    /** {@code headers} are name/value pairs. */
    public ResponseEntity<JsonNode> send(
            HttpMethod method, String path, Object body, String... headers) {
        var spec = http.method(method).uri(path);
        for (int i = 0; i + 1 < headers.length; i += 2) {
            spec = spec.header(headers[i], headers[i + 1]);
        }
        if (body != null) {
            spec = spec.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        return spec.retrieve().toEntity(JsonNode.class);
    }

    public ResponseEntity<JsonNode> signup(String username, String email, String password) {
        return post(
                "/api/auth/signup",
                Map.of(
                        "email", email,
                        "username", username,
                        "displayName", "Name " + username,
                        "password", password));
    }

    public ResponseEntity<JsonNode> login(String login, String password) {
        return post("/api/auth/login", Map.of("login", login, "password", password));
    }

    /** Refresh as the web app does: cookie, X-Requested-With and Origin. */
    public ResponseEntity<JsonNode> refresh(String refreshToken) {
        return post(
                "/api/auth/refresh",
                null,
                "Cookie",
                COOKIE + "=" + refreshToken,
                "X-Requested-With",
                "recipi-web",
                "Origin",
                WEB_ORIGIN);
    }

    public ResponseEntity<JsonNode> logout(String refreshToken) {
        return post(
                "/api/auth/logout",
                null,
                "Cookie",
                COOKIE + "=" + refreshToken,
                "X-Requested-With",
                "recipi-web",
                "Origin",
                WEB_ORIGIN);
    }

    /** The raw {@code Set-Cookie} header for {@code recipi_rt}, if any. */
    public static Optional<String> setCookieHeader(ResponseEntity<?> response) {
        List<String> values = response.getHeaders().get(HttpHeaders.SET_COOKIE);
        if (values == null) {
            return Optional.empty();
        }
        return values.stream().filter(v -> v.startsWith(COOKIE + "=")).findFirst();
    }

    public static HttpCookie refreshCookie(ResponseEntity<?> response) {
        String header =
                setCookieHeader(response)
                        .orElseThrow(() -> new AssertionError("no recipi_rt cookie set"));
        return HttpCookie.parse(header).getFirst();
    }

    public static String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }
}
