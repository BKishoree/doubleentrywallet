package com.doublentrywallet.account_service.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * Account operational parameters, dormancy thresholds, and security controls.
 */
@Entity
@Table(name = "accounts_info", schema = "dle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class AccountInfo extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private Account account;

    @Builder.Default
    @Column(name = "account_type", nullable = false, length = 50)
    private String accountType = "Individual";

    /**
     * Single authoritative operational state ('ACTIVE', 'DORMANT', 'FROZEN', 'CLOSED').
     * 'FROZEN' blocks all outgoing and incoming transactions.
     */
    @Builder.Default
    @Column(name = "account_status", nullable = false, length = 20)
    private String accountStatus = "ACTIVE";

    /**
     * Tracks the last time a transaction occurred on the account.
     * Evaluated against inactivityThresholdDays (30 days) to transition accountStatus to 'DORMANT'.
     */
    @Builder.Default
    @Column(name = "last_activity_date", nullable = false)
    private Instant lastActivityDate = Instant.now();

    @Builder.Default
    @Column(name = "inactivity_threshold_days", nullable = false)
    private Integer inactivityThresholdDays = 30;
}
