package com.doublentrywallet.account_service.core.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
@Setter
public class ResponseStatus<T> {
    private String status;
    private int statusCode;
    private String message;
    private T data;
    // other fields in future


}
