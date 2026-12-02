package com.recipi.config;

import java.time.Duration;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * CORS for the web app (08-security.md): exactly WEB_ORIGIN, never a wildcard. Applied by Spring
 * Security ({@code http.cors()}) so preflights are answered before authentication.
 */
@Configuration
public class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(AppProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(properties.webOrigin()));
        cors.setAllowCredentials(true);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        cors.setAllowedHeaders(
                List.of("Authorization", "Content-Type", "X-Requested-With", "X-Request-Id"));
        cors.setExposedHeaders(List.of("X-Request-Id", "Retry-After"));
        cors.setMaxAge(Duration.ofSeconds(600));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // TODO(M05): MV3 service-worker fetches send Origin: chrome-extension://<id>, which this
        // rejects with 403 on every /api/** path, although 08-security.md says the extension
        // needs no CORS rule. Skip CORS processing for bearer requests from chrome-extension://
        // origins on the EXT endpoints, without adding them as allowed origins.
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
