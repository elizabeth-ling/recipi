package com.recipi.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The only way business code reports an error. {@link GlobalExceptionHandler} turns it into Problem
 * Details; {@code headers} are copied onto the response (e.g. {@code Retry-After}).
 */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final List<FieldError> errors;
    private final Map<String, List<String>> headers = new LinkedHashMap<>();

    public ApiException(ErrorCode code, String detail) {
        this(code, detail, List.of());
    }

    public ApiException(ErrorCode code, String detail, List<FieldError> errors) {
        super(detail);
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    public static ApiException validation(String field, String message) {
        return validation(List.of(new FieldError(field, message)));
    }

    public static ApiException validation(List<FieldError> errors) {
        return new ApiException(
                ErrorCode.VALIDATION_FAILED, "One or more fields are invalid.", errors);
    }

    public static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND, "Not found.");
    }

    public ApiException withHeader(String name, String value) {
        headers.computeIfAbsent(name, k -> new java.util.ArrayList<>()).add(value);
        return this;
    }

    public ErrorCode code() {
        return code;
    }

    public String detail() {
        return getMessage();
    }

    public List<FieldError> errors() {
        return errors;
    }

    public Map<String, List<String>> headers() {
        return headers;
    }

    public record FieldError(String field, String message) {}
}
