package com.doublentrywallet.account_service.core.entity;

import java.time.Instant;
import java.util.UUID;

import com.doublentrywallet.account_service.core.constant.CredentialTypeConstant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/**
 * AccountIdentity entity representing the unified authentication credential registry.
 * Supports account-wide MPIN (salted hash) and device-bound biometric public keys
 * with atomic retry and brute-force lockout tracking.
 */
@Entity
@Table(name = "identities", schema = "dle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class AccountIdentity extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(name = "account_id", insertable = false, updatable = false)
    private UUID accountId;

    /**
     * Type of credential: 'MPIN', 'BIOMETRIC_FINGERPRINT', 'BIOMETRIC_FACE', 'DEVICE_KEY'
     */
    @Column(name = "credential_type", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private CredentialTypeConstant credentialType = CredentialTypeConstant.MPIN;

    /**
     * Associated device record. NULL for account-wide MPIN;
     * Required for hardware-bound biometric public keys.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id")
    private DeviceInfo device;

    /**
     * Cryptographic secret / public key.
     * For MPIN: Salted hash (BCrypt/Argon2id).
     * For Biometrics: Hardware-backed ECDSA/RSA public key.
     */
    @Column(name = "credential_hash", nullable = false, length = 512)
    private String credentialHash;

    /**
     * Atomic counter for consecutive failed attempts.
     */
    @Builder.Default
    @Column(name = "failed_attempts", nullable = false)
    private Integer failedAttempts = 0;

    /**
     * Maximum allowed consecutive failed attempts before credential is locked.
     */
    @Builder.Default
    @Column(name = "max_retries", nullable = false)
    private Integer maxRetries = 3;

    /**
     * Credential status: 'ACTIVE', 'LOCKED', 'REVOKED'
     */
    @Builder.Default
    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    /**
     * Lockout expiration timestamp. Set when failedAttempts >= maxRetries.
     */
    @Column(name = "locked_until")
    private Instant lockedUntil;

    /**
     * Timestamp of last successful authentication using this credential.
     */
    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt;
}
