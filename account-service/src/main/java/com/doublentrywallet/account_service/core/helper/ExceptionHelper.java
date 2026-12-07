package com.doublentrywallet.account_service.core.helper;

import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Component;

import com.doublentrywallet.account_service.core.model.response.ResponseStatus;

@Component
public class ExceptionHelper {

    public ExceptionHelper() {
    }

    public <T> ResponseStatus<T> errorResponseStructure(
            String status,
            int statusCode,
            String message) {
        return ResponseStatus.<T>builder()
                .status(status)
                .statusCode(statusCode)
                .message(message)
                .build();
    }

    public ResponseStatus<List<String>> multipleErrorResponses(
            String status,
            int statusCode,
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
