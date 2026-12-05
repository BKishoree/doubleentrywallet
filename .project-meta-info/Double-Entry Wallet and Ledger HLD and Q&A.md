# Double-Entry Wallet and Ledger: HLD and Q&A

Oct 27, 2026 · @Kishore Badampudi

## Requirements and estimation

The system must move money exactly once, keep every balance correct under concurrency, and absorb about 115 transfers per second on average and about 1,000 at peak. A single Postgres primary can handle that write rate, so reads and availability are the real scaling problems.

**Functional requirements**

- Transfer money between wallets, and deposit from an external bank.
- Show an account's balance and statement.
- Make client retries safe: the same request never moves money twice.

**Non-functional requirements**

- Consistency over availability. Under a network partition a money system refuses requests rather than risk wrong balances (CP).
- ACID transactions for every transfer.
- Horizontal scaling of the stateless application layer.
- Region isolation: each region owns its own accounts.

| Metric | Value | How it is derived |
| --- | --- | --- |
| Transfers per day | 10,000,000 | Given in your requirements |
| Average transfers per second | about 115 | 10,000,000 / 86,400 seconds |
| Peak transfers per second | about 1,000 | Assumed 5 to 10 times the average |
| Ledger entries per second (average) | about 230 | 2 entries per transfer |
| Balance reads per second | about 1,150 average, about 10,000 peak | Assumed 10 reads per transfer |
| Storage | about 2 GB per day, about 730 GB per year | 10M transfers x 2 entries x about 100 bytes |

## At a glance

![[DoubleEntryWallet-Architecture.excalidraw]]

Transfers flow from the client through the load balancer and an app server to the primary, which holds the locks. Balance reads can be served by the cache or the replica, and deposits pass through the external bank.

## Components

Each component earns its place by solving one problem from the requirements, and each has a cost. The cost column is what interviewers ask about.

| Component | Why we need it | Why this choice | Trade-offs |
| --- | --- | --- | --- |
| Load balancer | Spreads traffic over many servers and stops sending to dead ones | Nginx or a cloud load balancer; round robin or least connections | Extra network hop; it is a single point of failure unless it is redundant |
| Stateless app servers (Spring Boot) | Validate requests and run the transfer logic | No local state means any server can serve any request, so scaling is just adding servers | All state must live in the DB or cache, so each request needs a DB round trip |
| PostgreSQL primary | Single source of truth: ACID transactions, row locks, UNIQUE constraints | A relational database gives the atomicity and isolation money needs; eventually consistent stores risk wrong balances | One writer caps write throughput; sharding later is hard. At 1,000 transfers per second one primary is enough |
| Read replica | Serves statements and balance display, and takes over if the primary fails | Streaming replication is built into Postgres | Replication lag means stale reads, so a transfer decision never reads from a replica |
| Redis cache | Absorbs about 10,000 balance reads per second at peak so the primary stays free for writes | In-memory, very fast, simple key lookup by account id | Can be stale; invalidation is easy to get wrong; never the authority for a transfer |
| Idempotency key (UNIQUE column in Postgres) | A retried request must not move money twice | Inside the transfer transaction, so key and ledger rows commit or roll back together | One extra row per request; old keys need an expiry job |
| Ledger entries and transfers tables | Immutable debit and credit rows give an audit trail and the zero-sum check | Append-only rows; mistakes are fixed by reversing entries, never by edits | Table grows about 2 GB per day; needs archiving or partitioning over time |
| Bank Clearing system account | Represents the outside world so every deposit still sums to zero | An ordinary account row, no special code path | External bank calls cannot be rolled back, so they need a PENDING state with a timeout |
| Reconciliation job | Catches transfers whose entries do not sum to zero, and mismatches with the bank statement | Scheduled SQL check plus a statement match by reference id | Finds problems after the fact; needs the bank's statements and someone to act on them |
| Region isolation | Each region owns its accounts, so one region failing does not stop the others | Separate DB per region, accounts pinned to a home region | A transfer across regions needs a saga and is slower; document it, do not build it in week one |
| Monitoring and alerts | Page someone when the zero-sum check fails or transfers start failing | Spring Boot Actuator metrics plus alert rules | Alert noise if thresholds are wrong |

## Data model and the transfer transaction

Three tables carry the design, and one database transaction does the work. Money is stored as an integer number of paise (or NUMERIC), never as a floating-point number.

| Table | Key columns | Notes |
| --- | --- | --- |
| accounts | id, owner\_id, region, balance, version | One user can own several accounts; entries point at an account id, never at a person. balance is a speed shortcut kept in step with the entries |
| transfers | id, idempotency\_key (UNIQUE), from\_account, to\_account, amount, status, created\_at | One row per request; the UNIQUE key makes retries safe |
| ledger\_entries | id, transfer\_id, account\_id, amount (signed), created\_at | Immutable: rows are never updated or deleted; each transfer has two rows that sum to zero |

**One transfer, one transaction**

1. Begin the transaction.
2. Insert the transfers row with the idempotency key. A unique violation means a retry: return the saved result and stop.
3. Lock both account rows with `SELECT ... FOR UPDATE`, always in ascending account id order.
4. Check the balance is at least the amount; if not, roll back with an insufficient funds error.
5. Insert the two ledger entries (minus amount, plus amount).
6. Update both balances and mark the transfer COMPLETED, then commit.

If the server crashes anywhere before the commit, Postgres rolls back everything and no partial entry is ever visible.

## Questions so far: your answers and the correct answers

Seven questions are done, averaging about 5.4 out of 10. Your strongest habit is reaching for the right vocabulary (WAL, ACID, locking); the recurring gap is stating exactly what the mechanism does. The scores are honest, not generous.

