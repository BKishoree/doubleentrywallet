# Account Service: System Design, Data Models & Architecture Playbook

**Microservice:** `account-service`  
**Location:** `account-service/.sql-queries/models/`  
**Database:** `accounts_db` (PostgreSQL)  
**Schema:** `dle` (Double Ledger Entry)  

---

## 1. Project Context & The 4 Non-Negotiable Financial Invariants

Unlike social media, messaging, or catalog systems, a **financial wallet and ledger cannot operate on eventual consistency or best-effort delivery**. Every architectural decision flows from 4 mathematical invariants:

1. **The Zero-Sum Rule:** Money cannot appear from nothing or vanish. Every transfer must balance across double-entry ledger legs:
   $$\sum \text{debits} + \sum \text{credits} = 0$$
2. **Exactly-Once Execution (True Idempotency):** Network timeouts and client retries must move money **exactly once**. Duplicate requests must return the saved response without re-executing.
3. **No Overdrafts ($balance \ge 0$):** Account balances can never drop below zero, enforced at both application and database engine levels (`CHECK (balance >= 0)`).
4. **Consistency Over Availability (Strict CP Model):** Under network partitions or failover, the system **refuses writes rather than risk dirty balances or duplicate money movement**.

---

## 2. Capacity Estimation & Bottleneck Analysis (The Math)

* **Daily Volume:** $10,000,000$ transfers/day
* **Average Write Throughput:** $\frac{10,000,000}{86,400\text{ sec}} \approx 115\text{ writes/sec}$
* **Peak Write Throughput:** $5\times \text{ to } 10\times \text{ average} \approx \mathbf{1,000\text{ writes/sec}}$
* **Ledger Entries Generated:** $2\text{ rows/transfer} = \mathbf{2,000\text{ ledger rows/sec peak}}$
* **Read-to-Write Ratio:** $10 : 1 \rightarrow \mathbf{10,000\text{ balance reads/sec peak}}$
* **Daily Storage Growth:** $10\text{M transfers} \times 2\text{ entries} \times 100\text{ bytes} \approx \mathbf{2\text{ GB/day}} \approx \mathbf{730\text{ GB/year}}$

### Key System Design Deduction:
1. **Can 1 PostgreSQL Primary Handle 1,000 Write TPS?**
   * **Yes.** A single tuned PostgreSQL primary on NVMe easily sustains $1,000 - 3,000$ ACID TPS.
   * **Sharding on Day 1 is an anti-pattern:** Distributed sharding turns inter-wallet transfers into distributed 2-Phase Commit / Sagas, multiplying failure modes.
2. **The Real Scaling Challenge: 10,000 Reads/sec Peak:**
   * Solved by **Read/Write Segregation**:
     * Fast balance display $\rightarrow$ **Redis Cache** (absorbs ~10k reads/sec, Cache-Aside pattern).
     * Statements & history $\rightarrow$ **PostgreSQL Read Replica** (WAL streaming replication).
     * Authoritative transfer writes $\rightarrow$ **PostgreSQL Primary only**.

---

## 3. Direct Review of Your Queries & System Design Insights

### Table 1: `accounts` (Customer Identity & Profile)
* **What you wrote:** `account_id`, `first_name`, `last_name`, `phone_number`, `email`.
* **Real Product Insight (Paytm / Revolut / Stripe):**
  * In fintech, this represents the **User Profile**. A customer registers with a mobile number (`phone_number`), which serves as the primary routing key for P2P wallet transfers.
  * A single user can hold multiple wallets (e.g. INR wallet, USD travel card, merchant escrow).
* **What was fixed/added:**
  * Replaced `account_id` with standardized **`id`** to inherit from `BaseEntity`.
  * Added **`is_active`**, **`created_at`**, and **`modified_at`**.
  * Added **`kyc_status`**: Under RBI/FinCEN regulations, unverified wallets are capped at ₹10,000, while full-KYC accounts allow up to ₹2,00,000.

---

### Table 2: `accounts_info` & Resolving Your "Cold Limit" Comment
* **What you wrote & your comment:**
  > *"cold limit is a threshold limit from modified_date of balance table upto a month or 30 days. If the balance is not modified for a month or 30 days, then the account will be considered as inactive and the cold limit will be set to 'Inactive' else it will be set to 'Active'"*
