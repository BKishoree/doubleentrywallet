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

import java.math.BigDecimal;

/**
 * BalanceLog entity providing an immutable, append-only statement audit trail
 * for every credit and debit against a balance bucket.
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
    @Column(name = "debit_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal debitAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "credit_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal creditAmount = BigDecimal.ZERO;

    @Column(name = "transaction_type", nullable = false, length = 50)
    private String transactionType;

    /**
     * Snapshot balance immediately following this debit/credit execution.
     */
    @Builder.Default
    @Column(name = "pending_balance", nullable = false, precision = 18, scale = 4)
    private BigDecimal pendingBalance = BigDecimal.ZERO;
}
