package org.yearup.controllers.advice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.data.EmptyCartException;
import org.yearup.models.ApiError;

import javax.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.stream.Collectors;

/**
 * Turns exceptions thrown by any controller into one consistent JSON error
 * ({@link ApiError}).
 *
 * <p>Expected problems the user can fix (bad input, an empty cart) keep a
 * specific message. Anything unexpected becomes a generic 500, and the real
 * details are only written to the server log, never sent to the user.
 */
@RestControllerAdvice
public class GlobalExceptionHandler
{
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Errors the code throws on purpose, such as 400 "That username is not available." */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleResponseStatus(ResponseStatusException e, HttpServletRequest request)
    {
        HttpStatus status = e.getStatus();
        String message = e.getReason() != null ? e.getReason() : status.getReasonPhrase();
        return build(status, message, request);
    }

    /** A request body that fails its @Valid checks, such as an empty required field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException e, HttpServletRequest request)
    {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField() + ": " + field.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        return build(HttpStatus.BAD_REQUEST, message, request);
    }

    /** A request body that is not valid JSON, or has a value of the wrong type. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException e, HttpServletRequest request)
    {
        return build(HttpStatus.BAD_REQUEST, "The request body could not be read.", request);
    }

    @ExceptionHandler(EmptyCartException.class)
    public ResponseEntity<ApiError> handleEmptyCart(EmptyCartException e, HttpServletRequest request)
    {
        return build(HttpStatus.BAD_REQUEST, "Your cart is empty.", request);
    }

    /**
     * Security errors are not handled here. Rethrowing them lets Spring Security
     * answer with 401 (not logged in) or 403 (not allowed) as usual. Without this,
     * the catch all below would turn them into a 500.
     */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void rethrowSecurityException(RuntimeException e)
    {
        throw e;
    }

    /** Anything unexpected: log the details, tell the user only that something went wrong. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception e, HttpServletRequest request)
    {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.", request);
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message, HttpServletRequest request)
    {
        ApiError body = new ApiError(
                Instant.now().toString(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }
}
