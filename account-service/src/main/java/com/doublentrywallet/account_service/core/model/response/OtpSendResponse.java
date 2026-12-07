package com.doublentrywallet.account_service.core.model.response;

import java.util.UUID;

/**
 * Safe response payload returned after dispatching an OTP.
 * Never exposes the raw OTP or HMAC hash to the client.
 */
public record OtpSendResponse(
        UUID verificationId,
        String targetIdentifier,
        String authAction,
        long expiresAtEpochSeconds,
        int maxAttempts) {
}
