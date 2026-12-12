-- ============================================================================
-- SCRIPT: models.sql
-- SERVICE: account-service
-- DESCRIPTION: Tier-1 Production DDL schemas matching Java BaseEntity & entities.
--              Zero-redundancy state machines adhering to Stripe/Paytm/UPI standards:
--                - BaseEntity fields: id (UUID PK), is_active (BOOLEAN), created_at (TIMESTAMPTZ), modified_at (TIMESTAMPTZ)
--                - Operational State: account_status on dle.accounts_info ('ACTIVE', 'DORMANT', 'FROZEN', 'CLOSED')
--                - Wallet State: wallet_status on dle.wallets ('ACTIVE', 'LOCKED', 'SUSPENDED', 'CLOSED')
--                - Credential State: status on dle.identities ('ACTIVE', 'LOCKED', 'REVOKED')
--                - Ephemeral Nonce State: status on dle.verifications ('PENDING', 'CONSUMED', 'EXPIRED', 'MAX_ATTEMPTS_EXCEEDED')
-- ============================================================================

SET search_path TO dle, public;

-- ============================================================================
-- 1. ACCOUNTS TABLE (Customer Identity Profile)
-- Maps to Java: Account.java extends BaseEntity
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.accounts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active       BOOLEAN NOT NULL DEFAULT true,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    first_name      VARCHAR(255) NOT NULL,
    last_name       VARCHAR(255) NULL,
    phone_number    VARCHAR(15) NOT NULL UNIQUE,
    email           TEXT NULL UNIQUE
);

COMMENT ON TABLE dle.accounts IS 'Customer and merchant identity profiles registered in the wallet system.';
COMMENT ON COLUMN dle.accounts.phone_number IS 'Primary mobile routing identifier for peer-to-peer wallet transfers.';

-- ============================================================================
-- 2. ACCOUNTS_INFO TABLE (Account Controls, Limits & 30-Day Dormancy)
-- Maps to Java: AccountInfo.java extends BaseEntity (1-to-1 with accounts)
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.accounts_info (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active                   BOOLEAN NOT NULL DEFAULT true,
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at                 TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    account_id                  UUID NOT NULL UNIQUE REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    account_type                VARCHAR(50) NOT NULL DEFAULT 'INDIVIDUAL', -- 'INDIVIDUAL', 'MERCHANT', 'SYSTEM'
    account_status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',     -- 'ACTIVE', 'DORMANT', 'FROZEN', 'CLOSED'

    -- Inactivity & Dormancy Engine (Automated 30-day rule)
    last_activity_date          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    inactivity_threshold_days   INT NOT NULL DEFAULT 30,

    CONSTRAINT chk_account_status CHECK (account_status IN ('ACTIVE', 'DORMANT', 'FROZEN', 'CLOSED'))
);

COMMENT ON TABLE dle.accounts_info IS 'Account operational switches, fraud freeze flags, and 30-day inactivity evaluation.';
COMMENT ON COLUMN dle.accounts_info.account_status IS 'Single authoritative operational state. FROZEN blocks all money movement.';

-- ============================================================================
-- 3. WALLETS TABLE (The Currency Wallet Container)
-- Maps to Java: Wallet.java extends BaseEntity (1-to-M with accounts)
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.wallets (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    currency            VARCHAR(3) NOT NULL DEFAULT 'INR',
    wallet_type         VARCHAR(50) NOT NULL DEFAULT 'INDIVIDUAL', -- 'INDIVIDUAL', 'MERCHANT', 'SALARY'
    wallet_status       VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',     -- 'ACTIVE', 'LOCKED', 'SUSPENDED', 'CLOSED'
    daily_limit         BIGINT NOT NULL DEFAULT 10000000,          -- Daily transaction limit in minor units (paise)

    CONSTRAINT uq_account_currency_type UNIQUE (account_id, currency, wallet_type),
    CONSTRAINT chk_wallet_status CHECK (wallet_status IN ('ACTIVE', 'LOCKED', 'SUSPENDED', 'CLOSED')),
    CONSTRAINT chk_daily_limit_positive CHECK (daily_limit >= 0)
);

COMMENT ON TABLE dle.wallets IS 'Currency-specific wallet containers owned by customer accounts.';
COMMENT ON COLUMN dle.wallets.wallet_status IS 'Single authoritative status for the wallet. LOCKED pauses debits while allowing view.';
COMMENT ON COLUMN dle.wallets.daily_limit IS 'Maximum cumulative spending limit per day, stored in lowest denomination (paise).';

