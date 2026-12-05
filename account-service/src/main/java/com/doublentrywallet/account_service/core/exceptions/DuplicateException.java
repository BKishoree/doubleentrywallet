package com.doublentrywallet.account_service.core.exceptions;

public class DuplicateException extends RuntimeException{
    private static final long serialVersionUID = 1L;

    public DuplicateException(String message) {
        super(message);
    }
}
