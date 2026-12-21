
-- =========================================================
-- TransactCore: Mandatory Banking Reports
-- Database: MySQL
-- =========================================================


-- 1. TOP 10 ACCOUNTS BY TRANSACTION VOLUME
--
-- Counts each transaction involving an account exactly once,
-- whether the account is the source or destination.

SELECT
    a.account_number,
    c.full_name AS customer_name,
    COUNT(*) AS transaction_volume
FROM (
         SELECT
             source_account_id AS account_id,
             id AS transaction_id
         FROM transactions
         WHERE source_account_id IS NOT NULL

         UNION

         SELECT
             destination_account_id AS account_id,
             id AS transaction_id
         FROM transactions
         WHERE destination_account_id IS NOT NULL
     ) AS transaction_accounts
         JOIN accounts a
              ON a.id = transaction_accounts.account_id
         JOIN customers c
              ON c.id = a.customer_id
GROUP BY
    a.id,
    a.account_number,
    c.full_name
ORDER BY transaction_volume DESC
    LIMIT 10;


-- 2. FAILED TRANSACTIONS GROUPED BY REASON
--
-- Displays the number of failed transactions for each
-- recorded failure reason.

SELECT
    failure_reason,
    COUNT(*) AS total_failed_transactions
FROM failed_transactions
GROUP BY failure_reason
ORDER BY total_failed_transactions DESC;


-- 3. DAILY TRANSACTION AMOUNT BY TRANSACTION TYPE
--
-- Only successful transactions are included.

SELECT
    DATE(created_at) AS transaction_date,
    transaction_type,
    COUNT(*) AS total_transactions,
    SUM(amount) AS total_amount
FROM transactions
WHERE status = 'SUCCESS'
GROUP BY
    DATE(created_at),
    transaction_type
ORDER BY
    transaction_date,
    transaction_type;


-- 4. ACCOUNTS WITH MORE THAN N TRANSACTIONS
--
-- Change @minimum_transactions to the required threshold.
-- Each account-transaction pair is counted once.

SET @minimum_transactions = 5;

SELECT
    a.account_number,
    c.full_name AS customer_name,
    COUNT(*) AS transaction_count
FROM (
         SELECT
             source_account_id AS account_id,
             id AS transaction_id
         FROM transactions
         WHERE source_account_id IS NOT NULL

         UNION

         SELECT
             destination_account_id AS account_id,
             id AS transaction_id
         FROM transactions
         WHERE destination_account_id IS NOT NULL
     ) AS transaction_accounts
         JOIN accounts a
              ON a.id = transaction_accounts.account_id
         JOIN customers c
              ON c.id = a.customer_id
GROUP BY
    a.id,
    a.account_number,
    c.full_name
HAVING COUNT(*) > @minimum_transactions
ORDER BY transaction_count DESC;


-- 5. COMPLETE TRANSACTION HISTORY FOR A CUSTOMER
--
-- Change @customer_id to the required customer ID.
-- Includes transactions involving any account owned by
-- the selected customer.

SET @customer_id = 1;

SELECT
    t.id,
    t.transaction_reference,
    t.transaction_type,
    t.status,
    t.amount,
    sa.account_number AS source_account,
    da.account_number AS destination_account,
    t.description,
    t.created_at
FROM transactions t
         LEFT JOIN accounts sa
                   ON sa.id = t.source_account_id
         LEFT JOIN accounts da
                   ON da.id = t.destination_account_id
WHERE EXISTS (
    SELECT 1
    FROM accounts a
    WHERE a.customer_id = @customer_id
      AND (
        a.id = t.source_account_id
            OR a.id = t.destination_account_id
        )
)
ORDER BY t.created_at DESC;
