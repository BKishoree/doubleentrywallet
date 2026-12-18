package com.doublentrywallet.account_service.core.model.response;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResponseStatus<T> {
    private String status;
    private int statusCode;
    private String message;
    private T data;
    private Map<String,Object> meta;
    // other fields in future


}
