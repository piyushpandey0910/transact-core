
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrencyTest {

    @LocalServerPort
    private int port;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void testConcurrentWithdrawals() throws Exception {

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        String baseUrl = "http://localhost:" + port;
        String uniqueId = UUID.randomUUID().toString();

        // Step 1: Create a new customer
        String customerJson = """
                {
                    "fullName": "Concurrency Test Customer",
                    "email": "concurrency-%s@example.com",
                    "phoneNumber": "9876543210"
                }
                """.formatted(uniqueId);

        HttpResponse<String> customerResponse = sendPost(
                client,
                baseUrl + "/api/customers",
                customerJson,
                null
        );

        assertEquals(201, customerResponse.statusCode(),
                "Customer creation failed: " + customerResponse.body());

        JsonNode customerData =
                objectMapper.readTree(customerResponse.body());

        long customerId = customerData.get("id").asLong();

        // Step 2: Create a new savings account
        String accountJson = """
                {
                    "customerId": %d,
                    "accountType": "SAVINGS"
                }
                """.formatted(customerId);

        HttpResponse<String> accountResponse = sendPost(
                client,
                baseUrl + "/api/accounts",
                accountJson,
                null
        );

        assertEquals(201, accountResponse.statusCode(),
                "Account creation failed: " + accountResponse.body());

        JsonNode accountData =
                objectMapper.readTree(accountResponse.body());

        String accountNumber =
                accountData.get("accountNumber").asText();

        // Step 3: Deposit ₹10,000
        String depositJson = """
                {
                    "accountNumber": "%s",
                    "amount": 10000.00,
                    "description": "Concurrency test initial balance"
                }
                """.formatted(accountNumber);

        HttpResponse<String> depositResponse = sendPost(
                client,
                baseUrl + "/api/transactions/deposit",
                depositJson,
                "concurrency-deposit-" + uniqueId
        );

        assertEquals(201, depositResponse.statusCode(),
                "Initial deposit failed: " + depositResponse.body());

        // Step 4: Prepare two simultaneous withdrawals
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            Future<HttpResponse<String>> withdrawalA = executor.submit(() -> {
                startSignal.await();

                String json = """
                        {
                            "accountNumber": "%s",
                            "amount": 7000.00,
                            "description": "Concurrent withdrawal A"
                        }
                        """.formatted(accountNumber);

                return sendPost(
                        client,
                        baseUrl + "/api/transactions/withdraw",
                        json,
                        "concurrency-withdraw-A-" + uniqueId
                );
            });

            Future<HttpResponse<String>> withdrawalB = executor.submit(() -> {
                startSignal.await();

                String json = """
                        {
                            "accountNumber": "%s",
                            "amount": 5000.00,
                            "description": "Concurrent withdrawal B"
                        }
                        """.formatted(accountNumber);

                return sendPost(
                        client,
                        baseUrl + "/api/transactions/withdraw",
                        json,
                        "concurrency-withdraw-B-" + uniqueId
                );
            });

            // Release both requests together
            startSignal.countDown();

            HttpResponse<String> responseA = withdrawalA.get();
            HttpResponse<String> responseB = withdrawalB.get();

            System.out.println("Withdrawal A: "
                    + responseA.statusCode() + " " + responseA.body());

            System.out.println("Withdrawal B: "
                    + responseB.statusCode() + " " + responseB.body());

            // Step 5: Verify exactly one withdrawal succeeded
            int successCount = 0;
            int failureCount = 0;

            if (responseA.statusCode() == 201) {
                successCount++;
            } else if (responseA.statusCode() == 400) {
                failureCount++;
            }

            if (responseB.statusCode() == 201) {
                successCount++;
            } else if (responseB.statusCode() == 400) {
                failureCount++;
            }

            assertEquals(1, successCount,
                    "Exactly one withdrawal must succeed.");

            assertEquals(1, failureCount,
                    "Exactly one withdrawal must fail.");

            // Step 6: Fetch the final account balance
            HttpRequest balanceRequest = HttpRequest.newBuilder()
                    .uri(URI.create(
                            baseUrl + "/api/accounts/number/" + accountNumber))
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();

            HttpResponse<String> balanceResponse = client.send(
                    balanceRequest,
                    HttpResponse.BodyHandlers.ofString()
            );

            assertEquals(200, balanceResponse.statusCode(),
                    "Could not fetch final account balance.");

            JsonNode balanceData =
                    objectMapper.readTree(balanceResponse.body());

            BigDecimal finalBalance =
                    balanceData.get("balance").decimalValue();

            System.out.println("Final account balance: ₹" + finalBalance);

            // Only two valid final balances are possible
            assertTrue(
                    finalBalance.compareTo(new BigDecimal("3000.00")) == 0
                            || finalBalance.compareTo(new BigDecimal("5000.00")) == 0,
                    "Unexpected final balance: " + finalBalance
            );

            assertTrue(
                    finalBalance.compareTo(BigDecimal.ZERO) >= 0,
                    "Account balance must never become negative."
            );

            System.out.println("Concurrency test passed.");

        } finally {
            executor.shutdownNow();
        }
    }

    private HttpResponse<String> sendPost(
            HttpClient client,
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
