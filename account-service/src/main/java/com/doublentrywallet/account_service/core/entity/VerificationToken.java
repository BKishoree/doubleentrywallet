package com.doublentrywallet.account_service.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * VerificationToken entity managing time-limited OTPs, single-use biometric nonces,
 * and step-up authentication challenges with anti-replay guarantees.
 */
@Entity
@Table(name = "verifications", schema = "dle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class VerificationToken extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private Account account;

    /**
     * Bound device record for screen-unlock, biometric enrollment, or login challenges.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id")
    private DeviceInfo device;

    /**
     * Target mobile phone number or email address receiving the OTP.
     */
    @Column(name = "target_identifier", nullable = false, length = 100)
    private String targetIdentifier;

    /**
     * Secure hashed OTP or random single-use server challenge nonce.
     */
    @Column(name = "verification_hash", nullable = false, length = 255)
    private String verificationHash;

    /**
     * Purpose of verification: 'REGISTRATION_OTP', 'LOGIN_OTP', 'MPIN_RESET', 'SCREEN_UNLOCK', 'BIOMETRIC_ENROLL'
     */
    @Builder.Default
    @Column(name = "auth_action", nullable = false, length = 50)
    private String authAction = "LOGIN_OTP";

    /**
     * Lifecycle status: 'PENDING', 'CONSUMED', 'EXPIRED', 'MAX_ATTEMPTS_EXCEEDED'
     */
    @Builder.Default
    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING";

    @Builder.Default
    @Column(name = "attempts_count", nullable = false)
    private Integer attemptsCount = 0;

    @Builder.Default
    @Column(name = "max_attempts", nullable = false)
    private Integer maxAttempts = 3;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    /**
     * Timestamp when the token/nonce was verified and consumed (Anti-Replay protection).
     */
    @Column(name = "consumed_at")
    private Instant consumedAt;
}
