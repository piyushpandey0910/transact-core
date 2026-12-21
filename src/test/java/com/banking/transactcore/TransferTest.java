
package com.banking.transactcore;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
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
class TransferTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void successfulTransferShouldDebitAndCreditCorrectAccounts()
            throws Exception {

        String baseUrl = "http://localhost:" + port;
        String uniqueId = UUID.randomUUID().toString();

        // Step 1: Create customer
        String customerJson = """
                {
                    "fullName": "Transfer Test Customer",
                    "email": "transfer-%s@example.com",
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

        assertEquals(201, sourceResponse.statusCode(),
                "Source account creation failed: " + sourceResponse.body());

        String sourceAccountNumber = objectMapper
                .readTree(sourceResponse.body())
                .get("accountNumber").asText();

        HttpResponse<String> destinationResponse = sendPost(
                baseUrl + "/api/accounts",
                accountJson,
                null
        );

        assertEquals(201, destinationResponse.statusCode(),
                "Destination account creation failed: " + destinationResponse.body());

        String destinationAccountNumber = objectMapper
                .readTree(destinationResponse.body())
                .get("accountNumber").asText();

        // Step 3: Deposit ₹1,000 into source account
        String depositJson = """
                {
                    "accountNumber": "%s",
                    "amount": 1000.00,
                    "description": "Initial transfer test deposit"
                }
                """.formatted(sourceAccountNumber);

        HttpResponse<String> depositResponse = sendPost(
                baseUrl + "/api/transactions/deposit",
                depositJson,
                "transfer-deposit-" + uniqueId
        );

        assertEquals(201, depositResponse.statusCode(),
                "Initial deposit failed: " + depositResponse.body());

        // Step 4: Transfer ₹400
        String transferJson = """
                {
                    "sourceAccountNumber": "%s",
                    "destinationAccountNumber": "%s",
                    "amount": 400.00,
                    "description": "Transfer correctness test"
                }
                """.formatted(sourceAccountNumber, destinationAccountNumber);

        HttpResponse<String> transferResponse = sendPost(
                baseUrl + "/api/transactions/transfer",
                transferJson,
                "transfer-" + uniqueId
        );

        assertEquals(201, transferResponse.statusCode(),
                "Transfer failed: " + transferResponse.body());

        // Step 5: Retrieve both accounts
        JsonNode sourceData = objectMapper.readTree(
                sendGet(baseUrl + "/api/accounts/number/" + sourceAccountNumber)
                        .body()
        );

        JsonNode destinationData = objectMapper.readTree(
                sendGet(baseUrl + "/api/accounts/number/" + destinationAccountNumber)
                        .body()
        );

        BigDecimal sourceBalance =
                sourceData.get("balance").decimalValue();

        BigDecimal destinationBalance =
                destinationData.get("balance").decimalValue();

        // Step 6: Verify debit and credit
        assertEquals(
                0,
                new BigDecimal("600.00").compareTo(sourceBalance),
                "Source account should have ₹600 remaining."
        );

        assertEquals(
                0,
                new BigDecimal("400.00").compareTo(destinationBalance),
                "Destination account should receive ₹400."
        );

        System.out.println("Transfer correctness test passed.");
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

    private HttpResponse<String> sendGet(String url) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }
}
