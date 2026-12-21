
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
class InsufficientBalanceTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void withdrawalWithInsufficientBalanceShouldFail() throws Exception {

        String baseUrl = "http://localhost:" + port;
        String uniqueId = UUID.randomUUID().toString();

        // Step 1: Create customer
        String customerJson = """
                {
                    "fullName": "Insufficient Balance Test",
                    "email": "insufficient-%s@example.com",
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

        // Step 2: Create savings account (initial balance is zero)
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

        // Step 3: Attempt withdrawal without sufficient balance
        String withdrawalJson = """
                {
                    "accountNumber": "%s",
                    "amount": 500.00,
                    "description": "Insufficient balance test"
                }
                """.formatted(accountNumber);

        HttpResponse<String> withdrawalResponse = sendPost(
                baseUrl + "/api/transactions/withdraw",
                withdrawalJson,
                "insufficient-" + uniqueId
        );

        // Step 4: Verify failure response
        assertEquals(400, withdrawalResponse.statusCode(),
                "Insufficient balance should return HTTP 400.");

        JsonNode errorData =
                objectMapper.readTree(withdrawalResponse.body());

        assertEquals(400, errorData.get("status").asInt());
        assertEquals("Bad Request", errorData.get("error").asText());

        assertTrue(
                errorData.get("message").asText()
                        .toLowerCase().contains("insufficient"),
                "Response should explain insufficient balance."
        );

        System.out.println("Insufficient balance test passed.");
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
