package com.banking.transactcore.service;

import com.banking.transactcore.entity.FailedTransaction;
import com.banking.transactcore.entity.Transaction;
import com.banking.transactcore.repository.FailedTransactionRepository;
import com.banking.transactcore.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FailedTransactionService {

    private final FailedTransactionRepository failedTransactionRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionAuditService transactionAuditService;

    public FailedTransactionService(
            FailedTransactionRepository failedTransactionRepository,
            TransactionRepository transactionRepository,
            TransactionAuditService transactionAuditService) {

        this.failedTransactionRepository = failedTransactionRepository;
        this.transactionRepository = transactionRepository;
        this.transactionAuditService = transactionAuditService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(
            Transaction transaction,
            String failureReason,
            String errorDetails) {

        Transaction savedTransaction = transactionRepository.save(transaction);

        FailedTransaction failedTransaction = new FailedTransaction();
        failedTransaction.setTransaction(savedTransaction);
        failedTransaction.setFailureReason(failureReason);
        failedTransaction.setErrorDetails(errorDetails);

        failedTransactionRepository.save(failedTransaction);

        transactionAuditService.logEvent(
                savedTransaction,
                "TRANSACTION_FAILED",
                errorDetails
        );
    }
}