package com.doublentrywallet.account_service.core.helper;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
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

    public AuthOtpHelper(
            @Value("${otp.hmac-secret}") String secretKey,
            @Value("${otp.ttl-seconds:500}") long ttlSeconds) {
        this.secretKey = secretKey.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = ttlSeconds;
    }

    public record OtpData(String otp, String hash, long expirationTime) {
    }

    public OtpData generateOtpKey(String item) {
        // Generate a random otp key based on the item
        String otp = String.format("%06d", random.nextInt(1_000_000));
        long expiresAt = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();

        // Hash the raw otp
        String hash = computeHmac(item, otp, expiresAt);

        return new OtpData(otp, hash, expiresAt);
    }

    private String computeHmac(String item, String otp, long expiresAt) {
        try {
            // Hashing the surface and enabling hmac algorithm to hash the otp
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretKey, HMAC_ALGORITHM));

            String payload = item + ":" + otp + ":" + expiresAt;
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new RuntimeException("Failed to compute HMAC-SHA256 signature: " + ex.getMessage());
        }
    }

}
