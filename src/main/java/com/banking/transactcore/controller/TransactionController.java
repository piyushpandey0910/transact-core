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

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final IdempotencyService idempotencyService;

    public TransactionController(TransactionService transactionService, IdempotencyService idempotencyService) {
        this.transactionService = transactionService;
        this.idempotencyService = idempotencyService;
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
        String requestHash = idempotencyService.generateRequestHash(requestData);

        IdempotencyRecord existing =
                idempotencyService.getExistingRecord(idempotencyKey);

        if (existing != null) {

            if (!existing.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(
                        "Idempotency key already used with different request data");
            }

            if ("COMPLETED".equals(existing.getStatus())) {
                TransactionResponse storedResponse =
                        idempotencyService.getStoredResponse(
                                existing, TransactionResponse.class);

                return ResponseEntity.ok(storedResponse);
            }

            throw new IdempotencyConflictException(
                    "Request is already being processed");
        }

        IdempotencyRecord reservedRecord;

        try {
            reservedRecord = idempotencyService.reserveKey(
                    idempotencyKey,
                    requestHash
            );
        } catch (Exception exception) {

            if (idempotencyService.isDuplicateKey(exception)) {

                IdempotencyRecord duplicate =
                        idempotencyService.getExistingRecord(idempotencyKey);

                if (duplicate != null) {

                    if (!duplicate.getRequestHash().equals(requestHash)) {
                        throw new IdempotencyConflictException(
                                "Idempotency key already used with different request data");
                    }

                    if ("COMPLETED".equals(duplicate.getStatus())) {
                        TransactionResponse storedResponse =
                                idempotencyService.getStoredResponse(
                                        duplicate,
                                        TransactionResponse.class
                                );

                        return ResponseEntity.ok(storedResponse);
                    }

                    throw new IdempotencyConflictException(
                            "Request is already being processed");
                }
            }
            throw exception;
        }

        TransactionResponse response = transactionService.deposit(request);

        idempotencyService.completeRequest(reservedRecord.getId(), response);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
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
        String requestHash = idempotencyService.generateRequestHash(requestData);

        IdempotencyRecord existing =
                idempotencyService.getExistingRecord(idempotencyKey);

        if (existing != null) {

            if (!existing.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(
                        "Idempotency key already used with different request data");
            }

            if ("COMPLETED".equals(existing.getStatus())) {
                TransactionResponse storedResponse =
                        idempotencyService.getStoredResponse(
                                existing, TransactionResponse.class);

                return ResponseEntity.ok(storedResponse);
            }

            throw new IdempotencyConflictException(
                    "Request is already being processed");
        }

        IdempotencyRecord reservedRecord;

        try {
            reservedRecord = idempotencyService.reserveKey(
                    idempotencyKey,
                    requestHash
            );

        } catch (Exception exception) {

            if (idempotencyService.isDuplicateKey(exception)) {

                IdempotencyRecord duplicate =
                        idempotencyService.getExistingRecord(idempotencyKey);

                if (duplicate != null) {

                    if (!duplicate.getRequestHash().equals(requestHash)) {
                        throw new IdempotencyConflictException(
                                "Idempotency key already used with different request data");
                    }

                    if ("COMPLETED".equals(duplicate.getStatus())) {

                        TransactionResponse storedResponse =
                                idempotencyService.getStoredResponse(
                                        duplicate,
                                        TransactionResponse.class
                                );

                        return ResponseEntity.ok(storedResponse);
                    }

                    throw new IdempotencyConflictException(
                            "Request is already being processed");
                }
            }

            throw exception;
        }

        TransactionResponse response = transactionService.withdraw(request);

        idempotencyService.completeRequest(reservedRecord.getId(), response);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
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

        String requestHash = idempotencyService.generateRequestHash(requestData);

        IdempotencyRecord existing =
                idempotencyService.getExistingRecord(idempotencyKey);

        if (existing != null) {

            if (!existing.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(
                        "Idempotency key already used with different request data");
            }

            if ("COMPLETED".equals(existing.getStatus())) {
                TransactionResponse storedResponse =
                        idempotencyService.getStoredResponse(
                                existing, TransactionResponse.class);

                return ResponseEntity.ok(storedResponse);
            }

            throw new IdempotencyConflictException(
                    "Request is already being processed");
        }

        IdempotencyRecord reservedRecord;

        try {
            reservedRecord = idempotencyService.reserveKey(
                    idempotencyKey,
                    requestHash
            );

        } catch (Exception exception) {

            if (idempotencyService.isDuplicateKey(exception)) {

                IdempotencyRecord duplicate =
                        idempotencyService.getExistingRecord(idempotencyKey);

                if (duplicate != null) {

                    if (!duplicate.getRequestHash().equals(requestHash)) {
                        throw new IdempotencyConflictException(
                                "Idempotency key already used with different request data");
                    }

                    if ("COMPLETED".equals(duplicate.getStatus())) {

                        TransactionResponse storedResponse =
                                idempotencyService.getStoredResponse(
                                        duplicate,
                                        TransactionResponse.class
                                );

                        return ResponseEntity.ok(storedResponse);
                    }

                    throw new IdempotencyConflictException(
                            "Request is already being processed");
                }
            }

            throw exception;
        }

        TransactionResponse response = transactionService.transfer(request);

        idempotencyService.completeRequest(reservedRecord.getId(), response);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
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