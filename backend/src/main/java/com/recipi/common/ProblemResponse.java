package com.recipi.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** RFC 9457 Problem Details plus Recipi's {@code code}, {@code errors} and {@code requestId}. */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ProblemResponse(
        String type,
        String title,
        int status,
        String code,
        String detail,
        List<ApiException.FieldError> errors,
        String requestId) {

    public static ProblemResponse of(
            ErrorCode code, String detail, List<ApiException.FieldError> errors, String requestId) {
        return new ProblemResponse(
                "about:blank",
                code.title(),
                code.status().value(),
                code.name(),
                detail,
                code == ErrorCode.VALIDATION_FAILED ? errors : List.of(),
                requestId);
    }
}
