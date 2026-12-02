package com.recipi.auth;

import com.recipi.common.ApiException.FieldError;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Password rules (08-security.md): 10–128 characters, not equal to the username or email, not in
 * the bundled list of the 10,000 most common passwords. No composition rules.
 */
@Component
public class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;
    static final String LIST_RESOURCE = "/security/common-passwords.txt";

    private final Set<String> common;

    public PasswordPolicy() {
        this.common = load();
    }

    /** Returns field errors for {@code password}; empty when it is acceptable. */
    public List<FieldError> check(String password, String username, String email) {
        List<FieldError> errors = new ArrayList<>();
        if (password == null) {
            errors.add(new FieldError("password", "must not be null"));
            return errors;
        }
        int length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            errors.add(
                    new FieldError(
                            "password",
                            "must be between "
                                    + MIN_LENGTH
                                    + " and "
                                    + MAX_LENGTH
                                    + " characters"));
            return errors;
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if ((username != null && lower.equals(username.toLowerCase(Locale.ROOT)))
                || (email != null && lower.equals(email.toLowerCase(Locale.ROOT)))) {
            errors.add(new FieldError("password", "must not be your username or email"));
        } else if (isCommon(password)) {
            errors.add(new FieldError("password", "is too common"));
        }
        return errors;
    }

    public boolean isCommon(String password) {
        return common.contains(password.toLowerCase(Locale.ROOT));
    }

    private static Set<String> load() {
        try (InputStream in = PasswordPolicy.class.getResourceAsStream(LIST_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + LIST_RESOURCE);
            }
            Set<String> set = new HashSet<>();
            try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String entry = line.strip();
                    if (!entry.isEmpty()) {
                        set.add(entry.toLowerCase(Locale.ROOT));
                    }
                }
            }
            return Set.copyOf(set);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