-- ============================================================================
-- 4. BALANCES TABLE (Multi-Bucket Balances per Wallet)
-- Maps to Java: Balance.java extends BaseEntity (1-to-M with wallets)
-- Segregates Cash ('MAIN'), Promotional ('CASHBACK'), and In-flight ('HOLD') balances.
-- Currency is inherited from parent wallet (avoids duplicate currency columns).
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.balances (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    wallet_id           UUID NOT NULL REFERENCES dle.wallets(id) ON DELETE RESTRICT,
    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    balance_type        VARCHAR(50) NOT NULL DEFAULT 'MAIN',       -- 'MAIN', 'CASHBACK', 'HOLD', 'RESERVE'
    current_balance     BIGINT NOT NULL DEFAULT 0,                 -- Stored in minor currency units (e.g., paise/cents)

    CONSTRAINT uq_wallet_balance_type UNIQUE (wallet_id, balance_type),
    CONSTRAINT chk_balance_non_negative CHECK (current_balance >= 0)
);

COMMENT ON TABLE dle.balances IS 'Segregated balance buckets (Main cash, Promotional rewards, Hold) per wallet.';
COMMENT ON COLUMN dle.balances.current_balance IS 'Current balance for this bucket. Hard constraint prevents overdrafts below zero.';

-- ============================================================================
-- 5. BALANCE_LOGS TABLE (Append-Only Statement & Movement History)
-- Maps to Java: BalanceLog.java extends BaseEntity (1-to-M with balances)
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.balance_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    balance_id          UUID NOT NULL REFERENCES dle.balances(id) ON DELETE RESTRICT,
    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    debit_amount        BIGINT NOT NULL DEFAULT 0,                 -- Stored in minor currency units (e.g., paise/cents)
    credit_amount       BIGINT NOT NULL DEFAULT 0,
    transaction_type    VARCHAR(50) NOT NULL,                      -- 'DEPOSIT', 'P2P_TRANSFER', 'MERCHANT_PAYMENT', 'CASHBACK'
    pending_balance     BIGINT NOT NULL DEFAULT 0,                 -- Snapshot balance immediately following execution

    CONSTRAINT chk_positive_movements CHECK (debit_amount >= 0 AND credit_amount >= 0),
    CONSTRAINT chk_has_movement CHECK (debit_amount > 0 OR credit_amount > 0)
);

COMMENT ON TABLE dle.balance_logs IS 'Append-only ledger history providing statement generation for account balances.';

-- ============================================================================
-- 6. DEVICE_INFO TABLE (Registered Devices & Single-Device Session Control)
-- Maps to Java: DeviceInfo.java extends BaseEntity (1-to-M with accounts)
-- Enforces strictly ONE active device session per account at any time.
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.device_info (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    hardware_device_id  VARCHAR(128) NOT NULL,                     -- Client/OS unique device installation ID
    device_name         VARCHAR(100) NULL,                         -- e.g., 'Pixel 8', 'iPhone 15 Pro'
    os_type             VARCHAR(30) NOT NULL DEFAULT 'ANDROID',    -- 'ANDROID', 'IOS', 'WEB'
    os_version          VARCHAR(30) NULL,
    session_status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',     -- 'ACTIVE', 'LOGGED_OUT', 'REVOKED'
    token_version       BIGINT NOT NULL DEFAULT 1,                 -- Incremented on logout/revocation (paired with Redis)
    last_active_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    logged_out_at       TIMESTAMPTZ NULL,

    CONSTRAINT uq_account_hardware_device UNIQUE (account_id, hardware_device_id),
    CONSTRAINT chk_device_session_status CHECK (session_status IN ('ACTIVE', 'LOGGED_OUT', 'REVOKED'))
);

COMMENT ON TABLE dle.device_info IS 'Physical device registry and single-device active session state.';

-- Single-Device Policy: strictly ONE active device session per account at a time
CREATE UNIQUE INDEX IF NOT EXISTS uq_account_single_active_device
ON dle.device_info (account_id)
WHERE session_status = 'ACTIVE';

