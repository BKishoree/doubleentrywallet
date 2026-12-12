package com.doublentrywallet.account_service.core.helper;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AuthOtpHelper {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private final SecureRandom random = new SecureRandom();
    private final byte[] secretKey;
    private final long ttlSeconds;
    private final boolean sandboxEnabled;
    private final String sandboxCode;

    public AuthOtpHelper(
            @Value("${otp.hmac-secret}") String secretKey,
            @Value("${otp.ttl-seconds:300}") long ttlSeconds, 
            @Value("${otp.sandbox-enabled:false}") boolean sandboxEnabled, 
            @Value("${otp.sandbox-code:123456}") String sandboxCode) {
        this.secretKey = secretKey.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = ttlSeconds;
        this.sandboxEnabled = sandboxEnabled;
        this.sandboxCode = sandboxCode;
    }

    public record OtpData(String otp, String hash, long expirationTime) {
    }

    public OtpData generateOtpKey(String item, String authAction) {
        String otp = sandboxEnabled ? sandboxCode : 
                                    String.format("%06d", random.nextInt(1_000_000));
        long expiresAt = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();
        String hash = computeHmac(item, authAction, otp, expiresAt);
        return new OtpData(otp, hash, expiresAt);
    }

    /**
     * Constant-time HMAC-SHA256 verification bound to identifier, action, and expiration timestamp.
     */
    public Boolean verifyOtp(String item, String authAction, String otp, long expiresAt, String expectedHash) {
        if (otp == null || expectedHash == null) {
            return false;
        }
        String actualHash = computeHmac(item, authAction, otp, expiresAt);
        return MessageDigest.isEqual(
                actualHash.getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8));
    }

    private String computeHmac(String item, String authAction, String otp, long expiresAt) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretKey, HMAC_ALGORITHM));

            String payload = item + ":" + authAction + ":" + otp + ":" + expiresAt;
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", ex);
        }
    }
}
