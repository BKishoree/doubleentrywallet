package com.doublentrywallet.account_service.core.exceptions;

public class TransactionalException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public TransactionalException(String message) {
        super(message);
    }
}
