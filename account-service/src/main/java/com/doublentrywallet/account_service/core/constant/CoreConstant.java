package com.doublentrywallet.account_service.core.constant;

public enum CoreConstant {
    OTP_PREFIX("otp"), 
    OTP_LIMIT("otp_limit"),
    OTP_RATE_LIMIT("otp_rate_limit"), 
    OTP_EXPIRY("otp_expiry"), 
    PENDING("PENDING"), 
    CONSUMED("CONSUMED"), 
    EXPIRED("EXPIRED"), 
    MAX_ATTEMPTS_EXCEEDED("MAX_ATTEMPTS_EXCEEDED"), 
    REGISTRATION_OTP("REGISTRATION_OTP"), 
    REGISTRATION_TOKEN("REGISTRATION_TOKEN");

    private final String value;


    CoreConstant(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public String withKey(String suffix) {
        return this.value + suffix;
    }
}
