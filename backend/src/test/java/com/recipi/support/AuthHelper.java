package com.recipi.support;

import com.recipi.auth.JwtService;
import com.recipi.user.User;
import org.springframework.stereotype.Component;

/** Mints access tokens for test users without going through login (and its rate limits). */
@Component
public class AuthHelper {

    private final JwtService jwtService;

    public AuthHelper(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    public String token(User user) {
        return jwtService.issue(user.getId());
    }

    public String bearer(User user) {
        return "Bearer " + token(user);
    }
}
