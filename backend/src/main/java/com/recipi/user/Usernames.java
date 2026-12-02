package com.recipi.user;

import java.util.Locale;
import java.util.regex.Pattern;

/** Username normalisation: trim and lowercase before validation (02-data-model.md). */
public final class Usernames {

    public static final String REGEX = "^[a-z0-9_]{3,20}$";
    public static final String MESSAGE = "must match " + REGEX;
    public static final Pattern PATTERN = Pattern.compile(REGEX);

    private Usernames() {}

    public static String normalize(String raw) {
        return raw == null ? null : raw.strip().toLowerCase(Locale.ROOT);
    }

    public static boolean isValid(String normalized) {
        return normalized != null && PATTERN.matcher(normalized).matches();
    }
}
