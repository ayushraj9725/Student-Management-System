package com.student.management.exception;

import com.student.management.shared.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.ZonedDateTime;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApiErrorWriter {
    private final ObjectMapper mapper;

    public static Map<String, Object> body(HttpStatus status, String error, String message) {
        return Map.of("timestamp", ZonedDateTime.now(), "status", status.value(), "error", error, "message", message);
    }

    public static Map<String, Object> failure(String operation, Exception ex) {
        boolean database = ex instanceof DataAccessException || ex instanceof TransactionException;
        var trace = ex.getStackTrace();
        var context = TenantContextHolder.getContext();
        log.error("operation={} status=500 category={} organizationId={} userId={} exception={} origin={}",
                operation, database ? "database" : "internal",
                context == null ? MDC.get("organizationId") : context.organizationId(),
                context == null ? MDC.get("userId") : context.userId(),
                ex.getClass().getSimpleName(), trace.length == 0 ? "unknown" : trace[0]);
        return database ? body(HttpStatus.INTERNAL_SERVER_ERROR, "Database Error",
                "A database persistence error occurred. Please restart the backend service or try again in a moment.")
                : body(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error",
                "An unexpected internal error occurred. Please try again shortly.");
    }

    public void write(HttpServletResponse response, Map<String, Object> body) throws IOException {
        response.setStatus((Integer) body.get("status"));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(mapper.writeValueAsString(body));
    }
}
