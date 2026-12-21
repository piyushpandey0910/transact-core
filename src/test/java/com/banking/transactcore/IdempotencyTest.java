
package com.banking.transactcore;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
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
class IdempotencyTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void testDepositIdempotency() throws Exception {

        String baseUrl = "http://localhost:" + port;
        String uniqueId = UUID.randomUUID().toString();

        // Step 1: Create customer
        String customerJson = """
                {
                    "fullName": "Idempotency Test Customer",
                    "email": "idempotency-%s@example.com",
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

        JsonNode customerData =
                objectMapper.readTree(customerResponse.body());

        long customerId = customerData.get("id").asLong();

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
                .get("accountNumber")
                .asText();

        // Step 3: First deposit with a new idempotency key
        String depositJson = """
                {
                    "accountNumber": "%s",
                    "amount": 100.00,
                    "description": "Idempotency test deposit"
                }
                """.formatted(accountNumber);

        String firstKey = "idempotency-first-" + uniqueId;

        HttpResponse<String> firstResponse = sendPost(
                baseUrl + "/api/transactions/deposit",
                depositJson,
                firstKey
        );

        assertEquals(201, firstResponse.statusCode(),
                "First deposit failed: " + firstResponse.body());

        JsonNode firstData =
                objectMapper.readTree(firstResponse.body());

        // Step 4: Repeat the same request with the same key
        HttpResponse<String> replayResponse = sendPost(
                baseUrl + "/api/transactions/deposit",
                depositJson,
                firstKey
        );

        assertEquals(200, replayResponse.statusCode(),
                "Duplicate request should return the stored response.");

        JsonNode replayData =
                objectMapper.readTree(replayResponse.body());

        assertEquals(
                firstData.get("id").asLong(),
                replayData.get("id").asLong(),
                "Replay must return the original transaction ID."
        );

        assertEquals(
                firstData.get("transactionReference").asText(),
                replayData.get("transactionReference").asText(),
                "Replay must return the original transaction reference."
        );

        assertEquals(
                firstData.get("updatedBalance").decimalValue(),
                replayData.get("updatedBalance").decimalValue(),
                "Replay must return the original balance."
        );

        // Step 5: Reuse the same key with a different amount
        String changedDepositJson = """
                {
                    "accountNumber": "%s",
                    "amount": 150.00,
                    "description": "Changed idempotency payload"
                }
                """.formatted(accountNumber);

        HttpResponse<String> conflictResponse = sendPost(
                baseUrl + "/api/transactions/deposit",
                changedDepositJson,
                firstKey
        );

        assertEquals(409, conflictResponse.statusCode(),
                "Same key with a different payload must return HTTP 409.");

        // Step 6: Use two different keys with the same payload
        String secondKey = "idempotency-second-" + uniqueId;
        String thirdKey = "idempotency-third-" + uniqueId;

        HttpResponse<String> secondResponse = sendPost(
                baseUrl + "/api/transactions/deposit",
                depositJson,
                secondKey
        );

        HttpResponse<String> thirdResponse = sendPost(
                baseUrl + "/api/transactions/deposit",
                depositJson,
                thirdKey
        );

        assertEquals(201, secondResponse.statusCode(),
                "Deposit with second key failed: " + secondResponse.body());

        assertEquals(201, thirdResponse.statusCode(),
                "Deposit with third key failed: " + thirdResponse.body());

        JsonNode secondData =
                objectMapper.readTree(secondResponse.body());

        JsonNode thirdData =
                objectMapper.readTree(thirdResponse.body());

        assertNotEquals(
                secondData.get("id").asLong(),
                thirdData.get("id").asLong(),
                "Different keys must create separate transactions."
        );

        assertEquals(
                0,
                new java.math.BigDecimal("300.00")
                        .compareTo(thirdData.get("updatedBalance").decimalValue()),
                "Expected balance is 300 after three actual deposits."
        );

        System.out.println("Idempotency test passed.");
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
