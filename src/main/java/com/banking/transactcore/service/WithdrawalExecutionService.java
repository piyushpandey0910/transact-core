
package com.banking.transactcore.service;

import com.banking.transactcore.dto.TransactionResponse;
import com.banking.transactcore.dto.WithdrawalRequest;
import com.banking.transactcore.entity.Account;
import com.banking.transactcore.entity.Transaction;
import com.banking.transactcore.enums.TransactionStatus;
import com.banking.transactcore.enums.TransactionType;
import com.banking.transactcore.exception.AccountNotFoundException;
import com.banking.transactcore.exception.InsufficientBalanceException;
import com.banking.transactcore.repository.AccountRepository;
import com.banking.transactcore.repository.TransactionRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;

@Service
public class WithdrawalExecutionService {

    private static final Logger log =
            LoggerFactory.getLogger(WithdrawalExecutionService.class);

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionReferenceGenerator referenceGenerator;
    private final TransactionAuditService transactionAuditService;

    public WithdrawalExecutionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionReferenceGenerator referenceGenerator,
            TransactionAuditService transactionAuditService) {

        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.referenceGenerator = referenceGenerator;
        this.transactionAuditService = transactionAuditService;
    }

    @Transactional
    public TransactionResponse executeWithdrawal(WithdrawalRequest request) {

        long startTime = System.nanoTime();
        String accountNumber = request.getAccountNumber();

        try {
            Account account = accountRepository.findByAccountNumberForUpdate(
                            accountNumber)
                    .orElseThrow(() -> new AccountNotFoundException(
                            "Account not found with number: " + accountNumber));

            if (account.getBalance().compareTo(request.getAmount()) < 0) {
                throw new InsufficientBalanceException(
                        "Insufficient balance. Available balance: "
                                + account.getBalance());
            }

            BigDecimal updatedBalance =
                    account.getBalance().subtract(request.getAmount());

            account.setBalance(updatedBalance);

            Transaction transaction = new Transaction();
            transaction.setTransactionReference(
                    referenceGenerator.generateReference());
            transaction.setTransactionType(TransactionType.WITHDRAWAL);
            transaction.setStatus(TransactionStatus.SUCCESS);
            transaction.setAmount(request.getAmount());
            transaction.setSourceAccount(account);
            transaction.setDescription(request.getDescription());

            accountRepository.save(account);
            Transaction savedTransaction =
                    transactionRepository.save(transaction);

            transactionAuditService.logEvent(
                    savedTransaction,
                    "TRANSACTION_CREATED",
                    "Withdrawal transaction created");

            transactionAuditService.logEvent(
                    savedTransaction,
                    "TRANSACTION_COMPLETED",
                    "Withdrawal completed successfully");

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {

                            long durationMs =
                                    (System.nanoTime() - startTime) / 1_000_000;

                            log.info(
                                    "transaction_id={}, reference={}, account={}, thread={}, operation=WITHDRAWAL, result=SUCCESS, duration_ms={}",
                                    savedTransaction.getId(),
                                    savedTransaction.getTransactionReference(),
                                    maskAccountNumber(accountNumber),
                                    Thread.currentThread().getName(),
                                    durationMs
                            );
                        }
                    }
            );

            return new TransactionResponse(
                    savedTransaction.getId(),
                    savedTransaction.getTransactionReference(),
                    savedTransaction.getTransactionType(),
                    savedTransaction.getStatus(),
                    savedTransaction.getAmount(),
                    account.getAccountNumber(),
                    account.getBalance(),
                    savedTransaction.getDescription(),
                    savedTransaction.getCreatedAt()
            );

        } catch (RuntimeException exception) {

            long durationMs =
                    (System.nanoTime() - startTime) / 1_000_000;

            log.error(
                    "account={}, thread={}, operation=WITHDRAWAL, result=FAILED, error_category={}, duration_ms={}",
                    maskAccountNumber(accountNumber),
                    Thread.currentThread().getName(),
                    exception.getClass().getSimpleName(),
                    durationMs
            );

            throw exception;
        }
    }

    private String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.length() <= 4) {
            return "****";
        }

        return "****" + accountNumber.substring(accountNumber.length() - 4);
    }
}
