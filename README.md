# TransactCore – Banking Transaction Processing Engine

## About the Project

TransactCore is a banking transaction processing application developed using Java, Spring Boot and MySQL.

The project handles essential banking operations such as deposits, withdrawals and fund transfers while maintaining accurate account balances and transaction records.

The main focus of this project is transaction integrity, concurrent request handling, duplicate request prevention and reliable recording of successful and failed transactions.

It also includes a web-based dashboard for interacting with the banking APIs.

## Key Features

- Customer registration and bank account creation.
- Deposit and withdrawal operations.
- Transfers between bank accounts.
- Account balance and transaction history.
- Idempotency-based duplicate request prevention.
- Validation for invalid accounts and insufficient balances.
- Persistent recording of failed transactions.
- Concurrent transaction processing.
- Database locking to maintain transaction consistency.
- Application-level transaction logging.
- SQL reporting and performance analysis.
- Web-based banking dashboard.

## Technologies Used

| Technology | Purpose |
|---|---|
| Java | Backend programming language |
| Spring Boot | REST API development |
| Spring Data JPA | Database access |
| Hibernate | ORM and persistence |
| MySQL | Relational database |
| Maven | Build and dependency management |
| JUnit | Automated testing |
| HTML, CSS, JavaScript | Frontend dashboard |
| Git and GitHub | Version control |

## Project Architecture

The application follows a layered architecture:

- **Controller:** Handles incoming REST API requests.
- **Service:** Contains business logic and transaction processing.
- **Repository:** Handles database operations.
- **Entity:** Represents database tables.
- **DTO:** Manages API request and response data.
- **Exception:** Handles application errors.
- **Simulator:** Supports transaction performance testing.

The frontend dashboard is served directly by Spring Boot from the static resources directory.

## API Endpoints

### Customer APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/customers` | Create a customer |
| GET | `/api/customers` | Get all customers |
| GET | `/api/customers/{id}` | Get customer by ID |

### Account APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/accounts` | Create a bank account |
| GET | `/api/accounts/{id}` | Get account by ID |
| GET | `/api/accounts/number/{accountNumber}` | Get account by account number |
| GET | `/api/accounts/customer/{customerId}` | Get accounts of a customer |

### Transaction APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/transactions/deposit` | Deposit money |
| POST | `/api/transactions/withdraw` | Withdraw money |
| POST | `/api/transactions/transfer` | Transfer money |
| GET | `/api/transactions/account/{accountNumber}/history` | Get account transaction history |
| GET | `/api/transactions/reference/{transactionReference}` | Get transaction details |
| GET | `/api/transactions/reference/{transactionReference}/status` | Check transaction status |

**Idempotency:** Deposit, withdrawal and transfer requests require an `Idempotency-Key` header. Reusing the same key with the same request prevents duplicate processing. Reusing it with a different payload results in a conflict.

## Example API Requests

### 1. Deposit

**POST** `/api/transactions/deposit`

Header:

`Idempotency-Key: deposit-unique-001`

Request:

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

Request:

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

Request:

```json
{
  "sourceAccountNumber": "123456789012",
  "destinationAccountNumber": "987654321098",
  "amount": 250.00,
  "description": "Money transfer"
}
```

The account numbers and idempotency keys are illustrative examples. Use valid accounts from your database and generate unique keys for new transactions.

Reuse the same key only when retrying the same request.

## Customer and Account Creation

### Create a Customer

**POST** `/api/customers`

```json
{
  "fullName": "Rahul Sharma",
  "email": "rahul@example.com",
  "phoneNumber": "9876543210"
}
```

### Create a Bank Account

**POST** `/api/accounts`

```json
{
  "customerId": 1,
  "accountType": "SAVINGS"
}
```

Supported account types:

- `SAVINGS`
- `CURRENT`

An account must belong to an existing customer.

## Project Structure

```text
transact-core/
├── docs/
│   ├── architecture.md
│   ├── design-note.md
│   ├── er-diagram.md
│   ├── performance-test-results.md
│   ├── reporting-queries.sql
│   ├── sample-logs.md
│   └── sql-performance-analysis.md
│
├── src/
│   ├── main/
│   │   ├── java/com/banking/transactcore/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   ├── entity/
│   │   │   ├── enums/
│   │   │   ├── exception/
│   │   │   ├── repository/
│   │   │   ├── service/
│   │   │   └── simulator/
│   │   │
│   │   └── resources/
│   │       ├── static/
│   │       │   ├── css/
│   │       │   ├── js/
│   │       │   └── index.html
│   │       └── application.properties
│   │
│   └── test/
│       └── java/com/banking/transactcore/
│
├── .mvn/
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```

