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

/**
 * BalanceLog entity providing an immutable, append-only statement audit trail
 * for every credit and debit against a balance bucket (in minor currency units).
 */
@Entity
@Table(name = "balance_logs", schema = "dle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class BalanceLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "balance_id", nullable = false)
    private Balance balance;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Builder.Default
    @Column(name = "debit_amount", nullable = false)
    private Long debitAmount = 0L;

    @Builder.Default
    @Column(name = "credit_amount", nullable = false)
    private Long creditAmount = 0L;

    @Column(name = "transaction_type", nullable = false, length = 50)
    private String transactionType;

    /**
     * Snapshot balance immediately following this debit/credit execution (minor units).
     */
    @Builder.Default
    @Column(name = "pending_balance", nullable = false)
    private Long pendingBalance = 0L;
}
