# TransactCore – Performance Testing Report

## 1. Introduction

After completing the main transaction features of TransactCore, I tested how the application performs when multiple deposit requests are sent at the same time.

The main purpose of this testing was to check whether the system could handle a large number of transactions without losing or incorrectly updating account balances.

For testing, I used 50,001 deposit requests and ran the simulator with different numbers of worker threads.

## 2. Testing Setup

The following setup was used for the performance test:

- **Project:** TransactCore
- **Backend:** Java and Spring Boot
- **Database:** MySQL
- **Operation tested:** Deposit
- **Amount per transaction:** ₹10
- **Requests in each main test:** 50,001
- **Worker threads:** 1, 5, 10 and 20
- **API endpoint:** `/api/transactions/deposit`

I created separate test accounts for each configuration so that the results could be checked independently.

The simulator sent requests to the running Spring Boot application and recorded the number of successful and failed requests, along with the total execution time.

## 3. Performance Test Results

I performed the tests with four different thread configurations. The results are shown below.

| Worker Threads | Total Requests | Execution Time | Throughput |
|---|---:|---:|---:|
| 1 | 50,001 | 538.29 seconds | 92.89 TPS |
| 5 | 50,001 | 391.42 seconds | 127.74 TPS |
| 10 | 50,001 | 416.78 seconds | 119.97 TPS |
| 20 | 50,001 | 337.23 seconds | 148.27 TPS |

All four official runs completed with 50,001 successful requests and zero failed requests.

## 4. Observations

During the testing, I noticed that increasing the number of worker threads did not always improve performance.

With one thread, the application processed approximately 92.89 transactions per second.

When I increased the thread count to five, the throughput improved to 127.74 TPS. This was a noticeable improvement compared with the first test.

However, the ten-thread test gave a slightly lower result of 119.97 TPS. This could be due to database contention or other resource limitations.

The twenty-thread test performed best, reaching 148.27 TPS. It was the fastest among the four configurations.

Compared with the one-thread test, the twenty-thread configuration improved throughput by approximately 59.6%.

## 5. Database Verification

After completing the tests, I checked the MySQL database to make sure that the successful transactions were actually saved.

The database results were:

| Account ID | Successful Transactions | Final Balance |
|---|---:|---:|
| 6 | 50,001 | ₹5,00,010 |
| 8 | 99,869 | ₹9,98,690 |
| 9 | 50,001 | ₹5,00,010 |
| 10 | 50,001 | ₹5,00,010 |

The first attempt of the five-thread test encountered some request timeouts. I stopped relying on that attempt and ran the test again.

However, when I checked the database, I found that some requests from the first attempt had already been processed successfully.

This is why account 8 has more transactions than the other accounts. The second attempt also used new idempotency keys, so those deposits were treated as new transactions.

I also checked the transaction status and failed transaction records. All 99,869 transactions for this account were marked as successful, and no failed transaction records were found.

This helped me understand that a timeout on the client side does not always mean that the transaction failed on the server.

## 6. Conclusion

Through this testing, I was able to check how TransactCore handles a large number of deposit requests with different thread configurations.

The application successfully processed more than 50,000 requests in each official test without any failed transactions.

The best result was obtained with 20 worker threads, which achieved 148.27 TPS.

I also observed that adding more threads does not guarantee better performance every time. Database activity and resource usage can affect the overall result.

Overall, this testing helped me verify the transaction processing behaviour of the application and understand the importance of concurrency and database performance.