## Database Setup

MySQL is used to store customer, account and transaction information.

Create the database:

```sql
CREATE DATABASE banking_engine;
```

Configure the following environment variables before starting the application:

- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`

Example URL:

```text
jdbc:mysql://localhost:3306/banking_engine
```

Use your own local MySQL credentials. Never commit database passwords or sensitive configuration to GitHub.

The application uses an existing MySQL schema. Ensure the required tables, indexes and constraints are created before starting the application. Hibernate schema generation is disabled.

## How to Run the Application

### Prerequisites

- Java 25
- Maven 3.9+
- MySQL 8.0+

### Step 1: Clone the repository

```bash
git clone https://github.com/piyushpandey0910/transact-core.git
cd transact-core
```

### Step 2: Configure MySQL

Create the `banking_engine` database and configure the required environment variables.

### Step 3: Start the application

Using Maven:

```bash
mvn spring-boot:run
```

Alternatively, on Windows, if the Maven wrapper is present:

```powershell
.\mvnw.cmd spring-boot:run
```

### Step 4: Open the dashboard

Visit:

`http://localhost:8080`

The frontend is included in the Spring Boot static resources, so no separate frontend server is needed.

## Running Tests

Run the complete test suite:

```bash
mvn clean test
```

Run individual integration tests:

```bash
mvn test -Dtest=ConcurrencyTest
mvn test -Dtest=IdempotencyTest
mvn test -Dtest=TransferTest
mvn test -Dtest=FailedTransferTest
mvn test -Dtest=FailedTransactionRecordingTest
mvn test -Dtest=InsufficientBalanceTest
```

The tests cover transaction processing, concurrent operations, idempotency, insufficient balance handling and failed transaction recording.

## Performance Testing

The application was benchmarked using 50,001 simulated transactions with different worker thread configurations:

- 1 thread
- 5 threads
- 10 threads
- 20 threads

Execution time, successful and failed transactions, throughput and observations are documented in:

`docs/performance-test-results.md`

## SQL Reporting and Performance Analysis

The project includes five SQL reporting queries covering:

- Top accounts by transaction volume.
- Failed transactions grouped by failure reason.
- Daily transaction summaries.
- Accounts with more than a specified number of transactions.
- Complete transaction history for a customer.

The queries are available in:

`docs/reporting-queries.sql`

Database query execution plans were studied using MySQL `EXPLAIN`. Indexes were evaluated for transaction history, failed transaction queries and daily transaction reports.

Detailed findings are available in:

`docs/sql-performance-analysis.md`

## Additional Documentation

| Document | Description |
|---|---|
| [Architecture](docs/architecture.md) | Application architecture and components |
| [ER Diagram](docs/er-diagram.md) | Database entities and relationships |
| [Design Note](docs/design-note.md) | Important technical design decisions |
| [Performance Results](docs/performance-test-results.md) | Transaction benchmark results |
| [SQL Reporting Queries](docs/reporting-queries.sql) | Five reporting queries |
| [Sample Logs](docs/sample-logs.md) | Examples of application transaction logs |
| [SQL Performance Analysis](docs/sql-performance-analysis.md) | EXPLAIN analysis and indexing observations |

## What I Learned

Building TransactCore helped me gain practical experience in:

- Developing REST APIs using Spring Boot.
- Managing database transactions using Spring Data JPA.
- Handling concurrent banking operations.
- Using pessimistic locking to protect account balances.
- Implementing idempotency to prevent duplicate requests.
- Designing database indexes and analyzing SQL execution plans.
- Writing integration tests for transaction integrity.
- Measuring application throughput under concurrent workloads.

## Future Improvements

- Add authentication and role-based authorization.
- Improve reporting query performance for larger datasets.
- Add more automated edge-case and failure-recovery tests.
- Introduce application monitoring and health metrics.
- Further improve scalability and performance.

---

**Developed by:** Piyush Pandey