| # | Question | Your answer in short | Score | Correct answer |
| --- | --- | --- | --- | --- |
| 1 | Review your first HLD sketch | Load balancer, scalable servers, Postgres, Redis cache for reads; listed ACID and horizontal scaling | 4 / 10 | Right blocks, but no double-entry, no load estimate, no API or data model, no idempotency, and Redis must never decide a transfer. Availability and consistency cannot both be had under a partition; money picks consistency |
| 2 | Ravi has 50. Asha deposits 200 from her bank. What are the entries? | Asha's bank goes 1000 to 800, Ravi is unaffected; there should be a log for the transfer plus a debit and a credit; asked what happens with several wallets | 6 / 10 | Entries: Bank Clearing minus 200, Asha's wallet plus 200; sum is 0; Ravi stays at 50. Entries reference an account id, so one person can own several wallets without them interfering |
| 3 | A bug writes entry 2 but forgets entry 1. What happens? | Duplicate or non-idempotent requests; wallet shows 200 while the bank shows minus 200; the customer would notice by checking the bank | 5 / 10 | The sum of entries is plus 200, which is the alarm. Prevent it with an atomic transaction and a check that a transfer sums to zero. Detect it with a reconciliation job, not the customer. Idempotency is a different problem |
| 4 | The server crashes after entry 1, before entry 2. What does the DB do? | It is transactional; entry 1 is marked failed and logged in the WAL; monitor it | 6 / 10 | The transaction is rolled back and entry 1 is invisible, as if it never happened. WAL gives atomicity and durability: committed work survives a DB crash, uncommitted work is discarded |
| 5 | Estimate load and reads | 115 transfers per second, 230 entries per second, 2 GB per day; peak multiplies the 2 GB; reads 2,300 per second | 5 / 10 | Peak raises the rate, not the daily storage, which stays about 2 GB. Reads are per transfer: about 1,150 per second average and 10,000 at peak, which is why a cache or replicas are justified |
| 6 | Crash after the bank took 200, before commit. How do idempotency keys help? | Store the key with a PENDING or processing status | 7 / 10 | Depends on where the key is saved. In the same transaction as the ledger writes, a crash rolls the key back and the retry runs cleanly. Saved separately as PENDING, you need a timeout and must ask the bank by reference id before retrying |
| 7 | Two servers get the same key at the same instant | Lock one request, and use isolation levels | 5 / 10 | Do not check then insert; that is a race. Insert the key with a UNIQUE constraint: the second insert waits, then gets a unique violation if the first commits, and returns the saved result. Isolation level does not matter for this problem |

**Two concepts you asked me to teach, in one line each.** An idempotency key stops the same request being applied twice. Reconciliation compares our books with an outside system's records and repairs the mismatches. You need both: retries create duplicates, and crashes create disagreements.

## Remaining questions and model answers

Five questions are left. The first is the one still open from our session. Try each yourself before reading the answer.

**Q8. Two requests, k1 and k2, each move 100 rupees out of account A, which holds 100. The code reads the balance, checks it in Java, then updates, under Read Committed. Which anomaly happens, and what is the final balance?**

A lost update, caused by a check-then-act race. Both requests read 100, both pass the check, both write. If the update is `SET balance = balance - 100` the final balance is minus 100. If Java computes the new value and writes 0, the balance is 0 but the ledger shows 200 left the account. Either way the books are wrong. The unique key does not help because k1 and k2 are different keys.

**Q9. How do you fix it? Name three ways and their trade-offs.**

| Fix | How it works | Trade-off |
| --- | --- | --- |
| Pessimistic lock | `SELECT ... FOR UPDATE` on the account row; the second request waits, then re-reads 0 and is rejected | Waiting under contention; deadlock risk, solved by locking in a fixed order |
| Conditional update | `UPDATE accounts SET balance = balance - 100 WHERE id = A AND balance >= 100`; if zero rows changed, reject | Atomic in one statement, but only protects a single-row rule |
| Optimistic version | Update only `WHERE version = v`; on zero rows changed, retry | Cheap when conflicts are rare; retry storms on a hot account |

For this project, use the pessimistic lock with ordered locking first, then benchmark the optimistic version against it.

**Q10. A sends money to B while B sends money to A at the same moment. What goes wrong?**

A deadlock: one transaction locks A then waits for B, the other locks B then waits for A. Fix it by always locking the lower account id first, so both transactions queue in the same order. Postgres also detects deadlocks and aborts one transaction, so the application must be ready to retry.

**Q11. Traffic grows far beyond 1,000 transfers per second. What do you do, in order?**

First absorb reads: Redis for display balances and replicas for statements. Then tune the primary (indexes, connection pool, batching). Only then shard by account id. Sharding makes a transfer between two shards a distributed transaction, which needs a saga or two-phase commit, so it is the last resort, not the first move.

**Q12. What happens when things fail?**

- App server crashes mid-request: the transaction rolls back; the client retries with the same idempotency key.
- Primary database fails: promote a replica. Synchronous replication loses no committed transfer but is slower; asynchronous can lose the last few.
- Redis fails: fall back to the database; transfers never depended on it.
- Bank call times out: mark the transfer PENDING, ask the bank for that reference id, and let reconciliation settle anything left over.

**Q13. Final round: redraw the HLD from scratch.**

A good answer follows this order: clarify requirements and state the consistency choice; estimate load; define the API (`POST /transfers` with an idempotency key, `GET /accounts/{id}/balance`); show the data model; draw load balancer, stateless servers, primary with replica, and cache; then go deep on concurrency and failure. Say the order out loud, because structure is half of what interviewers score.