-- ============================================================================
-- 7. IDENTITIES TABLE (Unified MPIN & Hardware Biometric Public Key Registry)
-- Maps to Java: AccountIdentity.java extends BaseEntity
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.identities (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    credential_type     VARCHAR(50) NOT NULL,                      -- 'MPIN', 'BIOMETRIC_FINGERPRINT', 'BIOMETRIC_FACE', 'DEVICE_KEY'
    device_id           UUID NULL REFERENCES dle.device_info(id) ON DELETE RESTRICT, -- NULL for MPIN (account-wide); Required for Biometrics
    
    -- Cryptographic Secret / Public Key:
    -- For MPIN: Salted hash (BCrypt / Argon2id) of 4-6 digit PIN
    -- For Biometric: Hardware-backed ECDSA/RSA Public Key (no boolean toggle; ACTIVE row = enabled)
    credential_hash     VARCHAR(512) NOT NULL,
    
    -- Retry & Brute-Force Lockout Defense:
    failed_attempts     INT NOT NULL DEFAULT 0,
    max_retries         INT NOT NULL DEFAULT 3,
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',     -- 'ACTIVE', 'LOCKED', 'REVOKED'
    locked_until        TIMESTAMPTZ NULL,                          -- Set when failed_attempts >= max_retries
    last_verified_at    TIMESTAMPTZ NULL,

    CONSTRAINT chk_identity_status CHECK (status IN ('ACTIVE', 'LOCKED', 'REVOKED'))
);

COMMENT ON TABLE dle.identities IS 'Unified authentication credential registry supporting account MPINs and device-bound biometric public keys.';
COMMENT ON COLUMN dle.identities.failed_attempts IS 'Atomic counter for consecutive failed MPIN/biometric attempts; triggers lock on max_retries.';

-- Invariants:
-- 1. An account can have only ONE active MPIN (device_id IS NULL)
CREATE UNIQUE INDEX IF NOT EXISTS uq_account_mpin 
ON dle.identities (account_id, credential_type) 
WHERE device_id IS NULL;

-- 2. An account can have only ONE biometric credential per device
CREATE UNIQUE INDEX IF NOT EXISTS uq_account_device_cred 
ON dle.identities (account_id, credential_type, device_id) 
WHERE device_id IS NOT NULL;

-- Fast index for auth verification queries
CREATE INDEX IF NOT EXISTS idx_identities_auth 
ON dle.identities (account_id, credential_type, status);

-- ============================================================================
-- 8. VERIFICATIONS TABLE (OTP, Step-Up Challenges & One-Time Nonces)
-- Maps to Java: VerificationToken.java extends BaseEntity
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.verifications (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    account_id          UUID NULL REFERENCES dle.accounts(id) ON DELETE CASCADE,
    device_id           UUID NULL REFERENCES dle.device_info(id) ON DELETE SET NULL, -- Originating device for biometric/session unlock
    target_identifier   VARCHAR(100) NOT NULL,                     -- Phone number or Email receiving the OTP
    verification_hash   VARCHAR(255) NOT NULL,                     -- Hashed OTP code or single-use server challenge nonce
    auth_action         VARCHAR(50) NOT NULL,                      -- 'REGISTRATION_OTP', 'LOGIN_OTP', 'MPIN_RESET', 'SCREEN_UNLOCK', 'BIOMETRIC_ENROLL'
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',    -- 'PENDING', 'CONSUMED', 'EXPIRED', 'MAX_ATTEMPTS_EXCEEDED'
    
    attempts_count      INT NOT NULL DEFAULT 0,
    max_attempts        INT NOT NULL DEFAULT 3,
    
    expires_at          TIMESTAMPTZ NOT NULL,                      -- Ephemeral TTL (e.g. NOW() + INTERVAL '5 minutes')
    consumed_at         TIMESTAMPTZ NULL,                          -- Anti-replay: recorded immediately upon successful verification

    CONSTRAINT chk_verification_status CHECK (status IN ('PENDING', 'CONSUMED', 'EXPIRED', 'MAX_ATTEMPTS_EXCEEDED'))
);

COMMENT ON TABLE dle.verifications IS 'Time-limited OTP verification tokens and single-use biometric challenge nonces with brute-force tracking.';

-- ============================================================================
-- INDEXES FOR PRODUCTION QUERY PERFORMANCE
-- ============================================================================

-- Fast wallet lookups by user account
CREATE INDEX IF NOT EXISTS idx_wallets_account_id ON dle.wallets (account_id);

