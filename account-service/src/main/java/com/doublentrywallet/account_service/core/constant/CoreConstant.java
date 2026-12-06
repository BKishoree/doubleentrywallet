package com.doublentrywallet.account_service.core.constant;

public enum CoreConstant {
    OTP_PREFIX("otp"), 
    OTP_LIMIT("otp_limit"),
    OTP_RATE_LIMIT("otp_rate_limit"), 
    OTP_EXPIRY("otp_expiry");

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
