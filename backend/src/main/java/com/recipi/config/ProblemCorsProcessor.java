package com.recipi.config;

import com.recipi.common.ErrorCode;
import com.recipi.common.ProblemWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;

/**
 * Spring's CORS checks, but a rejected request (foreign {@code Origin}) gets {@code 403 FORBIDDEN}
 * Problem Details instead of the plain-text "Invalid CORS request".
 */
class ProblemCorsProcessor extends DefaultCorsProcessor {

    private final ProblemWriter problemWriter;

    ProblemCorsProcessor(ProblemWriter problemWriter) {
        this.problemWriter = problemWriter;
    }

    @Override
    public boolean processRequest(
            CorsConfiguration config, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        boolean allowed = super.processRequest(config, request, response);
        if (!allowed) {
            problemWriter.write(
                    request,
                    response,
                    ErrorCode.FORBIDDEN,
                    "Request not allowed from this origin.");
        }
        return allowed;
    }

    @Override
    protected void rejectRequest(ServerHttpResponse response) {
        // Body written by processRequest.
    }
}
