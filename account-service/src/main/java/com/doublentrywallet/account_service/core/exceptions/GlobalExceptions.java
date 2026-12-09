package com.doublentrywallet.account_service.core.exceptions;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.doublentrywallet.account_service.core.helper.ExceptionHelper;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;

import lombok.extern.slf4j.Slf4j;

@RestControllerAdvice
@Slf4j
public class GlobalExceptions {

    private final ExceptionHelper exceptionHelper;

    public GlobalExceptions(ExceptionHelper exceptionHelper) {
        this.exceptionHelper = exceptionHelper;
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ResponseStatus<List<String>>> handleValidationException(ValidationException ex) {
        ResponseStatus<List<String>> response = exceptionHelper.multipleErrorResponses(
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                HttpStatus.BAD_REQUEST.value(),
                "Validation failed",
                ex.getErrors());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(DuplicateException.class)
    public ResponseEntity<ResponseStatus<String>> handleDuplicateException(DuplicateException ex) {
        ResponseStatus<String> response = exceptionHelper.errorResponseStructure(
                HttpStatus.CONFLICT.getReasonPhrase(),
                HttpStatus.CONFLICT.value(),
                ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ResponseStatus<String>> handleRateLimitExceededException(RateLimitExceededException ex) {
        ResponseStatus<String> response = exceptionHelper.errorResponseStructure(
                HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                HttpStatus.TOO_MANY_REQUESTS.value(),
                ex.getMessage());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
    }

    @ExceptionHandler(InvalidOtpException.class)
    public ResponseEntity<ResponseStatus<String>> handleInvalidOtpException(InvalidOtpException ex) {
        ResponseStatus<String> response = exceptionHelper.errorResponseStructure(
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                HttpStatus.BAD_REQUEST.value(),
                ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseStatus<String>> handleUnhandledException(Exception ex) {
        log.error("Unhandled exception occurred", ex);
        ResponseStatus<String> response = exceptionHelper.errorResponseStructure(
                HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "An unexpected error occurred. Please try again later.");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
