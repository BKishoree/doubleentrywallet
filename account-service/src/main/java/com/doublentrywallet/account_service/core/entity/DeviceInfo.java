package com.doublentrywallet.account_service.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * DeviceInfo entity tracking registered physical devices and enforcing
 * single-device active session state per account.
 */
@Entity
@Table(
    name = "device_info",
    schema = "dle",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_account_hardware_device", columnNames = {"account_id", "hardware_device_id"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class DeviceInfo extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(name = "hardware_device_id", nullable = false, length = 128)
    private String hardwareDeviceId;

    @Column(name = "device_name", length = 100)
    private String deviceName;

    @Builder.Default
    @Column(name = "os_type", nullable = false, length = 30)
    private String osType = "ANDROID";

    @Column(name = "os_version", length = 30)
    private String osVersion;

    /**
     * Single-device session state: 'ACTIVE', 'LOGGED_OUT', 'REVOKED'
     */
    @Builder.Default
    @Column(name = "session_status", nullable = false, length = 20)
    private String sessionStatus = "ACTIVE";

    /**
     * Monotonic token version incremented on logout/revocation for instant JWT invalidation via Redis.
     */
    @Builder.Default
    @Column(name = "token_version", nullable = false)
    private Long tokenVersion = 1L;

    @Builder.Default
    @Column(name = "last_active_at", nullable = false)
    private Instant lastActiveAt = Instant.now();

    @Column(name = "logged_out_at")
    private Instant loggedOutAt;
}
