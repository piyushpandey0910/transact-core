
# Sample Application Logs

## 1. Successful Deposit

```text
2026-12-21 10:33:00.637 [http-nio-8080-exec-1] INFO c.b.t.service.TransactionService - transaction_id=601053, reference=TXNC0AF5A3F2C4F, account=****5568, thread=http-nio-8080-exec-1, operation=DEPOSIT, result=SUCCESS, duration_ms=156
```

## 2. Successful Withdrawal

```text
2026-12-21 10:33:59.336 [http-nio-8080-exec-5] INFO c.b.t.s.WithdrawalExecutionService - transaction_id=601054, reference=TXN4C9A8FB3910A, account=****5568, thread=http-nio-8080-exec-5, operation=WITHDRAWAL, result=SUCCESS, duration_ms=30
```

## 3. Successful Transfer

```text
2026-12-21 10:34:52.892 [http-nio-8080-exec-8] INFO c.b.t.s.TransferExecutionService - transaction_id=601055, reference=TXNA1BDB0266273, source_account=****5568, destination_account=****0387, thread=http-nio-8080-exec-8, operation=TRANSFER, result=SUCCESS, duration_ms=40
```

## 4. Failed Withdrawal

```text
2026-12-21 10:39:28.590 [http-nio-8080-exec-7] ERROR c.b.t.s.WithdrawalExecutionService - account=****5568, thread=http-nio-8080-exec-7, operation=WITHDRAWAL, result=FAILED, error_category=InsufficientBalanceException, duration_ms=4
```

## 5. Logging Features

- Timestamp for application log entries.
- Transaction ID and reference for successful transactions.
- Masked source and destination account numbers.
- Thread information.
- Operation type and execution result.
- Execution duration in milliseconds.
- Error category for failed operations.
- SQL statement and parameter logging disabled to reduce sensitive data exposure.

Note: The insufficient-balance withdrawal was rejected before a successful transaction record was created, so its failure log does not contain a transaction ID.
