
package com.banking.transactcore.service;

import com.banking.transactcore.dto.DepositRequest;
import com.banking.transactcore.dto.IdempotentTransactionResult;
import com.banking.transactcore.dto.TransactionResponse;
import com.banking.transactcore.dto.WithdrawalRequest;
import com.banking.transactcore.dto.TransferRequest;
import com.banking.transactcore.entity.IdempotencyRecord;
import com.banking.transactcore.exception.IdempotencyConflictException;
import com.banking.transactcore.exception.InsufficientBalanceException;
import org.springframework.stereotype.Service;

@Service
public class IdempotentTransactionService {

    private final IdempotencyService idempotencyService;
    private final IdempotentTransactionExecutionService executionService;
    private final FailedTransactionService failedTransactionService;

    public IdempotentTransactionService(
            IdempotencyService idempotencyService,
            IdempotentTransactionExecutionService executionService,
            FailedTransactionService failedTransactionService) {

        this.idempotencyService = idempotencyService;
        this.executionService = executionService;
        this.failedTransactionService = failedTransactionService;
    }

    public IdempotentTransactionResult deposit(
            String idempotencyKey,
            String requestHash,
            DepositRequest request) {

        IdempotencyRecord existing =
                idempotencyService.getExistingRecord(idempotencyKey);

        if (existing != null) {
            return handleExistingRecord(existing, requestHash);
        }

        IdempotencyRecord reservedRecord =
                reserveNewKey(idempotencyKey, requestHash);

        try {
            return executionService.executeDeposit(reservedRecord, request);

        } catch (RuntimeException exception) {

            markRequestFailed(reservedRecord, exception, "Deposit failed");

            throw exception;
        }
    }

    public IdempotentTransactionResult withdraw(
            String idempotencyKey,
            String requestHash,
            WithdrawalRequest request) {

        IdempotencyRecord existing =
                idempotencyService.getExistingRecord(idempotencyKey);

        if (existing != null) {
            return handleExistingRecord(existing, requestHash);
        }

        IdempotencyRecord reservedRecord =
                reserveNewKey(idempotencyKey, requestHash);

        try {
            return executionService.executeWithdrawal(reservedRecord, request);

        } catch (RuntimeException exception) {

            if (exception instanceof InsufficientBalanceException) {
                try {
                    failedTransactionService.recordWithdrawalFailure(
                            request.getAccountNumber(),
                            request.getAmount(),
                            request.getDescription(),
                            exception.getMessage()
                    );

                } catch (RuntimeException loggingException) {
                    exception.addSuppressed(loggingException);
                }
            }

            markRequestFailed(reservedRecord, exception, "Withdrawal failed");

            throw exception;
        }
    }

    public IdempotentTransactionResult transfer(
            String idempotencyKey,
            String requestHash,
            TransferRequest request) {

        IdempotencyRecord existing =
                idempotencyService.getExistingRecord(idempotencyKey);

        if (existing != null) {
            return handleExistingRecord(existing, requestHash);
        }

        IdempotencyRecord reservedRecord =
                reserveNewKey(idempotencyKey, requestHash);

        try {
            return executionService.executeTransfer(reservedRecord, request);

        } catch (RuntimeException exception) {

            if (exception instanceof InsufficientBalanceException) {
                try {
                    failedTransactionService.recordTransferFailure(
                            request.getSourceAccountNumber(),
                            request.getDestinationAccountNumber(),
                            request.getAmount(),
                            request.getDescription(),
                            exception.getMessage()
                    );

                } catch (RuntimeException loggingException) {
                    exception.addSuppressed(loggingException);
                }
            }

            markRequestFailed(reservedRecord, exception, "Transfer failed");

            throw exception;
        }
    }

    private IdempotencyRecord reserveNewKey(
            String idempotencyKey,
            String requestHash) {

        try {
            return idempotencyService.reserveKey(
                    idempotencyKey,
                    requestHash
            );

        } catch (RuntimeException exception) {

            if (idempotencyService.isDuplicateKey(exception)) {

                IdempotencyRecord duplicate =
                        idempotencyService.getExistingRecord(idempotencyKey);

                if (duplicate != null) {
                    throw new IdempotencyConflictException(
                            "Request with this idempotency key already exists. Please retry."
                    );
                }
            }

            throw exception;
        }
    }

    private void markRequestFailed(
            IdempotencyRecord reservedRecord,
            RuntimeException exception,
            String fallbackMessage) {

        try {
            String errorMessage = exception.getMessage() != null
                    ? exception.getMessage()
                    : fallbackMessage;

            idempotencyService.failRequest(
                    reservedRecord.getId(),
                    errorMessage
            );

        } catch (RuntimeException failureUpdateException) {
            exception.addSuppressed(failureUpdateException);
        }
    }

    private IdempotentTransactionResult handleExistingRecord(
            IdempotencyRecord existing,
            String requestHash) {

        if (!existing.getRequestHash().equals(requestHash)) {
            throw new IdempotencyConflictException(
                    "Idempotency key already used with different request data"
            );
        }

        if ("COMPLETED".equals(existing.getStatus())) {

            TransactionResponse response =
                    idempotencyService.getStoredResponse(
                            existing,
                            TransactionResponse.class
                    );

            return new IdempotentTransactionResult(response, true);
        }

        throw new IdempotencyConflictException(
                "Request is already being processed"
        );
    }
}
