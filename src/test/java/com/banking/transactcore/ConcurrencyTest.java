
package com.banking.transactcore;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrencyTest {

    private static final String ACCOUNT_NUMBER = "237846495568";

    @LocalServerPort
    private int port;

    @Test
    void testConcurrentWithdrawals() throws Exception {

        HttpClient client = HttpClient.newHttpClient();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            Future<HttpResponse<String>> requestA = executor.submit(() -> {
                startSignal.await();
                return sendWithdrawal(client, "Request A");
            });

            Future<HttpResponse<String>> requestB = executor.submit(() -> {
                startSignal.await();
                return sendWithdrawal(client, "Request B");
            });

            startSignal.countDown();

            HttpResponse<String> responseA = requestA.get();
            HttpResponse<String> responseB = requestB.get();

            System.out.println("Request A Status: " + responseA.statusCode());
            System.out.println("Request A Response: " + responseA.body());

            System.out.println("Request B Status: " + responseB.statusCode());
            System.out.println("Request B Response: " + responseB.body());

        } finally {
            executor.shutdown();
        }
    }

    private HttpResponse<String> sendWithdrawal(
            HttpClient client,
            String description) throws Exception {

        String json = """
                {
                    "accountNumber": "%s",
                    "amount": 800.00,
                    "description": "%s"
                }
                """.formatted(ACCOUNT_NUMBER, description);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + port
                                + "/api/transactions/withdraw"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString());
    }
}
