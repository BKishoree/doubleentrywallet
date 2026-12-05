package com.doublentrywallet.account_service.core.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ResponseStatus<T> {
    private String status;
    private String statusCode;
    private String message;
    private T data;
    // other fields in future


}
