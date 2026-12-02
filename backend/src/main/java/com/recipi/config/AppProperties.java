package com.recipi.config;

import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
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
        webOrigin = normalizeOrigin(webOrigin);
        if (rateLimit == null) {
            rateLimit = new RateLimit(1);
        }
    }

    /**
     * Returns {@code scheme://host[:port]} in lowercase, as browsers send it in {@code Origin}. A
     * trailing slash is dropped; any other path, a query, a fragment or user info fails startup,
     * since an origin that never matches would make every refresh and logout {@code 403}.
     */
    static String normalizeOrigin(String origin) {
        if (origin == null || origin.isBlank()) {
            return origin; // @NotBlank reports it
        }
        URI uri;
        try {
            uri = new URI(origin.strip());
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("recipi.web-origin is not a valid URL", e);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String path = uri.getRawPath();
        if (!(scheme.equals("http") || scheme.equals("https"))
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null
                || !(path == null || path.isEmpty() || path.equals("/"))) {
            throw new IllegalArgumentException(
                    "recipi.web-origin must be scheme://host[:port], e.g. https://recipi.app");
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        return scheme + "://" + host + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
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
