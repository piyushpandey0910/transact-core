# SQL Performance Analysis

## 1. Introduction

Today, I worked on checking and improving the performance of some important SQL queries in my banking project.

I used MySQL's `EXPLAIN` command to understand how queries were being executed, whether indexes were being used, and whether MySQL was doing extra sorting or scanning operations.

## 2. Transaction History Query

First, I checked a query that fetches successful transactions for a particular account and displays the latest transactions first.

Initially, MySQL was using only the existing account ID index and was performing an extra sorting operation.

To improve this, I created a composite index:

`idx_transaction_source_status_created`

It contains:
- source_account_id
- status
- created_at

After creating the index, I ran `EXPLAIN` again. MySQL started using the new index, and the separate filesort operation was no longer required.

## 3. Failed Transaction Query

Next, I checked a query that fetches failed transactions based on their failure reason and displays the latest records first.

Initially, MySQL was scanning the complete table and also performing an extra sorting operation.

I created another composite index:

`idx_failed_reason_date`

It contains:
- failure_reason
- failed_at

After adding this index, MySQL started using it instead of performing a full table scan. The execution plan also showed a backward index scan instead of filesort.

## 4. Daily Transaction Report

After that, I checked a query that calculates the total number and amount of transactions for each day and transaction type.

Initially, MySQL was scanning the complete transactions table. It was also using a temporary table and filesort for grouping and sorting.

I added an index:

`idx_transaction_created_at`

This index is created on the `created_at` column.

I also ran `ANALYZE TABLE transactions` to refresh the table statistics. However, even after that, MySQL continued to choose a full table scan.

The index was available as a possible option, but the optimizer decided that scanning the table was a better choice for this query. So, this query still needs further optimization if the reporting workload increases.

## 5. What I Learned

While working on these queries, I understood a few important things:

- Composite indexes can help when queries filter and sort using multiple columns.
- The order of columns in a composite index matters.
- An index does not always guarantee better performance.
- MySQL chooses an execution plan based on its cost estimates.
- Extra indexes can also affect insert and update performance.

## 6. Conclusion

I analyzed three important queries using EXPLAIN and added indexes based on what I observed.

The transaction history and failed transaction queries started using their new indexes successfully. The daily transaction report still uses a full table scan.

This exercise helped me understand how indexes work in practice and how to use EXPLAIN to identify possible database performance issues.