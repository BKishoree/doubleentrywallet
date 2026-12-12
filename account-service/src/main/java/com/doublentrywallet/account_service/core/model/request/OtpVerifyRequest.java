package com.doublentrywallet.account_service.core.model.request;

import java.util.UUID;

public record OtpVerifyRequest(UUID verificationId, 
    String phoneNumber, 
    String authAction, 
    String hardwareDeviveId, 
    String otp) { }