-- Fast balance lookup during transfer row locking: SELECT ... FOR UPDATE
CREATE INDEX IF NOT EXISTS idx_balances_wallet_type ON dle.balances (wallet_id, balance_type);

-- Statement generation: SELECT * FROM balance_logs WHERE balance_id = ? ORDER BY created_at DESC
CREATE INDEX IF NOT EXISTS idx_balance_logs_balance_created ON dle.balance_logs (balance_id, created_at DESC);

-- Dormancy batch job: SELECT * FROM accounts_info WHERE account_status = 'ACTIVE' AND last_activity_date < ?
CREATE INDEX IF NOT EXISTS idx_accounts_info_status_dormancy ON dle.accounts_info (account_status, last_activity_date);

-- Fast lookups for OTP challenges
CREATE INDEX IF NOT EXISTS idx_verifications_lookup ON dle.verifications (target_identifier, auth_action, status, expires_at);
CREATE INDEX IF NOT EXISTS idx_verifications_hash ON dle.verifications (verification_hash, status);

-- ============================================================================
-- 8. FUNDING_SOURCES TABLE (Linked Bank Accounts & Cards for Top-Up / Payout)
-- Maps to Java: FundingSource.java extends BaseEntity (1-to-M with accounts)
-- Used strictly at the edge (On-Ramp deposits & Off-Ramp bank withdrawals).
-- Internal P2P transfers settle directly between dle.balances via phone_number.
-- ============================================================================
CREATE TABLE IF NOT EXISTS dle.funding_sources (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    source_type         VARCHAR(30) NOT NULL,                      -- 'BANK_ACCOUNT', 'CARD', 'PAYPAL'
    provider_network    VARCHAR(30) NOT NULL,                      -- 'ACH', 'IMPS_UPI', 'VISA', 'MASTERCARD', 'AMEX', 'PAYPAL'

    -- PCI-DSS & PII Safe Tokenization (never store raw PAN/CVV or raw bank account numbers)
    provider_token      VARCHAR(255) NOT NULL,                     -- Gateway vault token (e.g., Stripe pm_xxx / Razorpay token)
    masked_identifier   VARCHAR(10) NOT NULL,                      -- Last 4 digits e.g. '4242' or '8891'
    routing_code        VARCHAR(30) NULL,                          -- IFSC / SWIFT / ABA routing (for BANK_ACCOUNT)
    expiry_month        SMALLINT NULL,                             -- For CARD
    expiry_year         SMALLINT NULL,                             -- For CARD

    is_primary          BOOLEAN NOT NULL DEFAULT false,            -- Default bank/source for withdrawals
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',    -- 'PENDING', 'VERIFIED', 'FAILED'

    CONSTRAINT chk_source_type CHECK (source_type IN ('BANK_ACCOUNT', 'CARD', 'PAYPAL')),
    CONSTRAINT chk_funding_verif CHECK (verification_status IN ('PENDING', 'VERIFIED', 'FAILED'))
);

COMMENT ON TABLE dle.funding_sources IS 'Tokenized external bank accounts and cards linked for wallet top-ups and bank withdrawals.';

-- At most ONE active primary funding source per account
CREATE UNIQUE INDEX IF NOT EXISTS uq_account_primary_funding
ON dle.funding_sources (account_id)
WHERE is_primary = true AND is_active = true;

CREATE INDEX IF NOT EXISTS idx_funding_sources_account
ON dle.funding_sources (account_id, source_type, verification_status);


CREATE TABLE IF NOT EXISTS dle.idempotency (
    id UUID PRIMARY KEY gen_random_uuid(), 
    is_active BOOLEAN NOT NULL DEFAULT true, 
    created_at TIMESTAMPZ NOT NULL DEFAULT NOW(), 
    modified_at TIMESTAMPZ NOT NULL DEFAULT NOT(), 

    idem_key TEXT NOT NULL, 
    idem_hash TEXT NOT NULL, 
    phone_number TEXT NOT NULL, 
    idem_status TEXT NOT NULL DEFAULT 'PROCESS' --PROCESS, COMPLETED , 

    CONSTRAINT idem_key_constraint_ky CHECK(idem_key, phone_number)
);
COMMENT ON TABLE dle.idempotency IS 'Retrieiving existing idempotency keys to avoide duplicate'

CREATE INDEX IF NOT EXISTS idem_lookup ON dle.idempotency(phone_number, idem_key);