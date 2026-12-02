package com.recipi.config;

import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT and refresh-token settings ({@code recipi.jwt.*}). The secret is base64 and must decode to at
 * least 64 bytes; otherwise the application refuses to start (08-security.md).
 */
@ConfigurationProperties("recipi.jwt")
public record JwtProperties(String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {

    public static final int MIN_SECRET_BYTES = 64;

    public JwtProperties {
        if (accessTokenTtl == null) {
            accessTokenTtl = Duration.ofMinutes(15);
        }
        if (refreshTokenTtl == null) {
            refreshTokenTtl = Duration.ofDays(30);
        }
    }

    /** Decoded secret bytes; throws if missing, not base64, or shorter than 64 bytes. */
    public byte[] secretBytes() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "JWT_SECRET is not set (base64 of at least 64 random bytes)");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secret.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT_SECRET is not valid base64");
        }
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must decode to at least " + MIN_SECRET_BYTES + " bytes");
        }
        return bytes;
    }
}
