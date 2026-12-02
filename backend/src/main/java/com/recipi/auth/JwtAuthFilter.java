package com.recipi.auth;

import com.recipi.common.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates {@code Authorization: Bearer <access JWT>}. An invalid or expired token leaves the
 * request anonymous and records why in {@link #ERROR_ATTRIBUTE}, so the entry point can answer
 * {@code TOKEN_EXPIRED} or {@code UNAUTHENTICATED} if the endpoint needs authentication.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ERROR_ATTRIBUTE = JwtAuthFilter.class.getName() + ".error";
    static final String BEARER = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            String token = header.substring(BEARER.length()).strip();
            // TODO(M05): ext_ tokens are handled by ExtensionTokenAuthFilter.
            try {
                UUID userId = jwtService.verify(token);
                var authentication =
                        new UsernamePasswordAuthenticationToken(
                                new AuthenticatedUser(userId),
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_USER")));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtService.TokenExpiredException e) {
                request.setAttribute(ERROR_ATTRIBUTE, ErrorCode.TOKEN_EXPIRED);
            } catch (JwtService.InvalidTokenException e) {
                request.setAttribute(ERROR_ATTRIBUTE, ErrorCode.UNAUTHENTICATED);
            }
        }
        chain.doFilter(request, response);
    }
}
