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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Balance entity representing distinct balance buckets (e.g. MAIN, CASHBACK, HOLD) within a wallet.
 * Currency is inherited from parent Wallet entity.
 */
@Entity
@Table(
    name = "balances",
    schema = "dle",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_wallet_balance_type", columnNames = {"wallet_id", "balance_type"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Balance extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private Wallet wallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    /**
     * Bucket classification ('MAIN', 'CASHBACK', 'HOLD', 'RESERVE').
     */
    @Builder.Default
    @Column(name = "balance_type", nullable = false, length = 50)
    private String balanceType = "MAIN";

    /**
     * Current authoritative balance for this bucket. Precision 18, scale 4 prevents rounding loss.
     */
    @Builder.Default
    @Column(name = "current_balance", nullable = false, precision = 18, scale = 4)
    private BigDecimal currentBalance = BigDecimal.ZERO;

    @Builder.Default
    @OneToMany(mappedBy = "balance", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<BalanceLog> balanceLogs = new ArrayList<>();
}
