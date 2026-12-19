package com.banking.transactcore.controller;

import com.banking.transactcore.dto.DepositRequest;
import com.banking.transactcore.dto.TransactionResponse;
import com.banking.transactcore.dto.WithdrawalRequest;
import com.banking.transactcore.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.banking.transactcore.dto.TransferRequest;
import com.banking.transactcore.dto.TransactionHistoryResponse;
import java.util.List;
import com.banking.transactcore.entity.IdempotencyRecord;
import com.banking.transactcore.exception.IdempotencyConflictException;
import com.banking.transactcore.service.IdempotencyService;
import org.springframework.web.bind.annotation.RequestHeader;
import com.banking.transactcore.dto.IdempotentTransactionResult;
import com.banking.transactcore.service.IdempotentTransactionService;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final IdempotencyService idempotencyService;
    private final IdempotentTransactionService idempotentTransactionService;

    public TransactionController(TransactionService transactionService, IdempotencyService idempotencyService, IdempotentTransactionService idempotentTransactionService) {
        this.transactionService = transactionService;
        this.idempotencyService = idempotencyService;
        this.idempotentTransactionService = idempotentTransactionService;
    }

    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody DepositRequest request) {

        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {
            throw new IllegalArgumentException(
                    "Idempotency-Key must contain 1 to 100 characters");
        }

        String requestData = "DEPOSIT|" + request.getAccountNumber()
                + "|" + request.getAmount();

        String requestHash =
                idempotencyService.generateRequestHash(requestData);

        IdempotentTransactionResult result =
                idempotentTransactionService.deposit(
                        idempotencyKey,
                        requestHash,
                        request
                );

        if (result.replayed()) {
            return ResponseEntity.ok(result.response());
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(result.response());
    }

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody WithdrawalRequest request) {

        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {
            throw new IllegalArgumentException(
                    "Idempotency-Key must contain 1 to 100 characters");
        }

        String requestData = "WITHDRAW|" + request.getAccountNumber()
                + "|" + request.getAmount();

        String requestHash =
                idempotencyService.generateRequestHash(requestData);

        IdempotentTransactionResult result =
                idempotentTransactionService.withdraw(
                        idempotencyKey,
                        requestHash,
                        request
                );

        if (result.replayed()) {
            return ResponseEntity.ok(result.response());
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(result.response());
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {

        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {
            throw new IllegalArgumentException(
                    "Idempotency-Key must contain 1 to 100 characters");
        }

        String requestData = "TRANSFER|" + request.getSourceAccountNumber()
                + "|" + request.getDestinationAccountNumber()
                + "|" + request.getAmount();

        String requestHash =
                idempotencyService.generateRequestHash(requestData);

        IdempotentTransactionResult result =
                idempotentTransactionService.transfer(
                        idempotencyKey,
                        requestHash,
                        request
                );

        if (result.replayed()) {
            return ResponseEntity.ok(result.response());
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(result.response());
    }

    @GetMapping("/account/{accountNumber}/history")
    public ResponseEntity<List<TransactionHistoryResponse>> getAccountTransactionHistory(
            @PathVariable String accountNumber) {

        return ResponseEntity.ok(
                transactionService.getAccountTransactionHistory(accountNumber)
        );
    }

    @GetMapping("/reference/{transactionReference}")
    public ResponseEntity<TransactionHistoryResponse> getTransactionByReference(
            @PathVariable String transactionReference) {

        return ResponseEntity.ok(
                transactionService.getTransactionByReference(transactionReference)
        );
    }

    @GetMapping("/reference/{transactionReference}/status")
    public ResponseEntity<TransactionHistoryResponse> getTransactionStatus(
            @PathVariable String transactionReference) {

        return ResponseEntity.ok(
                transactionService.getTransactionByReference(transactionReference)
        );
    }
}