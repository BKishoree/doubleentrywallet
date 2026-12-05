package com.doublentrywallet.account_service.core.model.request;

public record AccountRequest(
        String firstName,
        String lastName,
        String phoneNumber,
        String email
        ) {
}
// AccountInfoRequest accountInfoRequest