* **The System Design Problem in Your Initial Draft:**
  * `cold_limit STRING`: PostgreSQL has **no `STRING` type** (throws a syntax error).
  * Missing foreign key linking to `accounts`.
  * Missing tracking date to evaluate the 30-day inactivity window.
* **The Real Product Solution:**
  * Added `account_id UUID NOT NULL UNIQUE REFERENCES dle.accounts(id)` to enforce the 1-to-1 relationship.
  * Changed `cold_limit` to `VARCHAR(20) DEFAULT 'Active'`.
  * Added **`last_activity_date TIMESTAMPTZ`** and **`inactivity_threshold_days INT DEFAULT 30`**.
  * Now an automated cron job evaluates dormancy in a single indexed query:
    ```sql
    UPDATE dle.accounts_info
    SET cold_limit = 'Inactive'
    WHERE cold_limit = 'Active' 
      AND last_activity_date < NOW() - (inactivity_threshold_days || ' days')::INTERVAL;
    ```

---

### Table 3: `wallets` (The Currency Container & Limits)
* **What you wrote:** `wallet_id`, `currenncy`, `is_activated`, `wallet_type`, `wallet_status`, `status_lock`, `wallet_balance`, `daily_limit`.
* **What was fixed:**
  * Removed duplicate `PRIMARY KEY` clause on `currency`.
  * Fixed typo `currenncy` $\rightarrow$ `currency`.
  * Fixed malformed foreign key syntax `UUID REFERENCES FOREIGN KEY (...)`.
* **Real Product Insight:**
  * One account can hold wallets across different currencies $\rightarrow$ Enforced by `UNIQUE (account_id, currency)`.
  * **`daily_limit` (e.g. 100,000 INR = 10,000,000 paise):** Prevents account drainage if compromised.
  * **`status_lock`:** Security kill-switch allowing risk engines to freeze outgoing transfers instantly.

---

### Table 4: `balances` (Why Wallets AND Balances is a Tier-1 Real-World Pattern)
* **What you wrote:** You created both `wallets` and `balances` with `balance_type`.
* **Real Product Insight (Paytm / Uber Cash / Amazon Pay):**
  * A real wallet does **not** have only one balance. It holds **multiple segregated balance buckets**:
    1. **`MAIN`**: Deposited cash from a bank. **Withdrawable**.
    2. **`CASHBACK` / `PROMO`**: Platform rewards. **Non-withdrawable** (spend-only).
    3. **`HOLD`**: Pre-authorized reserves during pending transfers.
* **What was fixed:**
  * Linked to `wallets(id)` and `accounts(id)`.
  * Enforced: `UNIQUE (wallet_id, balance_type)`.
  * **Precision Fix:** Changed `DECIMAL(10, 4)` to `NUMERIC(18, 4)`. $10 - 4 = 6$ digits before decimal caps balances at ₹9.99 Lakhs; `NUMERIC(18, 4)` supports multi-crore accounts without overflow.
  * Enforced: `CHECK (current_balance >= 0)` (hard zero-overdraft guarantee).

---

### Table 5: `balance_logs` (Append-Only Statement Audit Trail)
* **What was fixed:** Removed trailing comma after `balance_id ... CASCADE,` and fixed `PRIMARY_KEY`.
* **Real Product Insight:**
  * Every credit or debit records an append-only receipt:
    * `debit_amount`, `credit_amount`
    * `pending_balance`: Snapshot balance **immediately after** the transfer committed.
    * `transaction_type`: `DEPOSIT`, `P2P_TRANSFER`, `MERCHANT_PAYMENT`, `CASHBACK`.
  * Powers user statement pagination:
    ```sql
    SELECT * FROM dle.balance_logs 
    WHERE balance_id = :id 
    ORDER BY created_at DESC LIMIT 50;
    ```

---

## 4. Master Summary: What Was Removed, Added, Changed & Missed

