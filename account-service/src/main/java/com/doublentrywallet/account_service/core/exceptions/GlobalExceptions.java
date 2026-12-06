package com.doublentrywallet.account_service.core.exceptions;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.doublentrywallet.account_service.core.helper.ExceptionHelper;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;

@RestControllerAdvice
public class GlobalExceptions {

    private final ExceptionHelper exceptionHelper;

    @Autowired
    public GlobalExceptions(ExceptionHelper exceptionHelper) {
        this.exceptionHelper = exceptionHelper;
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ResponseStatus<List<String>>> handleValidationException(ValidationException ex) {
        ResponseStatus<List<String>> response = exceptionHelper.multipleErrorResponses(
                HttpStatus.BAD_REQUEST.toString(),
                HttpStatus.BAD_REQUEST.value(),
                "Validation failed",
                ex.getErrors());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(DuplicateException.class)
    public ResponseEntity<ResponseStatus<String>> handleDuplicateException(DuplicateException ex) {
        ResponseStatus<String> response = exceptionHelper.errorResponseStructure(
                HttpStatus.CONFLICT.toString(),
                HttpStatus.CONFLICT.value(),
                ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ResponseStatus<String>> handleRateLimitExceededException(RateLimitExceededException ex) {
        ResponseStatus<String> response = exceptionHelper.errorResponseStructure(
                HttpStatus.TOO_MANY_REQUESTS.toString(),
                HttpStatus.TOO_MANY_REQUESTS.value(),
                ex.getMessage());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
    }
}
