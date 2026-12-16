package com.bcmanager.auth;

import com.bcmanager.common.exception.ApiError;
import com.bcmanager.common.web.RequestIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/** Writes the standard error JSON from places where the MVC exception handler is not reached (security filters). */
@Component
public class RestErrorWriter {

    private final ObjectMapper mapper;
    private final Clock clock;

    public RestErrorWriter(ObjectMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String code,
                      String message) throws IOException {
        ApiError body = new ApiError(Instant.now(clock), status.value(), status.getReasonPhrase(), code, message,
                request.getRequestURI(), MDC.get(RequestIdFilter.MDC_KEY), List.of());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getOutputStream(), body);
    }
}
