package com.doublentrywallet.account_service.core.model.request;

public record RegistrationRequest(Integer mpin, String accountType, String credentialType) {}
