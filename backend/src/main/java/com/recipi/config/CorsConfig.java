package com.recipi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** CORS for the web app (08-security.md): exactly WEB_ORIGIN, never a wildcard. */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String webOrigin;

    public CorsConfig(@Value("${recipi.web-origin}") String webOrigin) {
        this.webOrigin = webOrigin;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(webOrigin)
                .allowCredentials(true)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE")
                .allowedHeaders("Authorization", "Content-Type", "X-Requested-With", "X-Request-Id")
                .exposedHeaders("X-Request-Id")
                .maxAge(600);
    }
}
