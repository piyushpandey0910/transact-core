
package com.banking.transactcore.service;

import com.banking.transactcore.dto.DepositRequest;
import com.banking.transactcore.dto.TransactionResponse;
import com.banking.transactcore.dto.WithdrawalRequest;
import com.banking.transactcore.dto.TransferRequest;
import com.banking.transactcore.dto.TransactionHistoryResponse;
import com.banking.transactcore.entity.Account;
import com.banking.transactcore.entity.Transaction;
import com.banking.transactcore.enums.TransactionStatus;
import com.banking.transactcore.enums.TransactionType;
import com.banking.transactcore.exception.AccountNotFoundException;
import com.banking.transactcore.exception.TransactionNotFoundException;
import com.banking.transactcore.repository.AccountRepository;
import com.banking.transactcore.repository.TransactionRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TransactionService {

    private static final Logger log =
            LoggerFactory.getLogger(TransactionService.class);

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionReferenceGenerator referenceGenerator;
    private final TransactionAuditService transactionAuditService;
    private final WithdrawalExecutionService withdrawalExecutionService;
    private final TransferExecutionService transferExecutionService;

    public TransactionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionReferenceGenerator referenceGenerator,
            TransactionAuditService transactionAuditService,
            WithdrawalExecutionService withdrawalExecutionService,
            TransferExecutionService transferExecutionService) {

        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.referenceGenerator = referenceGenerator;
        this.transactionAuditService = transactionAuditService;
        this.withdrawalExecutionService = withdrawalExecutionService;
        this.transferExecutionService = transferExecutionService;
    }

    @Transactional
    public TransactionResponse deposit(DepositRequest request) {

        long startTime = System.nanoTime();
        String accountNumber = request.getAccountNumber();

        try {
            Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                    .orElseThrow(() -> new AccountNotFoundException(
                            "Account not found with number: " + accountNumber));

            BigDecimal updatedBalance = account.getBalance().add(request.getAmount());
            account.setBalance(updatedBalance);

            Transaction transaction = new Transaction();
            transaction.setTransactionReference(referenceGenerator.generateReference());
            transaction.setTransactionType(TransactionType.DEPOSIT);
            transaction.setStatus(TransactionStatus.SUCCESS);
            transaction.setAmount(request.getAmount());
            transaction.setSourceAccount(account);
            transaction.setDescription(request.getDescription());

            accountRepository.save(account);
            Transaction savedTransaction = transactionRepository.save(transaction);

            transactionAuditService.logEvent(
                    savedTransaction,
                    "TRANSACTION_CREATED",
                    "Deposit transaction created"
            );

            transactionAuditService.logEvent(
                    savedTransaction,
                    "TRANSACTION_COMPLETED",
                    "Deposit completed successfully"
            );

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            long durationMs =
                                    (System.nanoTime() - startTime) / 1_000_000;

                            log.info(
                                    "transaction_id={}, reference={}, account={}, thread={}, operation=DEPOSIT, result=SUCCESS, duration_ms={}",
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
                    "account={}, thread={}, operation=DEPOSIT, result=FAILED, error_category={}, duration_ms={}",
                    maskAccountNumber(accountNumber),
                    Thread.currentThread().getName(),
                    exception.getClass().getSimpleName(),
                    durationMs
            );

            throw exception;
        }
    }

    public TransactionResponse withdraw(WithdrawalRequest request) {
        return withdrawalExecutionService.executeWithdrawal(request);
    }

    public TransactionResponse transfer(TransferRequest request) {
        return transferExecutionService.executeTransfer(request);
    }

    @Transactional(readOnly = true)
    public List<TransactionHistoryResponse> getAccountTransactionHistory(
            String accountNumber) {

        if (!accountRepository.existsByAccountNumber(accountNumber)) {
            throw new AccountNotFoundException(
                    "Account not found with number: " + accountNumber);
        }

        List<Transaction> transactions =
                transactionRepository.findAccountTransactions(accountNumber);

        return transactions.stream()
                .map(this::convertToHistoryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TransactionHistoryResponse getTransactionByReference(
            String transactionReference) {

        Transaction transaction =
                transactionRepository.findByTransactionReference(transactionReference)
                        .orElseThrow(() -> new TransactionNotFoundException(
                                "Transaction not found with reference: "
                                        + transactionReference));

        return convertToHistoryResponse(transaction);
    }

    private TransactionHistoryResponse convertToHistoryResponse(
            Transaction transaction) {

        String sourceAccountNumber =
                transaction.getSourceAccount() != null
                        ? transaction.getSourceAccount().getAccountNumber()
                        : null;

        String destinationAccountNumber =
                transaction.getDestinationAccount() != null
                        ? transaction.getDestinationAccount().getAccountNumber()
                        : null;

        return new TransactionHistoryResponse(
                transaction.getId(),
                transaction.getTransactionReference(),
                transaction.getTransactionType(),
                transaction.getStatus(),
                transaction.getAmount(),
                sourceAccountNumber,
                destinationAccountNumber,
                transaction.getDescription(),
                transaction.getCreatedAt()
        );
    }

    private String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.length() <= 4) {
            return "****";
        }

        return "****" + accountNumber.substring(accountNumber.length() - 4);
    }
}
