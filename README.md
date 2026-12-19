# TransactCore – Banking Transaction Processing Engine

## About the Project

TransactCore is a banking transaction management project that I developed using Java, Spring Boot and MySQL.

The main purpose of this project is to handle banking operations such as deposits, withdrawals and money transfers while keeping account balances and transaction records correct.

While developing this project, I focused on handling multiple transactions at the same time, preventing duplicate requests and maintaining proper records of both successful and failed transactions.

## What This Project Can Do

- Create and manage customers and bank accounts.
- Deposit money into an account.
- Withdraw money from an account.
- Transfer money between two accounts.
- Check account balance and transaction history.
- Prevent duplicate transactions using idempotency keys.
- Handle invalid accounts and insufficient balance.
- Maintain records of failed transactions.
- Process multiple transaction requests concurrently.
- Maintain transaction consistency using database locking.

## Technologies I Used

- **Java** – Main programming language.
- **Spring Boot** – Used to develop the backend application and REST APIs.
- **Spring Data JPA and Hibernate** – Used for database operations.
- **MySQL** – Used to store customer, account and transaction details.
- **Maven** – Used for dependency management and building the project.
- **JUnit** – Used for testing.
- **Git and GitHub** – Used for version control.

## API Endpoints

The backend provides REST APIs for managing customers, accounts and banking transactions.

### Customer APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/customers` | Create a customer |
| GET | `/api/customers` | Get all customers |
| GET | `/api/customers/{id}` | Get customer by ID |

### Account APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/accounts` | Create an account |
| GET | `/api/accounts/{id}` | Get account by ID |
| GET | `/api/accounts/number/{accountNumber}` | Find account by account number |
| GET | `/api/accounts/customer/{customerId}` | Get accounts of a customer |

### Transaction APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/transactions/deposit` | Deposit money |
| POST | `/api/transactions/withdraw` | Withdraw money |
| POST | `/api/transactions/transfer` | Transfer money between accounts |
| GET | `/api/transactions/account/{accountNumber}/history` | Get account transaction history |
| GET | `/api/transactions/reference/{transactionReference}` | Get transaction details |
| GET | `/api/transactions/reference/{transactionReference}/status` | Check transaction status |

**Note:** Deposit, withdrawal and transfer requests require an `Idempotency-Key` header to prevent duplicate processing of the same request.

## Example Transaction Requests

The following examples show the JSON data used when calling the transaction APIs.

### 1. Deposit

**POST** `/api/transactions/deposit`

Header:

`Idempotency-Key: deposit-unique-001`

Request body:

```json
{
  "accountNumber": "123456789012",
  "amount": 1000.00,
  "description": "Monthly deposit"
}
```

### 2. Withdrawal

**POST** `/api/transactions/withdraw`

Header:

`Idempotency-Key: withdrawal-unique-001`

Request body:

```json
{
  "accountNumber": "123456789012",
  "amount": 500.00,
  "description": "Cash withdrawal"
}
```

### 3. Transfer

**POST** `/api/transactions/transfer`

Header:

`Idempotency-Key: transfer-unique-001`

Request body:

```json
{
  "sourceAccountNumber": "123456789012",
  "destinationAccountNumber": "987654321098",
  "amount": 250.00,
  "description": "Money transfer"
}
```

**Important:**
- The account numbers and idempotency keys above are examples.
- Use valid accounts from your database.
- Generate a new idempotency key for every new transaction.
- Reuse the same key when retrying the same request.

## Customer and Account Requests

### 1. Create a Customer

**POST** `/api/customers`

Request body:

```json
{
  "fullName": "Rahul Sharma",
  "email": "rahul@example.com",
  "phoneNumber": "9876543210"
}
```

The customer name and email are required. The phone number is optional.

### 2. Create a Bank Account

**POST** `/api/accounts`

Request body:

```json
{
  "customerId": 1,
  "accountType": "SAVINGS"
}
```

The account is created for an existing customer.

Supported account types:

- `SAVINGS`
- `CURRENT`

Both the customer ID and account type are required. The customer ID must belong to an existing customer.

## Project Structure

The project follows a layered structure to keep different responsibilities separate.

```text
src/main/java/com/banking/transactcore/
├── controller/    # Handles API requests
├── dto/           # Request and response objects
├── entity/        # Database entities
├── enums/         # Transaction and account types
├── exception/     # Exception handling
├── repository/    # Database operations
├── service/       # Business logic
└── simulator/     # Transaction performance testing

src/main/resources/
└── application.properties

src/test/java/
└── com/banking/transactcore/

docs/
├── performance-test-results.md
└── sql-performance-analysis.md
```

## Database Setup

I used MySQL as the database for this project.

First, create the database:

```sql
CREATE DATABASE banking_engine;
```

The application reads database configuration from environment variables:

- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`

Set these variables in your local environment before starting the application.

**Note:** Database credentials should not be uploaded to GitHub.

## How to Run the Project

Make sure Java, Maven and MySQL are installed and configured.

Open the project folder in the terminal and run:

```bash
mvn spring-boot:run
```

The backend application runs at:

`http://localhost:8080`

## Running Tests

To run all available tests:

```bash
mvn clean test
```

To run the concurrency test separately:

```bash
mvn clean test -Dtest=ConcurrencyTest
```

## Performance Testing

I also tested how the application handles multiple transaction requests.

The application was tested with 1, 5, 10 and 20 worker threads. Each official benchmark run processed 50,001 transactions.

The execution times, results and observations are documented here:

`docs/performance-test-results.md`

## SQL Performance Analysis

I used MySQL's `EXPLAIN` command to understand how important database queries were executed.

Based on the results, I added indexes for transaction history and failed transaction queries. I also checked a daily transaction report and observed that MySQL still preferred a full table scan.

More details are available here:

`docs/sql-performance-analysis.md`

## What I Learned

While building this project, I gained practical experience with Spring Boot, REST APIs, database transactions and SQL indexing.

One of the most important parts was understanding how concurrent withdrawals can affect an account balance and how database locking helps prevent incorrect results.

I also learned how idempotency helps prevent the same transaction request from being processed more than once.

## Future Improvements

- Build a simple frontend to interact with the banking APIs.
- Improve reporting queries as the database grows.
- Add more automated tests.
- Improve application monitoring and performance tracking.

---

**Developed by:** Piyush Pandey