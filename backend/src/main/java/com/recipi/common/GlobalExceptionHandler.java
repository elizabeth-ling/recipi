package com.recipi.common;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Maps every exception to Problem Details (03-api-contract.md "Error format"). */
@RestControllerAdvice
@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemResponse> handleApi(ApiException e, HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        e.headers().forEach(headers::addAll);
        return respond(e.code(), e.detail(), e.errors(), headers, request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemResponse> handleInvalid(
            MethodArgumentNotValidException e, HttpServletRequest request) {
        List<ApiException.FieldError> errors =
                e.getBindingResult().getFieldErrors().stream()
                        .map(f -> new ApiException.FieldError(f.getField(), f.getDefaultMessage()))
                        .toList();
        return respond(
                ErrorCode.VALIDATION_FAILED,
                "One or more fields are invalid.",
                errors,
                new HttpHeaders(),
                request);
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        HttpMediaTypeNotSupportedException.class,
        // No 406 in the contract: an Accept header that excludes JSON is a bad request.
        HttpMediaTypeNotAcceptableException.class
    })
    ResponseEntity<ProblemResponse> handleMalformed(Exception e, HttpServletRequest request) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof RequestSizeLimitFilter.PayloadTooLargeException) {
                return respond(
                        ErrorCode.PAYLOAD_TOO_LARGE,
                        RequestSizeLimitFilter.DETAIL,
                        List.of(),
                        new HttpHeaders(),
                        request);
            }
        }
        return respond(
                ErrorCode.MALFORMED_REQUEST,
                "The request could not be read.",
                List.of(),
                new HttpHeaders(),
                request);
    }

    @ExceptionHandler(MissingRequestCookieException.class)
    ResponseEntity<ProblemResponse> handleMissingCookie(
            MissingRequestCookieException e, HttpServletRequest request) {
        return respond(
                ErrorCode.REFRESH_TOKEN_INVALID,
                "Refresh token missing.",
                List.of(),
                new HttpHeaders(),
                request);
    }

    /** Unknown paths and unsupported methods both mean "no such endpoint" (ADR 0003). */
    @ExceptionHandler({
        NoResourceFoundException.class,
        HttpRequestMethodNotSupportedException.class
    })
    ResponseEntity<ProblemResponse> handleNotFound(Exception e, HttpServletRequest request) {
        return respond(ErrorCode.NOT_FOUND, "Not found.", List.of(), new HttpHeaders(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemResponse> handleUnexpected(Exception e, HttpServletRequest request) {
        log.error(
                "Unhandled {} on {} {}",
                e.getClass().getName(),
                request.getMethod(),
                request.getRequestURI(),
                e);
        return respond(
                ErrorCode.INTERNAL_ERROR,
                "Something went wrong.",
                List.of(),
                new HttpHeaders(),
                request);
    }

    private static ResponseEntity<ProblemResponse> respond(
            ErrorCode code,
            String detail,
            List<ApiException.FieldError> errors,
            HttpHeaders headers,
            HttpServletRequest request) {
        return ResponseEntity.status(code.status())
                .headers(headers)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ProblemResponse.of(code, detail, errors, ProblemWriter.requestId(request)));
    }
}
