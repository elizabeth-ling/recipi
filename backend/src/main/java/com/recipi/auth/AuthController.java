package com.recipi.auth;

import com.recipi.auth.dto.AuthResponse;
import com.recipi.auth.dto.LoginRequest;
import com.recipi.auth.dto.SignupRequest;
import com.recipi.common.ApiException;
import com.recipi.common.ErrorCode;
import com.recipi.config.AppProperties;
import com.recipi.ratelimit.RateLimitRule;
import com.recipi.ratelimit.RateLimited;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    static final String CSRF_HEADER = "X-Requested-With";
    static final String CSRF_VALUE = "recipi-web";

    private final AuthService auth;
    private final RefreshCookieFactory cookies;
    private final String webOrigin;

    public AuthController(
            AuthService auth, RefreshCookieFactory cookies, AppProperties properties) {
        this.auth = auth;
        this.cookies = cookies;
        this.webOrigin = properties.webOrigin();
    }

    @PostMapping("/signup")
    @RateLimited(rule = RateLimitRule.SIGNUP)
    public ResponseEntity<AuthResponse> signup(
            // Validated in AuthService, together with the reserved-name and password rules.
            @RequestBody SignupRequest request, HttpServletRequest http) {
        return respond(HttpStatus.CREATED, auth.signup(request, userAgent(http)));
    }

    @PostMapping("/login")
    @RateLimited(rule = RateLimitRule.LOGIN)
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return respond(HttpStatus.OK, auth.login(request, userAgent(http)));
    }

    @PostMapping("/refresh")
    @RateLimited(rule = RateLimitRule.REFRESH)
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = RefreshCookieFactory.NAME, required = false) String token,
            HttpServletRequest http) {
        requireWebOrigin(http);
        try {
            return respond(HttpStatus.OK, auth.refresh(token, userAgent(http)));
        } catch (ApiException e) {
            if (e.code() == ErrorCode.REFRESH_TOKEN_INVALID) {
                e.withHeader(HttpHeaders.SET_COOKIE, cookies.clear());
            }
            throw e;
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshCookieFactory.NAME, required = false) String token,
            HttpServletRequest http) {
        requireWebOrigin(http);
        auth.logout(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }

    /** CSRF defence for the cookie-authenticated endpoints (08-security.md). */
    private void requireWebOrigin(HttpServletRequest http) {
        if (!CSRF_VALUE.equals(http.getHeader(CSRF_HEADER))
                || !webOrigin.equals(http.getHeader(HttpHeaders.ORIGIN))) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Request not allowed from this origin.");
        }
    }

    private ResponseEntity<AuthResponse> respond(HttpStatus status, AuthService.Session session) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookies.issue(session.refreshToken()))
                .body(session.body());
    }

    private static String userAgent(HttpServletRequest http) {
        return http.getHeader(HttpHeaders.USER_AGENT);
    }
}
