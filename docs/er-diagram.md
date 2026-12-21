# TransactCore – Entity Relationship Diagram



## 1. Overview



The TransactCore database contains six main entities:



- Customer

- Account

- Transaction

- FailedTransaction

- IdempotencyRecord

- TransactionAudit



## 2. Entity Relationship Diagram



```mermaid

erDiagram

    CUSTOMER ||--o{ ACCOUNT : owns

    ACCOUNT ||--o{ TRANSACTION : source_account

    ACCOUNT ||--o{ TRANSACTION : destination_account

    TRANSACTION ||--o| FAILED_TRANSACTION : has

    TRANSACTION ||--o{ TRANSACTION_AUDIT : generates



    CUSTOMER {

        bigint id PK

        varchar full_name

        varchar email UK

        varchar phone_number

        datetime created_at

    }



    ACCOUNT {

        bigint id PK

        varchar account_number UK

        bigint customer_id FK

        varchar account_type

        decimal balance

        datetime created_at

    }



    TRANSACTION {

        bigint id PK

        varchar transaction_reference UK

        varchar transaction_type

        varchar status

        decimal amount

        bigint source_account_id FK

        bigint destination_account_id FK

        varchar description

        datetime created_at

    }



    FAILED_TRANSACTION {
        bigint id PK
        bigint transaction_id FK,UK
        varchar failure_reason
        varchar error_details
        datetime failed_at
    }



    IDEMPOTENCY_RECORD {
        bigint id PK
        varchar idempotency_key UK
        varchar request_hash
        text response_body
        datetime created_at
        varchar status
    }



    TRANSACTION_AUDIT {
        bigint id PK
        bigint transaction_id FK
        varchar event_type
        varchar details
        datetime created_at
    }

```



## 3. Entity Descriptions



### Customer



Stores customer information, including name, email, phone number, and creation timestamp.



### Account



Stores bank account details, including account number, account type, balance, and the customer who owns the account.



### Transaction



Stores monetary transaction details such as transaction reference, transaction type, status, amount, source account, destination account, and creation timestamp.



### FailedTransaction



Stores information about failed transaction attempts, including the associated transaction, failure reason, error details, and failure timestamp.



### IdempotencyRecord



Stores idempotency information used to prevent duplicate processing of transaction requests.



### TransactionAudit



Stores audit events associated with transaction processing.



## 4. Relationships



1\. One customer can own multiple accounts.

2\. One account can be referenced by multiple transactions as a source account.

3\. One account can be referenced by multiple transactions as a destination account.

4\. A transaction can have an associated failed transaction record.

5\. One transaction can generate multiple audit records.

6\. Idempotency records maintain unique request keys to prevent duplicate processing.



## 5. Database Integrity



The database uses primary keys, foreign keys, unique constraints, and check constraints to maintain data integrity.



Important constraints include:



- Unique customer email.

- Unique account number.

- Unique transaction reference.

- Unique idempotency key.

- Non-negative account balance.

- Positive transaction amount.

- Non-empty failure reason.

