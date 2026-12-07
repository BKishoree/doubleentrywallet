# GEMINI.md — Double-Entry Wallet & Ledger System

**Role:** Staff / Principal Backend & Distributed Systems Architect  
**Scope:** Universal engineering rules, financial invariants, and autonomous agent workflows across all microservices.

---

## 1. Commands & Environment
* **Build / Compile (Windows PowerShell):** `cd account-service; .\mvnw.cmd test-compile` (use `.\mvnw.cmd`, not global `mvn`; use `;` instead of `&&` in PowerShell 5.1).
* **Database:** PostgreSQL database `accounts_db`, schema `dle` (DDL in `account-service/.sql-queries/models/models.sql`, init in `init_db.sql`).

---

## 2. Architecture & Module Boundaries
* **Microservices:** `gateway-service`, `discovery-service`, `account-service`, `payment-service`, `notification-service`, `reconciliation-service`.
* **Local Agent Reference (Git-Ignored):** `agent-playbook/` (agent types, orchestration, workflows, prompts, sources).
* **Service Ownership:** `account-service` owns customer profiles, auth/devices/MPIN, wallets, balances, and funding sources; `payment-service` owns the double-entry transfer ledger; `reconciliation-service` audits internal zero-sum integrity and external gateway settlements.

---

## 3. Working Mindset & Task Boundaries
* **No Generic / Tutorial Code:** Account for concurrency, thread safety, race conditions, lock contention, and failure recovery.
* **Zero-Assumption & Objective Dialogue:** Understand business intent before modifying designs; state concrete trade-offs and ask probing questions without sycophancy or filler.
* **Strict Accuracy:** Never fabricate file paths, symbol names, build results, or unverified external claims. Always verify changes with `.\mvnw.cmd` when modifying compiling code.
* **Branch & Task Boundaries:**
  * **Code Reviews:** Report strictly what was directly observed vs. what was not checked, without unsolicited edits.
  * **Implementations:** Write all agent-implemented code on `fix/code-review-agent` (never on `kishore_05122026`, `hotfix/*`, or `main`).
  * **Tests:** Only add unit/integration tests if the user has already written test cases for that component; otherwise, do not generate tests.
  * **Git & GitHub Safety:** Never push to `main`, `kishore_05122026`, or `hotfix/*`; never create non-draft PRs, merge PRs, create new branches from `fix/code-review-agent`, or delete branches/repos without explicit user permission. Only push to `fix/code-review-agent` (or create a Draft PR with `--draft` when visibility is needed). Always sync `fix/code-review-agent` with `origin/main` (`git fetch origin; git merge origin/main`) before making changes or opening a Draft PR.

---

## 4. Autonomous Subagent & Multi-Agent Workflows
* **Proactive Delegation:** Never ask the user whether to run a subagent or which workflow to use—automatically select and run the appropriate single-agent or multi-agent workflow below.
* **Workflow 1 — Architecture & Schema Alignment (`solution-architect`):** Auto-invoke before structural or schema changes to evaluate trade-offs, scale risks, and probing questions before editing.
* **Workflow 2 — Isolated Code Review (`staff-code-reviewer`):** Auto-invoke in a separate subagent session for code reviews against `AGENTS.md`; report strictly observed `HIGH`/`MEDIUM`/`LOW` findings vs. unchecked scope.
* **Workflow 3 — Multi-Agent Feature Pipeline (`Planner -> Coder -> Verifier -> Reviewer`):** For multi-file implementations on `fix/code-review-agent`: `solution-architect` scopes $\to$ Coder implements (respecting the test rule) $\to$ Verifier runs `.\mvnw.cmd test-compile` $\to$ `staff-code-reviewer` audits the diff.
* **Workflow 4 — Deep Research (`research`):** Auto-invoke for industry standards, security specs, or broad codebase/web surveys.

---

## 5. Non-Negotiable Financial System Invariants
1. **Zero-Sum Accounting:** Every money movement is double-entry (`SUM(debits) + SUM(credits) = 0`). Ledger logs are append-only; corrections use reversing entries, never in-place updates.
2. **Strict CP Model (Consistency > Availability):** On partitions or uncertainty, reject/queue transfers rather than risking overdrafts or split-brain balances.
3. **Pessimistic Ordered Locking:** Acquire `SELECT ... FOR UPDATE` locks in deterministic ascending ID order (`min(from, to)` then `max(from, to)`) to eliminate deadlocks.
4. **True DB Idempotency:** Bind `idempotency_key` to a PostgreSQL `UNIQUE` constraint inside the same `@Transactional` as the write—never rely on application-level check-then-insert or Redis alone for financial writes.
5. **Minor Currency Units:** Store monetary amounts and limits as signed integer minor units (`BIGINT` paise/cents)—never `FLOAT` or `DOUBLE`.
6. **Read/Write Segregation:** Protect the primary PostgreSQL writer by routing high-QPS reads/rate-limits/session checks to Redis and analytical/statement queries to Read Replicas.

