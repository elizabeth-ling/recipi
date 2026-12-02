package com.recipi.ratelimit;

import com.recipi.auth.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Enforces {@link RateLimited} rules before the handler runs, and {@code default-write} on every
 * other write. {@code KEY} rules are checked by services, which know the key (e.g. the login
 * identifier).
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final RedisRateLimiter limiter;

    public RateLimitInterceptor(RedisRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RateLimited annotation = method.getMethodAnnotation(RateLimited.class);
        RateLimitRule rule;
        if (annotation != null) {
            rule = annotation.rule();
        } else if (WRITE_METHODS.contains(request.getMethod())) {
            rule = RateLimitRule.DEFAULT_WRITE;
        } else {
            return true;
        }
        if (rule.subject() != RateLimitRule.Subject.KEY) {
            limiter.check(rule, subject(rule, request));
        }
        return true;
    }

    static String subject(RateLimitRule rule, HttpServletRequest request) {
        if (rule.subject() == RateLimitRule.Subject.USER) {
            var user = CurrentUser.idIfPresent();
            if (user.isPresent()) {
                return "user:" + user.get();
            }
        }
        // TODO(M12): X-Forwarded-For first hop behind the trusted proxy (08-security.md).
        return "ip:" + request.getRemoteAddr();
    }
}
