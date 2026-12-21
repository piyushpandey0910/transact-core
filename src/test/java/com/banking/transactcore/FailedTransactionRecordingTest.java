
package com.banking.transactcore;

import com.banking.transactcore.entity.FailedTransaction;
import com.banking.transactcore.repository.FailedTransactionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FailedTransactionRecordingTest {

    @LocalServerPort
    private int port;

    @Autowired
    private FailedTransactionRepository failedTransactionRepository;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void insufficientBalanceWithdrawalShouldCreateFailedTransaction()
            throws Exception {

        String baseUrl = "http://localhost:" + port;
        String uniqueId = UUID.randomUUID().toString();

        // Record the existing number of failed transactions
        long countBefore = failedTransactionRepository.count();

        // Step 1: Create customer
        String customerJson = """
                {
                    "fullName": "Failed Record Test Customer",
                    "email": "failed-record-%s@example.com",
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

        long customerId = objectMapper
                .readTree(customerResponse.body())
                .get("id").asLong();

        // Step 2: Create savings account
        String accountJson = """
                {
                    "customerId": %d,
                    "accountType": "SAVINGS"
                }
                """.formatted(customerId);

        HttpResponse<String> accountResponse = sendPost(
                baseUrl + "/api/accounts",
                accountJson,
                null
        );

        assertEquals(201, accountResponse.statusCode(),
                "Account creation failed: " + accountResponse.body());

        String accountNumber = objectMapper
                .readTree(accountResponse.body())
                .get("accountNumber").asText();

        // Step 3: Attempt withdrawal without sufficient balance
        String withdrawalJson = """
                {
                    "accountNumber": "%s",
                    "amount": 500.00,
                    "description": "Failed transaction recording test"
                }
                """.formatted(accountNumber);

        HttpResponse<String> withdrawalResponse = sendPost(
                baseUrl + "/api/transactions/withdraw",
                withdrawalJson,
                "failed-record-" + uniqueId
        );

        assertEquals(400, withdrawalResponse.statusCode(),
                "Withdrawal should fail due to insufficient balance.");

        // Step 4: Verify a failed transaction was persisted
        long countAfter = failedTransactionRepository.count();

        assertEquals(
                countBefore + 1,
                countAfter,
                "Exactly one failed transaction should be recorded."
        );

        boolean failureReasonExists =
                failedTransactionRepository.findAll()
                        .stream()
                        .anyMatch(failedTransaction ->
                                "INSUFFICIENT_BALANCE".equals(
                                        failedTransaction.getFailureReason()));

        assertTrue(
                failureReasonExists,
                "INSUFFICIENT_BALANCE should be stored as the failure reason."
        );

        System.out.println("Failed transaction recording test passed.");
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
