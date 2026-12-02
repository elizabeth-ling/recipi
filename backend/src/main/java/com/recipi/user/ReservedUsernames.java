package com.recipi.user;

import java.util.Set;

/**
 * Usernames that can't be registered (02-data-model.md, enforced in code). They collide with web
 * routes or API paths ({@code search}: {@code GET /api/users/search}, ADR 0003).
 */
public final class ReservedUsernames {

    static final Set<String> RESERVED =
            Set.of(
                    "admin",
                    "api",
                    "app",
                    "auth",
                    "explore",
                    "extension",
                    "feed",
                    "help",
                    "library",
                    "login",
                    "logout",
                    "me",
                    "messages",
                    "new",
                    "posts",
                    "recipes",
                    "recipi",
                    "root",
                    "search",
                    "settings",
                    "signup",
                    "support",
                    "system",
                    "u",
                    "users",
                    "www");

    private ReservedUsernames() {}

    public static boolean isReserved(String normalizedUsername) {
        return normalizedUsername != null && RESERVED.contains(normalizedUsername);
    }
}
