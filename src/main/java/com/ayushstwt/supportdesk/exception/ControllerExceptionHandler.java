package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.ApiError;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every failure into the {@link ApiResponse} envelope. Extending
 * {@link ResponseEntityExceptionHandler} keeps the status of Spring's own exceptions. The content type
 * is always set, because a client of the streaming endpoint may accept only text/event-stream.
 */
@Slf4j
@RestControllerAdvice
public class ControllerExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String INTERNAL_ERROR = "INTERNAL_ERROR";
    private static final String UNEXPECTED_MESSAGE = "An unexpected error occurred";

    @ExceptionHandler(BaseException.class)
    public ResponseEntity<ApiResponse<Void>> handleBase(BaseException ex, HttpServletRequest request) {
        ErrorMessages error = ex.getErrorMessage();
        if (error.getHttpStatus().is5xxServerError()) {
            log.error("{}: {} on {}", error.name(), ex.getMessage(), request.getRequestURI(), ex);
        } else {
            log.warn("{}: {}", error.name(), ex.getMessage());
        }
        return ResponseEntity.status(error.getHttpStatus())
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.error(error.name(), ex.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(AiRateLimitException.class)
    public ResponseEntity<ApiResponse<Void>> handleRateLimit(AiRateLimitException ex, HttpServletRequest request) {
        ErrorMessages error = ex.getErrorMessage();
        log.warn("{}: {} on {}", error.name(), ex.getMessage(), request.getRequestURI());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(error.getHttpStatus())
                .contentType(MediaType.APPLICATION_JSON);
        if (ex.getRetryAfter() != null) {
            response.header(HttpHeaders.RETRY_AFTER, ex.getRetryAfter());
        }
        return response.body(ApiResponse.error(error.name(), ex.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(UsageLimitException.class)
    public ResponseEntity<ApiResponse<Void>> handleUsageLimit(UsageLimitException ex, HttpServletRequest request) {
        ErrorMessages error = ex.getErrorMessage();
        log.warn("{}: {} on {}", error.name(), ex.getMessage(), request.getRequestURI());
        return ResponseEntity.status(error.getHttpStatus())
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(ex.getRetryAfterSeconds()))
                .body(ApiResponse.error(error.name(), ex.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<Object> handleInvalidRequest(InvalidRequestException ex, WebRequest request) {
        return validationFailed(ex.getErrors(), HttpHeaders.EMPTY, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraints(ConstraintViolationException ex,
                                                               HttpServletRequest request) {
        ErrorMessages error = ex.getConstraintViolations().stream().findFirst()
                .map(ConstraintViolation::getMessageTemplate)
                .flatMap(ControllerExceptionHandler::toErrorMessage)
                .orElse(ErrorMessages.E005);
        log.warn("{}: {}", error.name(), ex.getMessage());
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.error(error.name(), error.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {}", request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.error(INTERNAL_ERROR, UNEXPECTED_MESSAGE, request.getRequestURI()));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ApiError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(field -> new ApiError(field.getField(), field.getDefaultMessage()))
                .toList();
        return validationFailed(errors, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            return handleExceptionInternal(ex, null, headers, status, request);
        }
        List<ApiError> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new ApiError(result.getMethodParameter().getParameterName(),
                                error.getDefaultMessage())))
                .toList();
        return validationFailed(errors, headers, request);
    }

    // Every other Spring MVC exception ends up here
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        String path = path(request);
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        ApiResponse<Void> response;
        if (status.is5xxServerError()) {
            log.error("Unexpected error on {}", path, ex);
            response = ApiResponse.error(INTERNAL_ERROR, UNEXPECTED_MESSAGE, path);
        } else {
            log.warn("{} on {}: {}", status.value(), path, ex.getClass().getSimpleName());
            String code = status == HttpStatus.BAD_REQUEST ? ErrorMessages.E005.name() : status.name();
            response = ApiResponse.error(code, status.getReasonPhrase(), path);
        }
        return ResponseEntity.status(status).headers(headers).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    private ResponseEntity<Object> validationFailed(List<ApiError> errors, HttpHeaders headers, WebRequest request) {
        String path = path(request);
        log.warn("Validation failed on {}: {}", path, errors);
        return ResponseEntity.badRequest().headers(headers).contentType(MediaType.APPLICATION_JSON).body(
                ApiResponse.error(ErrorMessages.E005.name(), ErrorMessages.E005.getMessage(), errors, path));
    }

    private static String path(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }

    private static Optional<ErrorMessages> toErrorMessage(String name) {
        try {
            return Optional.of(ErrorMessages.valueOf(name));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
