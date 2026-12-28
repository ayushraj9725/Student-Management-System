package com.student.management.exception;

import com.student.management.shared.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerMapping;

import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private void logDenied(HttpServletRequest request, int status, Exception ex) {
        var context = TenantContextHolder.getContext();
        log.warn("operation=access status={} route={} organizationId={} userId={} reason={}", status,
                request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE), TenantContextHolder.getTenantId(),
                context == null ? null : context.userId(), ex.getClass().getSimpleName());
    }

    @ExceptionHandler(RateLimitException.class)
    public ResponseEntity<Map<String, Object>> handleLimit(RateLimitException ex, HttpServletRequest request) {
        logDenied(request, 429, ex);
        var status = HttpStatus.TOO_MANY_REQUESTS;
        return ResponseEntity.status(status).header("Retry-After", Long.toString(ex.getRetryAfterSeconds()))
                .body(ApiErrorWriter.body(status, status.getReasonPhrase(), ex.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleResourceNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        logDenied(request, 404, ex);
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.NOT_FOUND.value());
        error.put("error", "Not Found");
        error.put("message", ex.getMessage());
        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateResource(DuplicateResourceException ex) {
        log.warn("operation=persistence status=409 reason=duplicate organizationId={}", TenantContextHolder.getTenantId());
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.CONFLICT.value());
        error.put("error", "Conflict / Duplicate Record");
        error.put("message", ex.getMessage());
        return new ResponseEntity<>(error, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(BadRequestException ex) {
        log.debug("operation=validation status=400 reason=bad_request organizationId={}", TenantContextHolder.getTenantId());
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.BAD_REQUEST.value());
        error.put("error", "Bad Request");
        error.put("message", ex.getMessage());
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleArgumentTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.debug("operation=validation status=400 reason=type_mismatch parameter={}", ex.getName());
        return ResponseEntity.badRequest().body(ApiErrorWriter.body(HttpStatus.BAD_REQUEST, "Bad Request",
                "Invalid value for parameter: " + ex.getName()));
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleMessageNotReadable(org.springframework.http.converter.HttpMessageNotReadableException ex) {
        log.debug("operation=validation status=400 reason=unreadable_body");
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.BAD_REQUEST.value());
        error.put("error", "Bad Request");
        error.put("message", "Request payload could not be read or was empty. Please verify your submitted form data.");
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Map<String, Object>> handleForbidden(ForbiddenException ex, HttpServletRequest request) {
        logDenied(request, 403, ex);
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.FORBIDDEN.value());
        error.put("error", "Forbidden / Access Denied");
        error.put("message", ex.getMessage());
        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(org.springframework.security.access.AccessDeniedException ex,
                                                                 HttpServletRequest request) {
        logDenied(request, 403, ex);
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.FORBIDDEN.value());
        error.put("error", "Forbidden / Access Denied");
        error.put("message", ex.getMessage() != null ? ex.getMessage() : "Access denied. You do not possess adequate permissions for this resource.");
        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(com.student.management.shared.exception.TenantSuspendedException.class)
    public ResponseEntity<Map<String, Object>> handleTenantSuspended(com.student.management.shared.exception.TenantSuspendedException ex,
                                                                    HttpServletRequest request) {
        logDenied(request, 403, ex);
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.FORBIDDEN.value());
        error.put("error", "Tenant Suspended");
        error.put("message", ex.getMessage());
        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleUploadLimit() {
        return ResponseEntity.status(413).body(ApiErrorWriter.body(HttpStatus.valueOf(413), "Content Too Large",
                "Maximum file size is 2 MB."));
    }

    @ExceptionHandler(org.springframework.web.multipart.MultipartException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidMultipart() {
        return ResponseEntity.badRequest().body(ApiErrorWriter.body(HttpStatus.BAD_REQUEST, "Bad Request", "Invalid file upload."));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        log.debug("operation=validation status=400 reason=invalid_fields count={}", ex.getBindingResult().getErrorCount());
        Map<String, String> errors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.isBindingFailure() ? "Invalid value" : error.getDefaultMessage());
        }

        Map<String, Object> response = new HashMap<>();
        response.put("timestamp", ZonedDateTime.now());
        response.put("status", HttpStatus.BAD_REQUEST.value());
        response.put("error", "Validation Failed");
        response.put("message", "Please correct the errors in the form fields.");
        response.put("errors", errors);

        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("operation=persistence status=409 organizationId={} reason={}", TenantContextHolder.getTenantId(),
                ex.getMostSpecificCause().getClass().getSimpleName());
        Map<String, Object> error = new HashMap<>();
        error.put("timestamp", ZonedDateTime.now());
        error.put("status", HttpStatus.CONFLICT.value());
        error.put("error", "Conflict / Duplicate Record");
        error.put("message", "A record with these unique details already exists or violates a database constraint.");
        return new ResponseEntity<>(error, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleStaleEdit(org.springframework.orm.ObjectOptimisticLockingFailureException ex) {
        log.warn("operation=persistence status=409 reason=stale_version organizationId={}", TenantContextHolder.getTenantId());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorWriter.body(HttpStatus.CONFLICT, "Conflict",
                "This record was changed by someone else. Reload and try again."));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDatabaseException(DataAccessException ex, HttpServletRequest request) {
        return ResponseEntity.internalServerError().body(ApiErrorWriter.failure(operation(request), ex));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneralException(Exception ex, HttpServletRequest request) {
        return ResponseEntity.internalServerError().body(ApiErrorWriter.failure(operation(request), ex));
    }

    private String operation(HttpServletRequest request) {
        Object handler = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
        if (handler instanceof org.springframework.web.method.HandlerMethod method) {
            return method.getBeanType().getSimpleName() + "." + method.getMethod().getName();
        }
        return "request";
    }
}
