package com.recipi.ratelimit;

import java.time.Duration;

/** Rate-limit rules from 08-security.md that exist so far. Later milestones add theirs. */
public enum RateLimitRule {
    SIGNUP("signup", Subject.IP, 5, Duration.ofHours(1)),
    LOGIN("login", Subject.IP, 10, Duration.ofMinutes(1)),
    LOGIN_ACCOUNT("login-account", Subject.KEY, 10, Duration.ofMinutes(15)),
    REFRESH("refresh", Subject.IP, 30, Duration.ofMinutes(1)),
    /** Any other POST/PUT/PATCH/DELETE; by user, or by IP when anonymous. */
    DEFAULT_WRITE("default-write", Subject.USER, 120, Duration.ofMinutes(1));

    /** What the counter is keyed by. {@code KEY}: a value the caller passes explicitly. */
    public enum Subject {
        IP,
        USER,
        KEY
    }

    private final String id;
    private final Subject subject;
    private final int limit;
    private final Duration window;

    RateLimitRule(String id, Subject subject, int limit, Duration window) {
        this.id = id;
        this.subject = subject;
        this.limit = limit;
        this.window = window;
    }

    public String id() {
        return id;
    }

    public Subject subject() {
        return subject;
    }

    public int limit() {
        return limit;
    }

    public Duration window() {
        return window;
    }
}
