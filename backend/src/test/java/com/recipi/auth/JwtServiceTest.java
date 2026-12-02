package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.recipi.config.JwtProperties;
import com.recipi.support.MutableClock;
import io.jsonwebtoken.Jwts;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final byte[] SECRET = filled(64, (byte) 7);
    private static final byte[] OTHER_SECRET = filled(64, (byte) 9);

    private final MutableClock clock = new MutableClock();
    private final JwtService jwt = new JwtService(props(SECRET), clock);

    @Test
    void signsAndVerifiesAccessToken() {
        UUID userId = UUID.randomUUID();

        String token = jwt.issue(userId);

        assertThat(jwt.verify(token)).isEqualTo(userId);
        assertThat(jwt.ttlSeconds()).isEqualTo(900);
    }

    @Test
    void tokenCarriesRequiredClaims() {
        String token = jwt.issue(UUID.randomUUID());

        var claims =
                Jwts.parser()
                        .verifyWith(new SecretKeySpec(SECRET, "HmacSHA256"))
                        .clock(() -> Date.from(clock.instant()))
                        .build()
                        .parseSignedClaims(token)
                        .getPayload();
        assertThat(claims.getIssuer()).isEqualTo("recipi");
        assertThat(claims.get("typ", String.class)).isEqualTo("access");
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime())
                .isEqualTo(Duration.ofMinutes(15).toMillis());
    }

    @Test
    void acceptsWithinThirtySecondLeewayThenExpires() {
        String token = jwt.issue(UUID.randomUUID());

        clock.advance(Duration.ofMinutes(15).plusSeconds(29));
        assertThat(jwt.verify(token)).isNotNull();

        clock.advance(Duration.ofSeconds(2));
        assertThatThrownBy(() -> jwt.verify(token))
                .isInstanceOf(JwtService.TokenExpiredException.class);
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String token = new JwtService(props(OTHER_SECRET), clock).issue(UUID.randomUUID());

        assertThatThrownBy(() -> jwt.verify(token))
                .isInstanceOf(JwtService.InvalidTokenException.class);
    }

    @Test
    void rejectsTokenWithWrongType() {
        String token =
                Jwts.builder()
                        .subject(UUID.randomUUID().toString())
                        .issuer("recipi")
                        .issuedAt(Date.from(clock.instant()))
                        .expiration(Date.from(clock.instant().plusSeconds(900)))
                        .claim("typ", "refresh")
                        .signWith(new SecretKeySpec(SECRET, "HmacSHA256"), Jwts.SIG.HS256)
                        .compact();

        assertThatThrownBy(() -> jwt.verify(token))
                .isInstanceOf(JwtService.InvalidTokenException.class);
    }

    @Test
    void rejectsTokenWithWrongIssuer() {
        String token =
                Jwts.builder()
                        .subject(UUID.randomUUID().toString())
                        .issuer("someone-else")
                        .expiration(Date.from(clock.instant().plusSeconds(900)))
                        .claim("typ", "access")
                        .signWith(new SecretKeySpec(SECRET, "HmacSHA256"), Jwts.SIG.HS256)
                        .compact();

        assertThatThrownBy(() -> jwt.verify(token))
                .isInstanceOf(JwtService.InvalidTokenException.class);
    }

    @Test
    void expiredTokenWithWrongIssuerOrTypeIsInvalidNotExpired() {
        for (String[] claims : new String[][] {{"someone-else", "access"}, {"recipi", "refresh"}}) {
            String token =
                    Jwts.builder()
                            .subject(UUID.randomUUID().toString())
                            .issuer(claims[0])
                            .expiration(Date.from(clock.instant().minusSeconds(3600)))
                            .claim("typ", claims[1])
                            .signWith(new SecretKeySpec(SECRET, "HmacSHA256"), Jwts.SIG.HS256)
                            .compact();

            assertThatThrownBy(() -> jwt.verify(token))
                    .as(String.join("/", claims))
                    .isInstanceOf(JwtService.InvalidTokenException.class);
        }
    }

    @Test
    void rejectsGarbage() {
        assertThatThrownBy(() -> jwt.verify("not.a.jwt"))
                .isInstanceOf(JwtService.InvalidTokenException.class);
        assertThatThrownBy(() -> jwt.verify(""))
                .isInstanceOf(JwtService.InvalidTokenException.class);
    }

    @Test
    void refusesSecretsShorterThan64Bytes() {
        assertThatThrownBy(() -> new JwtService(props(filled(63, (byte) 1)), clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("64 bytes");
        assertThatThrownBy(() -> new JwtService(new JwtProperties("", null, null), clock))
                .isInstanceOf(IllegalStateException.class);
    }

    private static JwtProperties props(byte[] secret) {
        return new JwtProperties(Base64.getEncoder().encodeToString(secret), null, null);
    }

    private static byte[] filled(int length, byte value) {
        byte[] bytes = new byte[length];
        java.util.Arrays.fill(bytes, value);
        return bytes;
    }
}
