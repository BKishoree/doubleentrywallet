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
 * FundingSource entity representing tokenized external bank accounts, cards,
 * or payment wallets linked for wallet top-ups (on-ramp) and bank withdrawals (off-ramp).
 */
@Entity
@Table(name = "funding_sources", schema = "dle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class FundingSource extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    /**
     * Type of external funding instrument: 'BANK_ACCOUNT', 'CARD', 'PAYPAL'
     */
    @Column(name = "source_type", nullable = false, length = 30)
    private String sourceType;

    /**
     * Network or rail: 'ACH', 'IMPS_UPI', 'VISA', 'MASTERCARD', 'AMEX', 'PAYPAL'
     */
    @Column(name = "provider_network", nullable = false, length = 30)
    private String providerNetwork;

    /**
     * Gateway vault token (never raw card PAN/CVV or raw bank account number).
     */
    @Column(name = "provider_token", nullable = false, length = 255)
    private String providerToken;

    /**
     * Last 4 digits for UI display (e.g. '4242').
     */
    @Column(name = "masked_identifier", nullable = false, length = 10)
    private String maskedIdentifier;

    /**
     * IFSC / SWIFT / ABA routing code for bank accounts.
     */
    @Column(name = "routing_code", length = 30)
    private String routingCode;

    @Column(name = "expiry_month")
    private Short expiryMonth;

    @Column(name = "expiry_year")
    private Short expiryYear;

    @Builder.Default
    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary = false;

    @Builder.Default
    @Column(name = "verification_status", nullable = false, length = 20)
    private String verificationStatus = "PENDING";
}
