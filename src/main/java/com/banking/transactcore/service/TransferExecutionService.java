
package com.banking.transactcore.service;

import com.banking.transactcore.dto.TransactionResponse;
import com.banking.transactcore.dto.TransferRequest;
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

import java.util.List;

@Service
public class TransferExecutionService {

    private static final Logger log =
            LoggerFactory.getLogger(TransferExecutionService.class);

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionReferenceGenerator referenceGenerator;
    private final TransactionAuditService transactionAuditService;

    public TransferExecutionService(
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
    public TransactionResponse executeTransfer(TransferRequest request) {

        long startTime = System.nanoTime();

        String sourceNumber = request.getSourceAccountNumber();
        String destinationNumber = request.getDestinationAccountNumber();

        try {
            if (sourceNumber.equals(destinationNumber)) {
                throw new IllegalArgumentException(
                        "Source and destination accounts cannot be the same");
            }

            List<String> accountNumbers = List.of(
                    sourceNumber,
                    destinationNumber
            );

            List<Account> accounts =
                    accountRepository.findAccountsForTransfer(accountNumbers);

            if (accounts.size() != 2) {
                throw new AccountNotFoundException(
                        "One or both accounts were not found");
            }

            Account sourceAccount = accounts.stream()
                    .filter(account ->
                            account.getAccountNumber().equals(sourceNumber))
                    .findFirst()
                    .orElseThrow(() -> new AccountNotFoundException(
                            "Source account not found"));

            Account destinationAccount = accounts.stream()
                    .filter(account ->
                            account.getAccountNumber().equals(destinationNumber))
                    .findFirst()
                    .orElseThrow(() -> new AccountNotFoundException(
                            "Destination account not found"));

            if (sourceAccount.getBalance().compareTo(request.getAmount()) < 0) {
                throw new InsufficientBalanceException(
                        "Insufficient balance in source account. Available balance: "
                                + sourceAccount.getBalance());
            }

            sourceAccount.setBalance(
                    sourceAccount.getBalance().subtract(request.getAmount()));

            destinationAccount.setBalance(
                    destinationAccount.getBalance().add(request.getAmount()));

            Transaction transaction = new Transaction();
            transaction.setTransactionReference(
                    referenceGenerator.generateReference());
            transaction.setTransactionType(TransactionType.TRANSFER);
            transaction.setStatus(TransactionStatus.SUCCESS);
            transaction.setAmount(request.getAmount());
            transaction.setSourceAccount(sourceAccount);
            transaction.setDestinationAccount(destinationAccount);
            transaction.setDescription(request.getDescription());

            accountRepository.save(sourceAccount);
            accountRepository.save(destinationAccount);

            Transaction savedTransaction =
                    transactionRepository.save(transaction);

            transactionAuditService.logEvent(
                    savedTransaction,
                    "TRANSACTION_CREATED",
                    "Transfer transaction created"
            );

            transactionAuditService.logEvent(
                    savedTransaction,
                    "TRANSACTION_COMPLETED",
                    "Transfer completed successfully"
            );

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {

                            long durationMs =
                                    (System.nanoTime() - startTime) / 1_000_000;

                            log.info(
                                    "transaction_id={}, reference={}, source_account={}, destination_account={}, thread={}, operation=TRANSFER, result=SUCCESS, duration_ms={}",
                                    savedTransaction.getId(),
                                    savedTransaction.getTransactionReference(),
                                    maskAccountNumber(sourceNumber),
                                    maskAccountNumber(destinationNumber),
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
                    sourceAccount.getAccountNumber(),
                    sourceAccount.getBalance(),
                    savedTransaction.getDescription(),
                    savedTransaction.getCreatedAt()
            );

        } catch (RuntimeException exception) {

            long durationMs =
                    (System.nanoTime() - startTime) / 1_000_000;

            log.error(
                    "source_account={}, destination_account={}, thread={}, operation=TRANSFER, result=FAILED, error_category={}, duration_ms={}",
                    maskAccountNumber(sourceNumber),
                    maskAccountNumber(destinationNumber),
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
