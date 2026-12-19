
package com.banking.transactcore.simulator;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class TransactionSimulator {

    public static void main(String[] args) throws InterruptedException {

        if (args.length != 3) {
            System.out.println(
                    "Usage: TransactionSimulator <accountNumber> <threads> <transactions>"
            );
            return;
        }

        String accountNumber = args[0];
        int numberOfThreads = Integer.parseInt(args[1]);
        int totalTransactions = Integer.parseInt(args[2]);

        if (numberOfThreads <= 0 || totalTransactions <= 0) {
            System.out.println("Threads and transactions must be positive.");
            return;
        }

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        AtomicInteger completedCount = new AtomicInteger(0);

        String runId = UUID.randomUUID().toString();

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        ExecutorService executorService = new ThreadPoolExecutor(
                numberOfThreads,
                numberOfThreads,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(numberOfThreads * 100),
                (task, executor) -> {
                    try {
                        if (executor.isShutdown()) {
                            throw new java.util.concurrent.RejectedExecutionException(
                                    "Executor is shut down"
                            );
                        }

                        executor.getQueue().put(task);

                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();

                        throw new java.util.concurrent.RejectedExecutionException(
                                "Interrupted while waiting for task queue",
                                exception
                        );
                    }
                }
        );

        System.out.println("========== SIMULATION STARTED ==========");
        System.out.println("Run ID: " + runId);
        System.out.println("Account: " + accountNumber);
        System.out.println("Worker Threads: " + numberOfThreads);
        System.out.println("Total Transactions: " + totalTransactions);

        long startTime = System.nanoTime();

        for (int i = 1; i <= totalTransactions; i++) {

            int transactionId = i;

            executorService.submit(() -> {

                try {
                    String requestBody = """
                            {
                                "accountNumber": "%s",
                                "amount": 10,
                                "description": "Performance test"
                            }
                            """.formatted(accountNumber);

                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create(
                                    "http://localhost:8080/api/transactions/deposit"))
                            .timeout(Duration.ofSeconds(60))
                            .header("Content-Type", "application/json")
                            .header(
                                    "Idempotency-Key",
                                    "performance-" + runId + "-" + transactionId
                            )
                            .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                            .build();

                    HttpResponse<String> response = httpClient.send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

                    if (response.statusCode() >= 200
                            && response.statusCode() < 300) {
                        successCount.incrementAndGet();
                    } else {
                        failureCount.incrementAndGet();
                    }

                } catch (Exception exception) {

                    System.out.println(
                            "Transaction " + transactionId
                                    + " failed: " + exception.getMessage()
                    );

                    failureCount.incrementAndGet();

                } finally {

                    int completed = completedCount.incrementAndGet();

                    if (completed % 5000 == 0) {
                        System.out.println(
                                "Completed requests: " + completed
                        );
                    }
                }
            });
        }

        executorService.shutdown();

        boolean completed = executorService.awaitTermination(
                2,
                TimeUnit.HOURS
        );

        if (!completed) {
            executorService.shutdownNow();
            System.out.println("Simulation timed out.");
            return;
        }

        long endTime = System.nanoTime();

        double executionTimeSeconds =
                (endTime - startTime) / 1_000_000_000.0;

        double totalTps =
                completedCount.get() / executionTimeSeconds;

        double successfulTps =
                successCount.get() / executionTimeSeconds;

        double successRate = completedCount.get() == 0
                ? 0
                : (successCount.get() * 100.0) / completedCount.get();

        System.out.println("\n========== SIMULATION RESULTS ==========");
        System.out.println("Run ID: " + runId);
        System.out.println("Worker Threads: " + numberOfThreads);
        System.out.println("Total Transactions: " + totalTransactions);
        System.out.println("Successful Transactions: " + successCount.get());
        System.out.println("Failed Transactions: " + failureCount.get());
        System.out.println("Completed Requests: " + completedCount.get());
        System.out.printf("Success Rate: %.2f%%%n", successRate);
        System.out.printf("Execution Time: %.2f seconds%n",
                executionTimeSeconds);
        System.out.printf("Total Throughput: %.2f requests/second%n",
                totalTps);
        System.out.printf("Successful Throughput: %.2f TPS%n",
                successfulTps);

        System.out.println("========================================");
    }
}
