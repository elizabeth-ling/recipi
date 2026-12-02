package com.recipi.ratelimit;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.recipi.config.AppProperties;
import com.recipi.support.MutableClock;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class RedisRateLimiterTest {

    @Test
    @SuppressWarnings("unchecked")
    void failsOpenWhenRedisIsUnavailable() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.increment(anyString())).thenThrow(new RedisConnectionFailureException("down"));
        RedisRateLimiter limiter =
                new RedisRateLimiter(
                        redis,
                        new MutableClock(),
                        new AppProperties("http://localhost:3000", false, null));

        assertThatCode(
                        () -> {
                            for (int i = 0; i < 50; i++) {
                                limiter.check(RateLimitRule.LOGIN, "ip:127.0.0.1");
                            }
                        })
                .doesNotThrowAnyException();
    }
}
