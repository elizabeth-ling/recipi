package com.recipi.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * BCrypt over {@code base64(SHA-256(utf8(password)))} (ADR 0003 A15).
 *
 * <p>BCrypt only reads the first 72 bytes, and Spring Security's {@code BCryptPasswordEncoder}
 * rejects longer input: {@code encode} throws and {@code matches} returns {@code false}. Passwords
 * may be up to 128 code points (up to 512 UTF-8 bytes), so they are pre-hashed to a fixed
 * 44-character ASCII string first. Base64 avoids NUL bytes, which BCrypt treats as a terminator.
 */
public final class PrehashingPasswordEncoder implements PasswordEncoder {

    private final PasswordEncoder bcrypt;

    public PrehashingPasswordEncoder(PasswordEncoder bcrypt) {
        this.bcrypt = bcrypt;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        return bcrypt.encode(prehash(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return bcrypt.matches(prehash(rawPassword), encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return bcrypt.upgradeEncoding(encodedPassword);
    }

    static String prehash(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("rawPassword cannot be null");
        }
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
