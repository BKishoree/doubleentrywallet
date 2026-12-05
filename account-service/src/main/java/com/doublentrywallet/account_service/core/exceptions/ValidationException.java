package com.doublentrywallet.account_service.core.exceptions;

import java.util.Collections;
import java.util.List;

/**
 * Runtime exception representing one or more accumulated domain/input validation failures.
 */
public class ValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final List<String> errors;

    public ValidationException(String message) {
        super(message);
        this.errors = (message == null || message.isBlank())
                ? Collections.emptyList()
                : List.of(message);
    }

    public ValidationException(List<String> errors) {
        super(errors == null || errors.isEmpty() ? "Validation failed" : String.join("; ", errors));
        this.errors = (errors == null) ? Collections.emptyList() : List.copyOf(errors);
    }

    public ValidationException(String message, List<String> errors) {
        super(message);
        this.errors = (errors == null) ? Collections.emptyList() : List.copyOf(errors);
    }

    public List<String> getErrors() {
        return errors;
    }

    public String getValue() {
        return getMessage();
    }

    /**
     * Throws a single ValidationException containing all accumulated errors if the list is non-empty.
     */
    public static void throwIfNotEmpty(List<String> errors) {
        if (errors != null && !errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}
