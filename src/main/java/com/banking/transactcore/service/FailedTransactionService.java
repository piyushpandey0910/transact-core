
package com.banking.transactcore.service;

import com.banking.transactcore.entity.Account;
import com.banking.transactcore.entity.FailedTransaction;
import com.banking.transactcore.entity.Transaction;
import com.banking.transactcore.enums.TransactionStatus;
import com.banking.transactcore.enums.TransactionType;
import com.banking.transactcore.exception.AccountNotFoundException;
import com.banking.transactcore.repository.AccountRepository;
import com.banking.transactcore.repository.FailedTransactionRepository;
import com.banking.transactcore.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class FailedTransactionService {

    private final FailedTransactionRepository failedTransactionRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionAuditService transactionAuditService;
    private final AccountRepository accountRepository;
    private final TransactionReferenceGenerator referenceGenerator;

    public FailedTransactionService(
            FailedTransactionRepository failedTransactionRepository,
            TransactionRepository transactionRepository,
            TransactionAuditService transactionAuditService,
            AccountRepository accountRepository,
            TransactionReferenceGenerator referenceGenerator) {

        this.failedTransactionRepository = failedTransactionRepository;
        this.transactionRepository = transactionRepository;
        this.transactionAuditService = transactionAuditService;
        this.accountRepository = accountRepository;
        this.referenceGenerator = referenceGenerator;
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

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordWithdrawalFailure(
            String accountNumber,
            BigDecimal amount,
            String description,
            String errorDetails) {

        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found with number: " + accountNumber));

        Transaction transaction = new Transaction();
        transaction.setTransactionReference(referenceGenerator.generateReference());
        transaction.setTransactionType(TransactionType.WITHDRAWAL);
        transaction.setStatus(TransactionStatus.FAILED);
        transaction.setAmount(amount);
        transaction.setSourceAccount(account);
        transaction.setDescription(description);

        recordFailure(
                transaction,
                "INSUFFICIENT_BALANCE",
                errorDetails
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordTransferFailure(
            String sourceAccountNumber,
            String destinationAccountNumber,
            BigDecimal amount,
            String description,
            String errorDetails) {

        Account sourceAccount = accountRepository.findByAccountNumber(sourceAccountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Source account not found: " + sourceAccountNumber));

        Account destinationAccount = accountRepository.findByAccountNumber(destinationAccountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Destination account not found: " + destinationAccountNumber));

        Transaction transaction = new Transaction();
        transaction.setTransactionReference(referenceGenerator.generateReference());
        transaction.setTransactionType(TransactionType.TRANSFER);
        transaction.setStatus(TransactionStatus.FAILED);
        transaction.setAmount(amount);
        transaction.setSourceAccount(sourceAccount);
        transaction.setDestinationAccount(destinationAccount);
        transaction.setDescription(description);

        recordFailure(
                transaction,
                "INSUFFICIENT_BALANCE",
                errorDetails
        );
    }
}
