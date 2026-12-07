package com.doublentrywallet.account_service.core.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Wallet entity representing currency-specific wallet containers for an account.
 */
@Entity
@Table(
    name = "wallets",
    schema = "dle",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_account_currency_type", columnNames = {"account_id", "currency", "wallet_type"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Wallet extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Builder.Default
    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "INR";

    @Builder.Default
    @Column(name = "wallet_type", nullable = false, length = 50)
    private String walletType = "INDIVIDUAL";

    /**
     * Authoritative wallet status ('ACTIVE', 'LOCKED', 'SUSPENDED', 'CLOSED').
     */
    @Builder.Default
    @Column(name = "wallet_status", nullable = false, length = 50)
    private String walletStatus = "ACTIVE";

    /**
     * Daily spending limit in minor units (e.g. paise / cents).
     */
    @Builder.Default
    @Column(name = "daily_limit", nullable = false)
    private Long dailyLimit = 10000000L;

    @Builder.Default
    @OneToMany(mappedBy = "wallet", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    private List<Balance> balances = new ArrayList<>();
}
