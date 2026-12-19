
package com.banking.transactcore.service;

import com.banking.transactcore.dto.DepositRequest;
import com.banking.transactcore.dto.IdempotentTransactionResult;
import com.banking.transactcore.dto.TransactionResponse;
import com.banking.transactcore.entity.IdempotencyRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.banking.transactcore.dto.WithdrawalRequest;
import com.banking.transactcore.dto.TransferRequest;

@Service
public class IdempotentTransactionExecutionService {

    private final TransactionService transactionService;
    private final IdempotencyService idempotencyService;

    public IdempotentTransactionExecutionService(
            TransactionService transactionService,
            IdempotencyService idempotencyService) {
        this.transactionService = transactionService;
        this.idempotencyService = idempotencyService;
    }

    @Transactional
    public IdempotentTransactionResult executeDeposit(
            IdempotencyRecord reservedRecord,
            DepositRequest request) {

        TransactionResponse response =
                transactionService.deposit(request);

        idempotencyService.completeRequest(
                reservedRecord.getId(),
                response
        );

        return new IdempotentTransactionResult(response, false);
    }

    @Transactional
    public IdempotentTransactionResult executeWithdrawal(
            IdempotencyRecord reservedRecord,
            WithdrawalRequest request) {

        TransactionResponse response =
                transactionService.withdraw(request);

        idempotencyService.completeRequest(
                reservedRecord.getId(),
                response
        );

        return new IdempotentTransactionResult(response, false);
    }

    @Transactional
    public IdempotentTransactionResult executeTransfer(
            IdempotencyRecord reservedRecord,
            TransferRequest request) {

        TransactionResponse response =
                transactionService.transfer(request);

        idempotencyService.completeRequest(
                reservedRecord.getId(),
                response
        );

        return new IdempotentTransactionResult(response, false);
    }
}
