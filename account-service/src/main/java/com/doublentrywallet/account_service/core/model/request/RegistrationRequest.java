package com.doublentrywallet.account_service.core.model.request;

public record RegistrationRequest(
    String mpin, 
    String accountType, 
    String credentialType, 
    String verificationId, 
    String expiresInSeconds, 
    String phoneNumber) {}
