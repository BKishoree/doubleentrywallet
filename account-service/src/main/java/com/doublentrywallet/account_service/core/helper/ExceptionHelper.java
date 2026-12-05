package com.doublentrywallet.account_service.core.helper;

import java.util.Collections;
import java.util.List;

import com.doublentrywallet.account_service.core.model.response.ResponseStatus;

public class ExceptionHelper {

    public ExceptionHelper() {
    }

    public <T> ResponseStatus<T> errorResponseStructure(
            String status,
            String statusCode,
            String message) {
        return ResponseStatus.<T>builder()
                .status(status)
                .statusCode(statusCode)
                .message(message)
                .build();
    }

    public ResponseStatus<List<String>> multipleErrorResponses(
            String status,
            String statusCode,
            String message,
            List<String> errors) {
        List<String> safeErrors = (errors == null) ? Collections.emptyList() : List.copyOf(errors);
        return ResponseStatus.<List<String>>builder()
                .status(status)
                .statusCode(statusCode)
                .message(message)
                .data(safeErrors)
                .build();
    }
}
