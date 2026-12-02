package com.recipi.config;

import com.recipi.auth.JwtAuthFilter;
import com.recipi.auth.JwtService;
import com.recipi.auth.PrehashingPasswordEncoder;
import com.recipi.common.ErrorCode;
import com.recipi.common.ProblemWriter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Stateless bearer-token security (08-security.md). Spring's CSRF tokens are off: the only
 * cookie-authenticated endpoints (refresh, logout) check {@code X-Requested-With} and {@code
 * Origin} in {@code AuthController}.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final int BCRYPT_STRENGTH = 12;

    @Bean
    SecurityFilterChain apiSecurity(
            HttpSecurity http,
            JwtService jwtService,
            ProblemWriter problemWriter,
            @Qualifier("corsConfigurationSource") CorsConfigurationSource corsSource)
            throws Exception {
        CorsFilter corsFilter = new CorsFilter(corsSource);
        corsFilter.setCorsProcessor(new ProblemCorsProcessor(problemWriter));
        http.csrf(AbstractHttpConfigurer::disable)
                // Our own CorsFilter (below) so rejections are Problem Details.
                .cors(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth ->
                        auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                                .permitAll()
                                .requestMatchers("/error")
                                .permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/health")
                                .permitAll()
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/auth/signup",
                                        "/api/auth/login",
                                        "/api/auth/refresh",
                                        "/api/auth/logout")
                                .permitAll()
                                .requestMatchers("/api/**")
                                .authenticated()
                                // Nothing else is served on this port: 404, not 401.
                                .anyRequest()
                                .permitAll())
                .exceptionHandling(e ->
                        e.authenticationEntryPoint(
                                        (request, response, ex) -> {
                                            Object reason =
                                                    request.getAttribute(
                                                            JwtAuthFilter.ERROR_ATTRIBUTE);
                                            ErrorCode code =
                                                    reason == ErrorCode.TOKEN_EXPIRED
                                                            ? ErrorCode.TOKEN_EXPIRED
                                                            : ErrorCode.UNAUTHENTICATED;
                                            problemWriter.write(
                                                    request,
                                                    response,
                                                    code,
                                                    code == ErrorCode.TOKEN_EXPIRED
                                                            ? "Access token expired."
                                                            : "Log in to continue.");
                                        })
                                .accessDeniedHandler((request, response, ex) ->
                                        problemWriter.write(
                                                request,
                                                response,
                                                ErrorCode.FORBIDDEN,
                                                "Not allowed.")))
                .addFilterBefore(corsFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(
                        new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        // Pre-hashed so passwords over BCrypt's 72-byte limit work (ADR 0003 A15).
        return new PrehashingPasswordEncoder(new BCryptPasswordEncoder(BCRYPT_STRENGTH));
    }
}
