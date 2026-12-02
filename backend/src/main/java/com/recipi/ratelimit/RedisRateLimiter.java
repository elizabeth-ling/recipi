package com.recipi.ratelimit;

import com.recipi.common.ApiException;
import com.recipi.common.ErrorCode;
import com.recipi.config.AppProperties;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * Fixed-window counters in Redis (08-security.md): {@code INCR} plus {@code EXPIRE} on the first
 * increment, key {@code rl:{rule}:{subject}:{windowStart}}. Both run in one Lua script so a crash
 * between them can't leave a counter without a TTL. Fails open (and logs ERROR) when Redis is
 * unavailable; {@code spring.data.redis.timeout} bounds how long that takes.
 */
@Component
public class RedisRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    private static final RedisScript<Long> INCR_WITH_TTL =
            RedisScript.of(
                    """
                    local count = redis.call('INCR', KEYS[1])
                    if count == 1 then
                      redis.call('EXPIRE', KEYS[1], ARGV[1])
                    end
                    return count
                    """,
                    Long.class);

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
            count = redis.execute(INCR_WITH_TTL, List.of(key), Long.toString(windowSeconds + 1));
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
