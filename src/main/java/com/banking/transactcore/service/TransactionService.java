package com.banking.transactcore.service;

import com.banking.transactcore.dto.DepositRequest;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.banking.transactcore.dto.TransferRequest;
import com.banking.transactcore.dto.TransactionHistoryResponse;
import com.banking.transactcore.exception.TransactionNotFoundException;
import com.banking.transactcore.service.FailedTransactionService;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionReferenceGenerator referenceGenerator;
    private final TransactionAuditService transactionAuditService;
    private final FailedTransactionService failedTransactionService;
    private final WithdrawalExecutionService withdrawalExecutionService;
    private final TransferExecutionService transferExecutionService;

    public TransactionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionReferenceGenerator referenceGenerator,
            TransactionAuditService transactionAuditService,
            FailedTransactionService failedTransactionService,
            WithdrawalExecutionService withdrawalExecutionService,
            TransferExecutionService transferExecutionService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.referenceGenerator = referenceGenerator;
        this.transactionAuditService = transactionAuditService;
        this.failedTransactionService = failedTransactionService;
        this.withdrawalExecutionService = withdrawalExecutionService;
        this.transferExecutionService = transferExecutionService;
    }

    @Transactional
    public TransactionResponse deposit(DepositRequest request) {

        Account account = accountRepository.findByAccountNumberForUpdate(request.getAccountNumber())
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found with number: " + request.getAccountNumber()));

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
    }

    public TransactionResponse withdraw(WithdrawalRequest request) {

        try {
            return withdrawalExecutionService.executeWithdrawal(request);

        } catch (InsufficientBalanceException exception) {

            Account account = accountRepository.findByAccountNumber(
                            request.getAccountNumber())
                    .orElseThrow(() -> new AccountNotFoundException(
                            "Account not found with number: " + request.getAccountNumber()));

            Transaction failedTransaction = new Transaction();
            failedTransaction.setTransactionReference(referenceGenerator.generateReference());
            failedTransaction.setTransactionType(TransactionType.WITHDRAWAL);
            failedTransaction.setStatus(TransactionStatus.FAILED);
            failedTransaction.setAmount(request.getAmount());
            failedTransaction.setSourceAccount(account);
            failedTransaction.setDescription(request.getDescription());

            String details = "Withdrawal failed. Available balance: " + account.getBalance()
                    + ", requested amount: " + request.getAmount();

            failedTransactionService.recordFailure(
                    failedTransaction,
                    "INSUFFICIENT_BALANCE",
                    details
            );

            throw new InsufficientBalanceException(
                    "Insufficient balance. Available balance: " + account.getBalance());
        }
    }

    public TransactionResponse transfer(TransferRequest request) {

        try {
            return transferExecutionService.executeTransfer(request);

        } catch (InsufficientBalanceException exception) {

            Account sourceAccount = accountRepository.findByAccountNumber(
                            request.getSourceAccountNumber())
                    .orElseThrow(() -> new AccountNotFoundException(
                            "Source account not found"));

            Account destinationAccount = accountRepository.findByAccountNumber(
                            request.getDestinationAccountNumber())
                    .orElseThrow(() -> new AccountNotFoundException(
                            "Destination account not found"));

            Transaction failedTransaction = new Transaction();

            failedTransaction.setTransactionReference(
                    referenceGenerator.generateReference());
            failedTransaction.setTransactionType(TransactionType.TRANSFER);
            failedTransaction.setStatus(TransactionStatus.FAILED);
            failedTransaction.setAmount(request.getAmount());
            failedTransaction.setSourceAccount(sourceAccount);
            failedTransaction.setDestinationAccount(destinationAccount);
            failedTransaction.setDescription(request.getDescription());

            String details = "Transfer failed. Available balance: "
                    + sourceAccount.getBalance()
                    + ", requested amount: " + request.getAmount();

            failedTransactionService.recordFailure(
                    failedTransaction,
                    "INSUFFICIENT_BALANCE",
                    details
            );

            throw new InsufficientBalanceException(
                    "Insufficient balance in source account. Available balance: "
                            + sourceAccount.getBalance());
        }
    }

    @Transactional(readOnly = true)
    public List<TransactionHistoryResponse> getAccountTransactionHistory(String accountNumber) {

        if (!accountRepository.existsByAccountNumber(accountNumber)) {
            throw new AccountNotFoundException("Account not found with number: " + accountNumber);
        }

        List<Transaction> transactions = transactionRepository.findAccountTransactions(accountNumber);

        return transactions.stream()
                .map(this::convertToHistoryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TransactionHistoryResponse getTransactionByReference(String transactionReference) {

        Transaction transaction = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found with reference: " + transactionReference));

        return convertToHistoryResponse(transaction);
    }

    private TransactionHistoryResponse convertToHistoryResponse(Transaction transaction) {

        String sourceAccountNumber = transaction.getSourceAccount() != null
                ? transaction.getSourceAccount().getAccountNumber()
                : null;

        String destinationAccountNumber = transaction.getDestinationAccount() != null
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
}