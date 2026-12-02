package com.recipi.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * General settings under {@code recipi.*}.
 *
 * @param webOrigin the only allowed browser origin (CORS, CSRF origin check)
 * @param cookieSecure whether the refresh cookie gets {@code Secure}
 * @param rateLimit rate-limit settings
 */
@Validated
@ConfigurationProperties("recipi")
public record AppProperties(@NotBlank String webOrigin, boolean cookieSecure, RateLimit rateLimit) {

    public AppProperties {
        if (rateLimit == null) {
            rateLimit = new RateLimit(1);
        }
    }

    /**
     * @param multiplier multiplies every rule's limit (1 in production)
     */
    public record RateLimit(int multiplier) {
        public RateLimit {
            if (multiplier < 1) {
                multiplier = 1;
            }
        }
    }
}