| Table | What Was Removed | What Was Added | Why (System Design Reason) |
| :--- | :--- | :--- | :--- |
| **`accounts`** | Syntax bugs (`PRIMARY_KEY`, missing commas). | Standardized `id`, `is_active`, `modified_at`, `kyc_status`. | Customer profile; KYC level dictates wallet transaction limits. |
| **`accounts_info`** | Invalid `STRING` type. | Standardized `id`, `is_active`, `modified_at`, `account_id` FK, `last_activity_date`, `inactivity_threshold_days`. | Automates your 30-day inactivity threshold with clean date math. |
| **`wallets`** | Duplicate PK on `currency`, typo `currenncy`, malformed FK syntax. | Standardized `id`, `is_active`, `modified_at`, `UNIQUE (account_id, currency)`, check constraints. | Clean 1-to-M relationship for multi-currency wallets. |
| **`balances`** | Low `DECIMAL(10,4)` precision, syntax bugs. | Standardized `id`, `is_active`, `modified_at`, `NUMERIC(18,4)`, `UNIQUE (wallet_id, balance_type)`. | Supports **balance buckets** (`MAIN` vs `CASHBACK`) without arithmetic overflow. |
| **`balance_logs`** | Trailing comma, syntax bugs. | Standardized `id`, `is_active`, `modified_at`, index `idx_balance_logs_balance_created`. | Append-only statement history for regulatory audits. |

---

## 5. Entity Relationship Diagram (ERD) & BaseEntity Integration

All entities inherit the four core audit attributes from `BaseEntity`:
* **`id UUID PRIMARY KEY`**
* **`is_active BOOLEAN DEFAULT true`**
* **`created_at TIMESTAMPTZ DEFAULT NOW()`**
* **`modified_at TIMESTAMPTZ DEFAULT NOW()`**

```
       ┌───────────────────────────────┐
       │         dle.accounts          │  (Customer Identity Profile)
       ├───────────────────────────────┤
       │ PK id (UUID)                  │
       │    phone_number (UNIQUE)      │
       │    kyc_status                 │
       │    is_active, created_at, ... │
       └───────┬───────────────┬───────┘
               │ 1:1           │ 1:M
               ▼               ▼
┌─────────────────────────┐  ┌─────────────────────────┐
│    dle.accounts_info    │  │       dle.wallets       │  (Currency Wallet Container)
├─────────────────────────┤  ├─────────────────────────┤
│ PK id (UUID)            │  │ PK id (UUID)            │
│ FK account_id (UNIQUE)  │  │ FK account_id           │
│    cold_limit ('Active')│  │    currency ('INR')     │
│    last_activity_date   │  │    daily_limit (Paise)  │
│    inactivity_threshold │  │    status_lock          │
└─────────────────────────┘  └────────────┬────────────┘
                                          │ 1:M
                                          ▼
                             ┌─────────────────────────┐
                             │      dle.balances       │  (Balance Buckets: MAIN, PROMO, HOLD)
                             ├─────────────────────────┤
                             │ PK id (UUID)            │
                             │ FK wallet_id            │
                             │    balance_type ('MAIN')│
                             │    current_balance >= 0 │
                             └────────────┬────────────┘
                                          │ 1:M
                                          ▼
                             ┌─────────────────────────┐
                             │    dle.balance_logs     │  (Append-Only Statement History)
                             ├─────────────────────────┤
                             │ PK id (UUID)            │
                             │ FK balance_id           │
                             │    debit_amount         │
                             │    credit_amount        │
                             │    pending_balance      │
                             └─────────────────────────┘
```

---

## 6. Complete Production SQL Scripts

### Script 1: `init_db.sql`
```sql
-- Create the dedicated microservice database
CREATE DATABASE accounts_db;

-- Connect to accounts_db
\c accounts_db;

-- Enable UUID v4 generation
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Create the service schema
CREATE SCHEMA IF NOT EXISTS dle;

-- Set search path
SET search_path TO dle, public;
```

