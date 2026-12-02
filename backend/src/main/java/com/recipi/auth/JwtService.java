package com.recipi.auth;

import com.recipi.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/**
 * Issues and verifies access JWTs (08-security.md): HS256, {@code sub} user id, {@code iat}, {@code
 * exp} (+15 min), {@code jti}, {@code typ: "access"}, {@code iss: "recipi"}, 30 s leeway.
 */
@Service
public class JwtService {

    static final String ISSUER = "recipi";
    static final String TYPE_CLAIM = "typ";
    static final String ACCESS_TYPE = "access";
    static final long LEEWAY_SECONDS = 30;

    private final SecretKey key;
    private final Duration ttl;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        this.key = new SecretKeySpec(properties.secretBytes(), "HmacSHA256");
        this.ttl = properties.accessTokenTtl();
        this.clock = clock;
    }

    public String issue(UUID userId) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(userId.toString())
                .issuer(ISSUER)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .id(UUID.randomUUID().toString())
                .claim(TYPE_CLAIM, ACCESS_TYPE)
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public long ttlSeconds() {
        return ttl.toSeconds();
    }

    /**
     * Returns the user id of a valid access token.
     *
     * @throws TokenExpiredException if the token is otherwise valid but expired
     * @throws InvalidTokenException for any other problem (signature, issuer, type, format)
     */
    public UUID verify(String token) {
        Claims claims;
        try {
            claims =
                    Jwts.parser()
                            .verifyWith(key)
                            .requireIssuer(ISSUER)
                            .clockSkewSeconds(LEEWAY_SECONDS)
                            .clock(() -> Date.from(clock.instant()))
                            .build()
                            .parseSignedClaims(token)
                            .getPayload();
        } catch (ExpiredJwtException e) {
            // jjwt checks exp before required claims (the signature is already verified):
            // only a token that is otherwise ours counts as expired.
            Claims expired = e.getClaims();
            if (ISSUER.equals(expired.getIssuer())
                    && ACCESS_TYPE.equals(expired.get(TYPE_CLAIM, String.class))) {
                throw new TokenExpiredException();
            }
            throw new InvalidTokenException();
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException();
        }
        if (!ACCESS_TYPE.equals(claims.get(TYPE_CLAIM, String.class))) {
            throw new InvalidTokenException();
        }
        try {
            return UUID.fromString(claims.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidTokenException();
        }
    }

    public static class InvalidTokenException extends RuntimeException {
        InvalidTokenException() {
            super("invalid access token", null, false, false);
        }
    }

    public static class TokenExpiredException extends RuntimeException {
        TokenExpiredException() {
            super("expired access token", null, false, false);
        }
    }
}
