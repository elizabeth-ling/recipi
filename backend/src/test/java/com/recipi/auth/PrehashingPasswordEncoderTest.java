package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class PrehashingPasswordEncoderTest {

    // Strength 4 keeps the unit test fast; production uses SecurityConfig.BCRYPT_STRENGTH.
    private final PrehashingPasswordEncoder encoder =
            new PrehashingPasswordEncoder(new BCryptPasswordEncoder(4));

    @Test
    void encodesAndMatchesPasswordsLongerThan72Bytes() {
        String ascii = "x".repeat(128);
        String emoji = "🍅".repeat(128); // 512 UTF-8 bytes

        assertThat(encoder.matches(ascii, encoder.encode(ascii))).isTrue();
        assertThat(encoder.matches(emoji, encoder.encode(emoji))).isTrue();
    }

    @Test
    void passwordsSharingThe72BytePrefixAreDistinct() {
        String hash = encoder.encode("a".repeat(72) + "one");

        assertThat(encoder.matches("a".repeat(72) + "two", hash)).isFalse();
        assertThat(encoder.matches("a".repeat(72), hash)).isFalse();
    }

    @Test
    void storesABcryptHashOfFixedLengthAsciiPrehash() {
        assertThat(PrehashingPasswordEncoder.prehash("🍅".repeat(128)))
                .matches("^[A-Za-z0-9+/]{43}=$");
        assertThat(encoder.encode("correct horse battery")).startsWith("$2a$04$");
    }
}
