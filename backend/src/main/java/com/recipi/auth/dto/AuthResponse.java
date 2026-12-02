package com.recipi.auth.dto;

import com.recipi.user.dto.MeResponse;

/** Body of signup, login and refresh. */
public record AuthResponse(String accessToken, long expiresIn, MeResponse user) {}
