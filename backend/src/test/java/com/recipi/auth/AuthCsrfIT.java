package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.support.Api;
import com.recipi.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** CSRF defence on the cookie endpoints, and CORS for WEB_ORIGIN only (08-security.md). */
class AuthCsrfIT extends IntegrationTest {

    @Test
    void refreshAndLogoutRequireCustomHeaderAndWebOrigin() {
        String token =
                Api.refreshCookie(api.signup("alex", "alex@example.com", AuthFlowIT.PASSWORD))
                        .getValue();
        String cookie = Api.COOKIE + "=" + token;

        for (String path : List.of("/api/auth/refresh", "/api/auth/logout")) {
            List<ResponseEntity<JsonNode>> attempts =
                    List.of(
                            // no X-Requested-With
                            api.post(path, null, "Cookie", cookie, "Origin", Api.WEB_ORIGIN),
                            // wrong X-Requested-With
                            api.post(
                                    path,
                                    null,
                                    "Cookie",
                                    cookie,
                                    "X-Requested-With",
                                    "XMLHttpRequest",
                                    "Origin",
                                    Api.WEB_ORIGIN),
                            // foreign Origin
                            api.post(
                                    path,
                                    null,
                                    "Cookie",
                                    cookie,
                                    "X-Requested-With",
                                    "recipi-web",
                                    "Origin",
                                    "https://evil.example"),
                            // no Origin
                            api.post(
                                    path,
                                    null,
                                    "Cookie",
                                    cookie,
                                    "X-Requested-With",
                                    "recipi-web"));
            for (ResponseEntity<JsonNode> response : attempts) {
                assertThat(response.getStatusCode()).as(path).isIn(HttpStatus.FORBIDDEN);
                assertThat(response.getBody().path("code").asText()).isEqualTo("FORBIDDEN");
                assertThat(Api.setCookieHeader(response)).isEmpty();
            }
        }
        // The token survived all of that.
        assertThat(api.refresh(token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void preflightFromWebOriginIsAllowedWithCredentials() {
        ResponseEntity<JsonNode> response =
                api.send(
                        HttpMethod.OPTIONS,
                        "/api/auth/refresh",
                        null,
                        "Origin",
                        Api.WEB_ORIGIN,
                        "Access-Control-Request-Method",
                        "POST",
                        "Access-Control-Request-Headers",
                        "x-requested-with,content-type");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo(Api.WEB_ORIGIN);
        assertThat(response.getHeaders().getAccessControlAllowCredentials()).isTrue();
        assertThat(response.getHeaders().getAccessControlMaxAge()).isEqualTo(600);
    }

    @Test
    void preflightFromForeignOriginIsRejected() {
        ResponseEntity<JsonNode> response =
                api.send(
                        HttpMethod.OPTIONS,
                        "/api/auth/refresh",
                        null,
                        "Origin",
                        "https://evil.example",
                        "Access-Control-Request-Method",
                        "POST");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().path("code").asText()).isEqualTo("FORBIDDEN");
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isNull();
    }
}
