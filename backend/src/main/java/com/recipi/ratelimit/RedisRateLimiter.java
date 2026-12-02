package com.recipi.ratelimit;

import com.recipi.common.ApiException;
import com.recipi.common.ErrorCode;
import com.recipi.config.AppProperties;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Fixed-window counters in Redis (08-security.md): {@code INCR} plus {@code EXPIRE} on the first
 * increment, key {@code rl:{rule}:{subject}:{windowStart}}. Fails open (and logs ERROR) when Redis
 * is unavailable.
 */
@Component
public class RedisRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final int multiplier;

    public RedisRateLimiter(StringRedisTemplate redis, Clock clock, AppProperties properties) {
        this.redis = redis;
        this.clock = clock;
        this.multiplier = properties.rateLimit().multiplier();
    }

    /**
     * Counts one hit for {@code subject} under {@code rule}.
     *
     * @throws ApiException {@code 429 RATE_LIMITED} with {@code Retry-After} when over the limit
     */
    public void check(RateLimitRule rule, String subject) {
        long windowSeconds = rule.window().toSeconds();
        long nowSeconds = clock.instant().getEpochSecond();
        long windowStart = nowSeconds - Math.floorMod(nowSeconds, windowSeconds);
        String key = "rl:" + rule.id() + ":" + subject + ":" + windowStart;

        Long count;
        try {
            count = redis.opsForValue().increment(key);
            if (count != null && count == 1) {
                redis.expire(key, Duration.ofSeconds(windowSeconds + 1));
            }
        } catch (RuntimeException e) {
            log.error("Rate limiter unavailable, allowing request (rule {})", rule.id(), e);
            return;
        }
        if (count != null && count > (long) rule.limit() * multiplier) {
            long retryAfter = Math.max(1, windowStart + windowSeconds - nowSeconds);
            throw new ApiException(ErrorCode.RATE_LIMITED, "Too many requests. Try again later.")
                    .withHeader("Retry-After", Long.toString(retryAfter));
        }
    }
}