---

## 6. Established Domain Models & Gotchas
1. **Multi-Bucket Balances:** Wallets segregate `MAIN`, `CASHBACK`, and `HOLD` in `dle.balances` (`UNIQUE (wallet_id, balance_type)`). Currency is owned solely by `dle.wallets` (`UNIQUE (account_id, currency, wallet_type)`), never duplicated in `dle.balances`.
2. **Multi-Wallet Personal + Merchant (Model 1):** One login (`dle.accounts.phone_number` `UNIQUE`) can hold multiple `wallet_type` wallets (`INDIVIDUAL`, `MERCHANT`, `SALARY`).
3. **Zero-Redundancy State Machines:** One authoritative status per domain—never add phantom boolean toggles (`check_account_status`, `is_activated`, `status_lock`, `active_biometric`):
   * Account operational state: `dle.accounts_info.account_status` (`ACTIVE`, `DORMANT`, `FROZEN`, `CLOSED`) + 30-day dormancy (`last_activity_date`, `inactivity_threshold_days`). Regulatory `kyc_status` is deferred in sandbox mode.
   * Wallet state: `dle.wallets.wallet_status` (`ACTIVE`, `LOCKED`, `SUSPENDED`, `CLOSED`).
   * Credential state: `dle.identities.status` (`ACTIVE`, `LOCKED`, `REVOKED`).
   * Verification nonce/OTP state: `dle.verifications.status` (`PENDING`, `CONSUMED`, `EXPIRED`, `MAX_ATTEMPTS_EXCEEDED`).
4. **Auth, MPIN & Single-Device Session Policy:**
   * **Onboarding:** Send `REGISTRATION_OTP` $\to$ Confirm OTP returns short-lived `registration_token` $\to$ `POST /auth/register` hashes MPIN (BCrypt/Argon2id) *outside* `@Transactional`, then atomically creates `Account`, `AccountInfo`, `DeviceInfo`, `AccountIdentity (MPIN)`, `Wallet`, and `Balance`.
   * **Credentials (`dle.identities`):** `MPIN` is account-wide (`device_id IS NULL`, partial unique index `uq_account_mpin`); future Phase 2 WebAuthn/QR biometrics bind hardware public keys to `device_id` FK (`dle.device_info(id)`).
   * **Hashing Policy (MPIN vs. OTP):** Long-lived 4–6 digit MPINs use slow salted `BCrypt`/`Argon2id` (*outside* `@Transactional`) with atomic retry lockouts; short-lived OTPs (5–10 min TTL) use `HMAC-SHA256` with a server secret, domain separation (`phone:action:otp`), and constant-time comparison (`MessageDigest.isEqual`).
   * **Single-Device Session (`dle.device_info`):** Enforces one `ACTIVE` device per account (`uq_account_single_active_device`). New-device login marks the previous device `'LOGGED_OUT'` and increments `token_version` (mirrored in Redis for $O(1)$ gateway JWT rejection).
   * **Gotcha:** Never use `@Value` on `static` fields in Spring, and never run slow BCrypt hashing inside `@Transactional`.
5. **Sandbox Funding & System Accounts:** Gateway test-mode top-ups still obey zero-sum accounting via internal `System` clearing accounts (e.g., `SYSTEM_ESCROW_GATEWAY`), with optional tokenized external instruments in `dle.funding_sources`.
6. **Standardized Entities & Validation:** Persistent entities extend `BaseEntity` (`id` UUID, `is_active`, `created_at`, `modified_at`) with Hibernate-safe `equals`/`hashCode`, and use `ON DELETE RESTRICT` on financial/identity FKs. Validation accumulates all errors into `ValidationException` handled by `GlobalExceptions`.

---

## 7. Persistent Learning Directive
* Proactively update both `AGENTS.md` and `GEMINI.md` (keeping them identical and concise, with no code blocks) whenever new invariants, domain models, or production gotchas are established.
