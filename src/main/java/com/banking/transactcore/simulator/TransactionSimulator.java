
package com.banking.transactcore.simulator;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.TimeUnit;
import java.util.UUID;

public class TransactionSimulator {

    public static void main(String[] args) throws InterruptedException {

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        AtomicInteger completedCount = new AtomicInteger(0);

        long startTime = System.nanoTime();

        int totalTransactions = 50001;
        int numberOfThreads = 10;

        String accountNumber = "237846495568";

        ExecutorService executorService =
                Executors.newFixedThreadPool(numberOfThreads);

        HttpClient httpClient = HttpClient.newHttpClient();

        System.out.println("Transaction Simulator Started");

        String runId = UUID.randomUUID().toString();

        System.out.println("Simulation Run ID: " + runId);

        for (int i = 1; i <= totalTransactions; i++) {

            int transactionId = i;

            executorService.submit(() -> {

                try {
                    String requestBody = """
                            {
                                "accountNumber": "%s",
                                "amount": 10
                            }
                            """.formatted(accountNumber);

                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create(
                                    "http://localhost:8080/api/transactions/deposit"))
                            .header("Content-Type", "application/json")
                            .header("Idempotency-Key",
                                    "simulator-deposit-" + runId + "-" + transactionId)
                            .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                            .build();

                    HttpResponse<String> response = httpClient.send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

                    if (response.statusCode() >= 200 && response.statusCode() < 300) {
                        successCount.incrementAndGet();
                    } else {
                        failureCount.incrementAndGet();
                    }

                    if (transactionId % 5000 == 0) {
                        System.out.println(
                                "Submitted transaction: " + transactionId
                        );
                    }

                } catch (Exception exception) {
                    System.out.println(
                            "Transaction " + transactionId
                                    + " failed: " + exception.getMessage()
                    );
                    failureCount.incrementAndGet();
                }
                int completed = completedCount.incrementAndGet();

                if (completed % 5000 == 0) {
                    System.out.println("Completed requests: " + completed);
                }
            });
        }

        executorService.shutdown();

        boolean completed = executorService.awaitTermination(
                1, TimeUnit.HOURS
        );

        if (!completed) {
            executorService.shutdownNow();
            System.out.println("Simulation timed out. Some requests may not have completed.");
            return;
        }

        long endTime = System.nanoTime();
        long totalTime = (endTime - startTime) / 1_000_000;

        System.out.println("\n========== SIMULATION RESULTS ==========");
        System.out.println("Total Transactions: " + totalTransactions);
        System.out.println("Successful Transactions: " + successCount.get());
        System.out.println("Failed Transactions: " + failureCount.get());
        double successRate =
                (successCount.get() * 100.0) / completedCount.get();

        System.out.println("Success Rate: " + successRate + "%");
        System.out.println("Completed Requests: " + completedCount.get());
        System.out.println("Execution Time: " + totalTime + " ms");

        if (completed) {
            double tps = successCount.get() / (totalTime / 1000.0);
            System.out.println("Successful Transactions Per Second: " + tps);
        } else {
            System.out.println("Simulation timed out.");
        }
    }
}
