package com.banking.transactcore;

import com.banking.transactcore.entity.FailedTransaction;
import com.banking.transactcore.repository.FailedTransactionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FailedTransferTest {

    @LocalServerPort
    private int port;

    @Autowired
    private FailedTransactionRepository failedTransactionRepository;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void failedTransferShouldNotChangeBalancesAndShouldBeRecorded()
            throws Exception {

        String baseUrl = "http://localhost:" + port;
        String uniqueId = UUID.randomUUID().toString();

        long failedCountBefore = failedTransactionRepository.count();

        // Step 1: Create customer
        String customerJson = """
                {
                    "fullName": "Failed Transfer Test",
                    "email": "failed-transfer-%s@example.com",
                    "phoneNumber": "9876543210"
                }
                """.formatted(uniqueId);

        HttpResponse<String> customerResponse = sendPost(
                baseUrl + "/api/customers",
                customerJson,
                null
        );

        assertEquals(201, customerResponse.statusCode(),
                "Customer creation failed: " + customerResponse.body());

        long customerId = objectMapper.readTree(customerResponse.body())
                .get("id").asLong();

        // Step 2: Create source and destination accounts
        String accountJson = """
                {
                    "customerId": %d,
                    "accountType": "SAVINGS"
                }
                """.formatted(customerId);

        HttpResponse<String> sourceResponse = sendPost(
                baseUrl + "/api/accounts",
                accountJson,
                null
        );

        HttpResponse<String> destinationResponse = sendPost(
                baseUrl + "/api/accounts",
                accountJson,
                null
        );

        assertEquals(201, sourceResponse.statusCode(),
                "Source account creation failed: " + sourceResponse.body());

        assertEquals(201, destinationResponse.statusCode(),
                "Destination account creation failed: " + destinationResponse.body());

        String sourceNumber = objectMapper
                .readTree(sourceResponse.body())
                .get("accountNumber").asText();

        String destinationNumber = objectMapper
                .readTree(destinationResponse.body())
                .get("accountNumber").asText();

        // Step 3: Deposit ₹100 into source account
        String depositJson = """
                {
                    "accountNumber": "%s",
                    "amount": 100.00,
                    "description": "Initial deposit"
                }
                """.formatted(sourceNumber);

        HttpResponse<String> depositResponse = sendPost(
                baseUrl + "/api/transactions/deposit",
                depositJson,
                "failed-transfer-deposit-" + uniqueId
        );

        assertEquals(201, depositResponse.statusCode(),
                "Initial deposit failed: " + depositResponse.body());

        // Step 4: Record balances before failed transfer
        BigDecimal sourceBefore = getBalance(baseUrl, sourceNumber);
        BigDecimal destinationBefore = getBalance(baseUrl, destinationNumber);

        // Step 5: Attempt to transfer ₹500 when only ₹100 is available
        String transferJson = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 500.00,
                    "description": "Failed transfer test"
                }
                """.formatted(sourceNumber, destinationNumber);

        HttpResponse<String> transferResponse = sendPost(
                baseUrl + "/api/transactions/transfer",
                transferJson,
                "failed-transfer-" + uniqueId
        );

        assertEquals(400, transferResponse.statusCode(),
                "Insufficient-balance transfer should return HTTP 400: "
                        + transferResponse.body());

        // Step 6: Verify neither account balance changed
        BigDecimal sourceAfter = getBalance(baseUrl, sourceNumber);
        BigDecimal destinationAfter = getBalance(baseUrl, destinationNumber);

        assertEquals(
                0,
                sourceBefore.compareTo(sourceAfter),
                "Source balance must remain unchanged."
        );

        assertEquals(
                0,
                destinationBefore.compareTo(destinationAfter),
                "Destination balance must remain unchanged."
        );

        // Step 7: Verify exactly one failed transaction was persisted
        assertEquals(
                failedCountBefore + 1,
                failedTransactionRepository.count(),
                "Exactly one failed transaction should be recorded."
        );

        boolean failedTransferExists =
                failedTransactionRepository
                        .findWithTransactionByFailureReason(
                                "INSUFFICIENT_BALANCE")
                        .stream()
                        .anyMatch(failed -> isExpectedFailedTransfer(
                                failed,
                                sourceNumber,
                                destinationNumber
                        ));

        assertTrue(
                failedTransferExists,
                "A failed TRANSFER record with INSUFFICIENT_BALANCE "
                        + "should exist."
        );
    }

    private boolean isExpectedFailedTransfer(
            FailedTransaction failed,
            String sourceNumber,
            String destinationNumber) {

        if (!"INSUFFICIENT_BALANCE".equals(failed.getFailureReason())) {
            return false;
        }

        if (failed.getTransaction() == null) {
            return false;
        }

        var transaction = failed.getTransaction();

        return transaction.getTransactionType().name().equals("TRANSFER")
                && transaction.getStatus().name().equals("FAILED")
                && transaction.getSourceAccount() != null
                && transaction.getDestinationAccount() != null
                && sourceNumber.equals(
                transaction.getSourceAccount().getAccountNumber())
                && destinationNumber.equals(
                transaction.getDestinationAccount().getAccountNumber());
    }

    private BigDecimal getBalance(String baseUrl, String accountNumber)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        baseUrl + "/api/accounts/number/" + accountNumber))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(200, response.statusCode(),
                "Account balance request failed: " + response.body());

        return objectMapper.readTree(response.body())
                .get("balance").decimalValue();
    }

    private HttpResponse<String> sendPost(
            String url,
            String json,
            String idempotencyKey) throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));

        if (idempotencyKey != null) {
            builder.header("Idempotency-Key", idempotencyKey);
        }

        return client.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }
}