### Script 2: `models.sql`
```sql
SET search_path TO dle, public;

-- 1. ACCOUNTS TABLE
CREATE TABLE IF NOT EXISTS dle.accounts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active       BOOLEAN NOT NULL DEFAULT true,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    first_name      VARCHAR(255) NOT NULL,
    last_name       VARCHAR(255) NOT NULL,
    phone_number    VARCHAR(15) NOT NULL UNIQUE,
    email           TEXT NULL UNIQUE,
    kyc_status      VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    CONSTRAINT chk_accounts_kyc CHECK (kyc_status IN ('PENDING', 'VERIFIED', 'REJECTED', 'SUSPENDED'))
);

-- 2. ACCOUNTS_INFO TABLE (30-Day Dormancy & Kill-Switches)
CREATE TABLE IF NOT EXISTS dle.accounts_info (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active                   BOOLEAN NOT NULL DEFAULT true,
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at                 TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    account_id                  UUID NOT NULL UNIQUE REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    check_account_status        BOOLEAN NOT NULL DEFAULT true,
    account_type                VARCHAR(50) NOT NULL DEFAULT 'Individual',
    check_balance_availability  BOOLEAN NOT NULL DEFAULT true,
    cold_limit                  VARCHAR(20) NOT NULL DEFAULT 'Active',
    last_activity_date          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    inactivity_threshold_days   INT NOT NULL DEFAULT 30,
    CONSTRAINT chk_cold_limit CHECK (cold_limit IN ('Active', 'Inactive', 'Dormant', 'Frozen'))
);

-- 3. WALLETS TABLE (Currency & Spending Limits)
CREATE TABLE IF NOT EXISTS dle.wallets (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    currency            VARCHAR(3) NOT NULL DEFAULT 'INR',
    is_activated        BOOLEAN NOT NULL DEFAULT false,
    wallet_type         VARCHAR(50) NOT NULL DEFAULT 'Individual',
    wallet_status       VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    status_lock         BOOLEAN NOT NULL DEFAULT false,
    daily_limit         BIGINT NOT NULL DEFAULT 10000000,
    CONSTRAINT uq_account_currency UNIQUE (account_id, currency),
    CONSTRAINT chk_wallet_status CHECK (wallet_status IN ('ACTIVE', 'LOCKED', 'SUSPENDED', 'CLOSED')),
    CONSTRAINT chk_daily_limit_positive CHECK (daily_limit >= 0)
);

-- 4. BALANCES TABLE (Balance Buckets: MAIN, CASHBACK, HOLD)
CREATE TABLE IF NOT EXISTS dle.balances (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    wallet_id           UUID NOT NULL REFERENCES dle.wallets(id) ON DELETE RESTRICT,
    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    balance_type        VARCHAR(50) NOT NULL DEFAULT 'MAIN',
    current_balance     NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    currency            VARCHAR(3) NOT NULL DEFAULT 'INR',
    CONSTRAINT uq_wallet_balance_type UNIQUE (wallet_id, balance_type),
    CONSTRAINT chk_balance_non_negative CHECK (current_balance >= 0)
);

-- 5. BALANCE_LOGS TABLE (Append-Only Statement History)
CREATE TABLE IF NOT EXISTS dle.balance_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_active           BOOLEAN NOT NULL DEFAULT true,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    balance_id          UUID NOT NULL REFERENCES dle.balances(id) ON DELETE RESTRICT,
    account_id          UUID NOT NULL REFERENCES dle.accounts(id) ON DELETE RESTRICT,
    debit_amount        NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    credit_amount       NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    transaction_type    VARCHAR(50) NOT NULL,
    pending_balance     NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    CONSTRAINT chk_positive_movements CHECK (debit_amount >= 0 AND credit_amount >= 0),
    CONSTRAINT chk_has_movement CHECK (debit_amount > 0 OR credit_amount > 0)
);

-- INDEXES
CREATE INDEX IF NOT EXISTS idx_wallets_account_id ON dle.wallets (account_id);
CREATE INDEX IF NOT EXISTS idx_balances_wallet_type ON dle.balances (wallet_id, balance_type);
CREATE INDEX IF NOT EXISTS idx_balance_logs_balance_created ON dle.balance_logs (balance_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_accounts_info_dormancy ON dle.accounts_info (cold_limit, last_activity_date);
```

---

## 7. Java Entity Mapping Structure

The tables map 1-to-1 to your Java entity package `com.doublentrywallet.account_service.entity`:

```
entity/
├── BaseEntity.java      (MappedSuperclass: id, isActive, createdAt, modifiedAt)
├── Account.java         (Table: dle.accounts)
├── AccountInfo.java     (Table: dle.accounts_info)
├── Wallet.java          (Table: dle.wallets)
├── Balance.java         (Table: dle.balances)
└── BalanceLog.java      (Table: dle.balance_logs)
```
