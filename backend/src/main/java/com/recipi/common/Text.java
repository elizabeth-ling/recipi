package com.recipi.common;

/** Small string helpers for request normalisation (strings are already NFC via Jackson). */
public final class Text {

    private Text() {}

    /** Trims, keeping {@code null} as {@code null}. */
    public static String trim(String value) {
        return value == null ? null : value.strip();
    }
}
