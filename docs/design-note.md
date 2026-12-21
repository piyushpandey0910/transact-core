# TransactCore – Design Note

## 1. Introduction

TransactCore is a multi-threaded banking transaction processing system developed using Java, Spring Boot, Spring Data JPA, and MySQL.

The system is designed to process concurrent deposit, withdrawal, and transfer requests while maintaining account balance accuracy, preventing duplicate transactions, and preserving transaction integrity.

## 2. Transaction Boundaries

Spring's `@Transactional` annotation is used to manage database transaction boundaries.

The deposit, withdrawal, and transfer execution operations run within database transactions.

The main responsibilities include:

- Locking the required account records.
- Validating transaction conditions.
- Updating account balances.
- Saving transaction records.
- Creating transaction audit records.

If an operation fails during execution, the database transaction is rolled back to prevent partial updates.

For idempotency operations, `REQUIRES_NEW` transactions are used for independent idempotency record operations, such as reserving a request key and recording a failed request.

## 3. Concurrency Control and Locking

The system uses pessimistic locking to protect account records during concurrent transactions.

Account records are locked before performing balance-related operations. This prevents multiple transactions from simultaneously modifying the same account balance without coordination.

### Withdrawal

Before processing a withdrawal, the system locks the account and checks whether the available balance is sufficient.

If the balance is insufficient, the withdrawal is rejected.

### Transfer

For transfers, both account records are locked in ascending account-number order.

Using a consistent locking order helps reduce the possibility of deadlocks when multiple transfers involve the same accounts.

### Balance Integrity

The account balance is updated within the database transaction. A database CHECK constraint also ensures that the account balance cannot become negative.

## 4. Idempotency and Duplicate Prevention

The system uses idempotency keys to prevent duplicate processing of transaction requests.

Each request includes a unique idempotency key.

The system follows these steps:

1. Checks whether the idempotency key already exists.
2. Compares the incoming request hash with the stored request hash.
3. Returns the previously stored response if the request was already completed and the payload matches.
4. Rejects requests where the same key is used with a different payload.
5. Reserves a new key before executing a new transaction.
6. Stores the transaction response and updates the idempotency status.

A unique database constraint on the idempotency key provides an additional layer of duplicate prevention.

## 5. Database Integrity

The database uses primary keys, foreign keys, unique constraints, and CHECK constraints.

Important constraints include:

- Unique customer email.
- Unique account number.
- Unique transaction reference.
- Unique idempotency key.
- Non-negative account balance.
- Positive transaction amount.
- Non-empty failure reason.

These constraints help maintain data consistency even when multiple requests are processed concurrently.

## 6. SQL Indexing and Performance

Indexes were added to improve the performance of frequently used queries.

The following indexes were evaluated:

### Transaction History

An index on `source_account_id`, `status`, and `created_at` was added to support transaction history queries.

EXPLAIN analysis showed that the index was being used and the extra filesort operation was eliminated.

### Failed Transaction Reports

An index on `failure_reason` and `failed_at` was added to support filtering and sorting failed transaction records.

EXPLAIN analysis confirmed index usage with a backward index scan.

### Transaction Date Reports

An index on `created_at` was added to support transaction date-based reporting.

The broad reporting query still performed a full table scan, indicating that the index did not improve that particular query plan.

## 7. Performance Considerations

The transaction simulator uses a bounded thread pool and a bounded task queue to control concurrent request execution.

Performance was evaluated using 50,001 simulated deposit transactions with different worker thread counts.

The best observed throughput was achieved with 20 worker threads:

- Total transactions: 50,001
- Execution time: 337.23 seconds
- Throughput: 148.27 transactions per second

Increasing the thread count does not always guarantee better performance because database locking, connection availability, and query execution can become bottlenecks.

## 8. Conclusion

TransactCore combines database transactions, pessimistic locking, idempotency, database constraints, SQL indexing, and bounded concurrent execution to provide reliable banking transaction processing.

These design decisions help protect account balances, prevent duplicate processing, and maintain consistency during concurrent operations.