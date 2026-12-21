# TransactCore – System Architecture

## 1. Overview

TransactCore is a multi-threaded banking transaction processing system developed using Java and Spring Boot. It provides REST APIs to manage customers, bank accounts, deposits, withdrawals, transfers, and transaction history.

The application uses Spring Data JPA with MySQL for persistent storage. Database transactions and pessimistic locking are used to maintain balance consistency when multiple operations access the same accounts.

The system also includes a transaction simulator that sends concurrent requests to the REST APIs using a bounded thread pool.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Programming Language | Java |
| Backend Framework | Spring Boot |
| Database | MySQL |
| ORM / Persistence | Spring Data JPA |
| Build Tool | Maven |
| API Style | REST |
| Frontend | HTML, CSS, JavaScript |
| Concurrency | Java ExecutorService and ThreadPoolExecutor |
| Testing | JUnit 5, Spring Boot Test |

## 3. High-Level Architecture

The application follows a layered architecture.

```mermaid
flowchart TD
    A[User / Frontend] --> B[REST Controllers]
    C[Transaction Simulator] --> B

    B --> D[Service Layer]

    D --> E[Repository Layer]
    E --> F[(MySQL Database)]

    D --> G[Exception Handling]
    D --> H[Transaction Audit]
    D --> I[Idempotency Handling]
```

### Main Layers

**1. Presentation Layer – Controllers**

Controllers receive HTTP requests, validate request data, and return API responses.

- `CustomerController`
- `AccountController`
- `TransactionController`

**2. Service Layer**

The service layer contains the application's business logic.

- `CustomerService` manages customer operations.
- `AccountService` manages bank account operations.
- `TransactionService` coordinates transaction-related operations.
- `IdempotentTransactionService` handles idempotency checks and transaction execution flow.
- `IdempotentTransactionExecutionService` executes monetary operations within database transactions.
- `WithdrawalExecutionService` processes withdrawals.
- `TransferExecutionService` processes account-to-account transfers.
- `FailedTransactionService` records failed transaction information.
- `TransactionAuditService` records transaction audit events.

**3. Repository Layer**

The repository layer uses Spring Data JPA to communicate with MySQL.

- `CustomerRepository`
- `AccountRepository`
- `TransactionRepository`
- `FailedTransactionRepository`
- `IdempotencyRecordRepository`
- `TransactionAuditRepository`

**4. Database Layer**

MySQL stores customer details, account information, transaction records, idempotency records, failed transactions, and audit events.

## 4. Transaction Processing Flow

Deposit, withdrawal, and transfer requests follow an idempotent processing flow.

```mermaid
flowchart TD
    A[Client sends transaction request] --> B[TransactionController]
    B --> C[Validate Idempotency Key]
    C --> D[Generate Request Hash]
    D --> E[IdempotentTransactionService]
    E --> F{Existing Idempotency Record?}

    F -->|Yes| G{Request Hash Matches and Completed?}
    G -->|Yes| H[Return Stored Response]
    G -->|No| I[Return Conflict]

    F -->|No| J[Reserve Idempotency Key]
    J --> K[IdempotentTransactionExecutionService]
    K --> L[Execute Transaction Service]
    L --> M[Lock Required Account Rows]
    M --> N[Validate Balance and Update Accounts]
    N --> O[Save Transaction and Audit Events]
    O --> P[Complete Idempotency Record]
    P --> Q[Return Transaction Response]

    K --> R[Exception]
    R --> S[Mark Idempotency Request Failed]
    S --> T[Record Failed Transaction When Applicable]
```

### Transaction Processing Explanation

1. The client sends a deposit, withdrawal, or transfer request with an `Idempotency-Key` header.
2. The controller validates the key and generates a request hash.
3. `IdempotentTransactionService` checks whether the key already exists.
4. If the same request has already completed, the stored response is returned without processing the transaction again.
5. If the key is new, the application reserves it before executing the transaction.
6. `IdempotentTransactionExecutionService` calls the relevant transaction operation inside a database transaction.
7. The required account rows are locked before balances are modified.
8. Transaction details and audit events are saved.
9. The idempotency record is marked as completed.
10. If execution fails, the request is marked as failed. Applicable failed withdrawal and transfer attempts are recorded through `FailedTransactionService`.

## 5. Concurrency and Database Locking

TransactCore uses pessimistic write locking through JPA.

The `AccountRepository` contains methods that acquire write locks when retrieving accounts for monetary operations.

- `findByAccountNumberForUpdate()` locks an individual account.
- `findAccountsForTransfer()` locks both transfer accounts and orders the query by account number.

For transfers, ordering the account query by account number helps maintain a consistent lock acquisition order and reduces the possibility of deadlocks.

The transaction execution methods use Spring's `@Transactional` annotation so related database changes are committed or rolled back together.

## 6. Idempotency

The system uses an idempotency key to prevent the same transaction request from being processed more than once.

The idempotency implementation includes:

- Request hash generation.
- Idempotency key reservation.
- Database uniqueness constraint on the idempotency key.
- Stored transaction response for completed requests.
- Conflict handling when an existing key is reused with a different request.
- Failed request handling when transaction execution throws an exception.

This prevents duplicate requests from causing duplicate balance updates.

## 7. Transaction Simulator

The project includes `TransactionSimulator`, a standalone Java program used for performance testing.

It uses:

- `ThreadPoolExecutor` to manage worker threads.
- `ArrayBlockingQueue` to maintain a bounded task queue.
- Java `HttpClient` to send requests to the transaction REST API.
- `AtomicInteger` to track successful, failed, and completed requests.

The simulator supports running transaction workloads with different worker-thread counts to observe system throughput and execution time.

## 8. Exception Handling

The application uses `GlobalExceptionHandler` to handle application exceptions and return appropriate HTTP responses.

Custom exceptions include:

- `AccountNotFoundException`
- `CustomerNotFoundException`
- `EmailAlreadyExistsException`
- `InsufficientBalanceException`
- `TransactionNotFoundException`
- `IdempotencyConflictException`

## 9. Summary

TransactCore separates API handling, business logic, database access, and transaction simulation into distinct components.

Database transactions, pessimistic locking, idempotency checks, and audit records are used to maintain reliable transaction processing. The transaction simulator provides a way to evaluate the application under concurrent workloads.