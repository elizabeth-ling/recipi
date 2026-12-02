package com.recipi.common;

import org.springframework.http.HttpStatus;

/** Every error code in {@code 03-api-contract.md} with its HTTP status and Problem title. */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Malformed request"),
    CANNOT_FOLLOW_SELF(HttpStatus.BAD_REQUEST, "Cannot follow yourself"),
    COMMENT_DEPTH_EXCEEDED(HttpStatus.BAD_REQUEST, "Comment depth exceeded"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Unauthenticated"),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Token expired"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid credentials"),
    REFRESH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "Refresh token invalid"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Forbidden"),
    INSUFFICIENT_SCOPE(HttpStatus.FORBIDDEN, "Insufficient scope"),
    RECIPE_NOT_EDITABLE(HttpStatus.FORBIDDEN, "Recipe not editable"),
    MUTUAL_FOLLOW_REQUIRED(HttpStatus.FORBIDDEN, "Mutual follow required"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Not found"),
    EMAIL_TAKEN(HttpStatus.CONFLICT, "Email taken"),
    USERNAME_TAKEN(HttpStatus.CONFLICT, "Username taken"),
    RANKING_CHANGED(HttpStatus.CONFLICT, "Ranking changed"),
    SESSION_NOT_ACTIVE(HttpStatus.CONFLICT, "Session not active"),
    MEDIA_NOT_READY(HttpStatus.CONFLICT, "Media not ready"),
    MEDIA_IN_USE(HttpStatus.CONFLICT, "Media in use"),
    ALREADY_ACTIVE_SESSION(HttpStatus.CONFLICT, "Already active session"),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "Payload too large"),
    UPLOAD_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY, "Upload mismatch"),
    UNSUPPORTED_IMAGE(HttpStatus.UNPROCESSABLE_ENTITY, "Unsupported image"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Rate limited"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error");

    private final HttpStatus status;
    private final String title;

    ErrorCode(HttpStatus status, String title) {
        this.status = status;
        this.title = title;
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }
}
