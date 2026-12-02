package com.recipi.auth;

import com.recipi.config.AppProperties;
import com.recipi.config.JwtProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Builds the {@code recipi_rt} cookie: {@code HttpOnly; SameSite=Lax; Path=/api/auth;
 * Max-Age=2592000} plus {@code Secure} unless {@code COOKIE_SECURE=false}.
 */
@Component
public class RefreshCookieFactory {

    public static final String NAME = "recipi_rt";
    public static final String PATH = "/api/auth";

    private final boolean secure;
    private final Duration maxAge;

    public RefreshCookieFactory(AppProperties app, JwtProperties jwt) {
        this.secure = app.cookieSecure();
        this.maxAge = jwt.refreshTokenTtl();
    }

    public String issue(String token) {
        return build(token, maxAge);
    }

    public String clear() {
        return build("", Duration.ZERO);
    }

    private String build(String value, Duration age) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(PATH)
                .maxAge(age)
                .build()
                .toString();
    }
}
