package com.recipi.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Applies a rate-limit rule to a controller method ({@link RateLimitInterceptor}). Write methods
 * without it get {@link RateLimitRule#DEFAULT_WRITE}.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimited {
    RateLimitRule rule();
}
