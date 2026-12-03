# Banking Transaction Processing System

Initial project setup for the Banking Transaction Processing System assessment.

## Architecture

```
BankingTransactionSystem/
├── system1/      # System 1 – Transaction Gateway (Spring Boot, Port 8081)
├── system2/      # System 2 – Banking Core (Spring Boot, Port 8082)
├── frontend/     # React.js Frontend (Port 3000)
└── README.md
```

## Technology Stack

- **Backend**: Java 17, Spring Boot 3.3.5, Spring Security, Spring Web (REST APIs), Spring Data JPA, Spring Validation, Maven, H2 In-Memory Database
- **Frontend**: React.js (Vite)
- **Security**: Spring Security (configured for SHA-256 PIN hashing in later milestones)

## Application Ports

| Application | Role | Port | H2 Database |
| --- | --- | --- | --- |
| `system1` | Transaction Gateway | `8081` | `jdbc:h2:mem:system1db` |
| `system2` | Banking Core | `8082` | `jdbc:h2:mem:system2db` |
| `frontend` | React UI | `3000` | N/A |

## Starting the Applications

### 1. System 1 (Transaction Gateway)
```bash
cd system1
mvn spring-boot:run
```

### 2. System 2 (Banking Core)
```bash
cd system2
mvn spring-boot:run
```

### 3. Frontend (React)
```bash
cd frontend
npm install
npm run dev
```

## Database & Sample Test Data (System 2)

System 2 uses an H2 in-memory database (`jdbc:h2:mem:system2db`) managed by Spring Data JPA / Hibernate (`ddl-auto=update`).

- **H2 Console**: `http://localhost:8082/h2-console` (JDBC URL: `jdbc:h2:mem:system2db`, Username: `sa`, Password: empty)
- **Tables**:
  - `cards` (`card_id`, `card_number`, `hashed_pin`, `cardholder_name`, `balance`, `customer_id`)
  - `transactions` (`transaction_id`, `card_number`, `transaction_type`, `amount`, `status`, `timestamp`, `decline_reason`)

### Sample Test Cards

On startup, `DataInitializer` seeds two sample customer cards with SHA-256 hashed PINs (plaintext PINs are never stored in the database):

| Card Number | Cardholder Name | Customer ID | Initial Balance | Test PIN |
| --- | --- | --- | --- | --- |
| `4111111111111111` | Alice Johnson | `CUST-1001` | `5000.00` | `1234` |
| `5500000000000002` | Bob Smith | `CUST-1002` | `1500.00` | `5678` |

## PIN Security Approach

- **SHA-256 Hashing**: PINs are hashed with SHA-256 (`UTF-8`) via `PinHashUtil.hashPin()` before storage. Plaintext PINs are never persisted.
- **Constant-Time Verification**: `PinHashUtil.matches()` hashes the candidate PIN and compares digests using `MessageDigest.isEqual()` to prevent timing side-channels.
- **Validation & Schema Enforcement**: `Card.hashedPin` enforces a 64-character hexadecimal SHA-256 format (`^[a-fA-F0-9]{64}$`) and `length = 64`, rejecting plaintext PINs at persistence time.
- **Serialization & Log Protection**:
  - `Card.hashedPin` is annotated with `@JsonIgnore` and excluded from `CardSummaryDto` so PIN hashes are never returned in API responses.
  - `Card.toString()` masks the card number and redacts `hashedPin` (`[PROTECTED]`).
  - Hibernate bind-parameter logging (`org.hibernate.orm.jdbc.bind`, `BasicBinder`) and HTTP request payload logging (`CommonsRequestLoggingFilter`) are disabled in `application.properties`.

## System 2 Transaction Processing API (`POST /process`)

- **Endpoint**: `POST http://localhost:8082/process`
- **Content-Type**: `application/json`

### Sample Request (Withdrawal)
```json
{
  "card_number": "4111111111111111",
  "pin": "1234",
  "amount": 500,
  "type": "withdraw"
}
```

### Sample Response (`SUCCESS`)
```json
{
  "transaction_id": 1,
  "card_number": "4111111111111111",
  "type": "withdraw",
  "amount": 500.00,
  "status": "SUCCESS",
  "balance": 4500.00,
  "decline_reason": null,
  "timestamp": "2026-12-02T20:10:00"
}
```

### Sample Response (`DECLINED`)
```json
{
  "transaction_id": 2,
  "card_number": "4111111111111111",
  "type": "withdraw",
  "amount": 9000.00,
  "status": "DECLINED",
  "balance": 4500.00,
  "decline_reason": "INSUFFICIENT_BALANCE",
  "timestamp": "2026-12-02T20:10:05"
}
```

### Supported Decline Reasons & Test Cases
- `INVALID_TRANSACTION_TYPE`: `type` is not `"withdraw"` or `"topup"`
- `INVALID_AMOUNT`: `amount` is null, zero, or negative
- `INVALID_CARD`: `card_number` does not exist
- `INVALID_PIN`: `pin` does not match the stored SHA-256 hash
- `INSUFFICIENT_BALANCE`: withdrawal `amount` exceeds available card balance

## System 1 Transaction Gateway API (`POST /transaction`)

- **Endpoint**: `POST http://localhost:8081/transaction`
- **Content-Type**: `application/json`

### Validation & Card-Range Rules
- `card_number` must not be blank.
- `pin` must not be blank (never logged or returned in responses).
- `amount` must be greater than `0`.
- `type` must be `"withdraw"` or `"topup"` (case-insensitive).
- Only card numbers starting with `'4'` are supported. Unsupported card ranges are declined with `CARD_RANGE_NOT_SUPPORTED`.

### Sample Request (Accepted)
```json
{
  "card_number": "4111111111111111",
  "pin": "1234",
  "amount": 500,
  "type": "withdraw"
}
```

### Sample Response (`ACCEPTED` / Routed `SUCCESS`)
```json
{
  "transaction_id": 1,
  "card_number": "4111111111111111",
  "type": "withdraw",
  "amount": 500.00,
  "status": "SUCCESS",
  "balance": 4500.00,
  "message": "Transaction processed successfully",
  "timestamp": "2026-12-02T20:32:00"
}
```

### Sample Response (`CARD_RANGE_NOT_SUPPORTED`)
```json
{
  "card_number": "5500000000000002",
  "type": "topup",
  "amount": 200,
  "status": "DECLINED",
  "decline_reason": "CARD_RANGE_NOT_SUPPORTED",
  "message": "Only cards starting with '4' are supported",
  "timestamp": "2026-12-02T20:32:05"
}
```

## End-to-End System 1 → System 2 Transaction Flow

1. Client sends `POST http://localhost:8081/transaction` to **System 1** (`system1`).
2. System 1 validates required fields (`card_number`, `pin`, `amount > 0`, `type` in `withdraw`/`topup`). Invalid requests return `400 Bad Request` (`REJECTED`) without contacting System 2.
3. System 1 checks card-number range (`startsWith("4")`). Unsupported ranges return `200 OK` (`DECLINED`, `CARD_RANGE_NOT_SUPPORTED`) without contacting System 2.
4. Valid, supported requests are forwarded via `RestTemplate` (configured in `system1/src/main/resources/application.properties` via `system2.base-url=http://localhost:8082`) to **System 2** (`POST http://localhost:8082/process`).
5. System 2 validates card existence, verifies PIN against the SHA-256 hash, acquires a pessimistic write lock on the card, updates balance, persists the `Transaction`, and returns `SUCCESS` or `DECLINED`.
6. System 1 maps System 2's response back to the client, or returns structured `503` (`SYSTEM2_UNAVAILABLE`), `504` (`SYSTEM2_TIMEOUT`), or `502` (`SYSTEM2_ERROR`) responses if System 2 cannot be reached.

### Running Both Backend Services Together

Start **System 2** first, then **System 1** in separate terminals:
```bash
# Terminal 1 - System 2 (Port 8082)
cd system2
mvn spring-boot:run

# Terminal 2 - System 1 (Port 8081)
cd system1
mvn spring-boot:run
```

## Authentication & Role-Based Authorization

Both System 1 and System 2 use **stateless JWT (HS256) authentication** and **BCrypt password hashing**.

### Login Endpoint
- **Endpoint**: `POST http://localhost:8082/auth/login`
- **Request**:
```json
{
  "username": "admin",
  "password": "admin123"
}
```
- **Response**:
```json
{
  "token": "<jwt-token>",
  "token_type": "Bearer",
  "username": "admin",
  "role": "SUPER_ADMIN"
}
```

### Sample Development Credentials
| Username | Password | Role | Customer ID |
| --- | --- | --- | --- |
| `admin` | `admin123` | `SUPER_ADMIN` | N/A |
| `alice` | `alice123` | `CUSTOMER` | `CUST-1001` |
| `bob` | `bob123` | `CUSTOMER` | `CUST-1002` |

### Token Usage
Include the JWT in the `Authorization` header for all protected endpoints:
```text
Authorization: Bearer <jwt-token>
```
When System 1 (`POST /transaction`) calls System 2 (`POST /process`), System 1 forwards the authenticated user's `Bearer` token to System 2.

### Protected Endpoints & Roles
| Service | Endpoint | Allowed Roles |
| --- | --- | --- |
| System 2 | `POST /auth/login` | Public |
| System 1 & 2 | `GET /health` | Public |
| System 1 | `POST /transaction` | `CUSTOMER`, `SUPER_ADMIN` |
| System 2 | `POST /process` | `CUSTOMER` (own card only), `SUPER_ADMIN` |
| System 2 | `GET /admin/transactions`, `GET /admin/dashboard`, `GET /admin/transactions/{transactionId}` | `SUPER_ADMIN` |
| System 2 | `GET /customer/account`, `GET /customer/{customerId}/account` | `CUSTOMER` (own `customerId` only) |

## Super Admin Transaction Monitoring APIs (System 2)

All `/admin/**` endpoints require `Authorization: Bearer <jwt-token>` with role `SUPER_ADMIN` (`CUSTOMER` receives `403 Forbidden`; unauthenticated requests receive `401 Unauthorized`). Card numbers are masked (`****XXXX`) and PINs/hashes are never exposed.

### 1. Dashboard Summary (`GET /admin/dashboard`)
```json
{
  "total_transactions": 4,
  "successful_transactions": 2,
  "declined_transactions": 2,
  "total_withdrawal_amount": 500.00,
  "total_topup_amount": 1200.00,
  "registered_customers": 2
}
```

### 2. Paginated & Filtered Transactions (`GET /admin/transactions`)
Optional query parameters:
- `status`: `SUCCESS` or `DECLINED`
- `type`: `WITHDRAW` or `TOPUP`
- `cardNumber`: exact 16-digit card number
- `startDate` / `endDate`: ISO-8601 date-time (`2026-12-01T00:00:00`)
- `page` (default `0`), `size` (default `20`, max `100`)
- `sortBy` (`timestamp`, `amount`, `status`, `transactionType`, `transactionId`), `sortDir` (`asc` or `desc`)

```json
{
  "content": [
    {
      "transaction_id": 1,
      "card_number": "****1111",
      "type": "withdraw",
      "amount": 500.00,
      "status": "SUCCESS",
      "decline_reason": null,
      "timestamp": "2026-12-02T20:10:00"
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 1,
  "total_pages": 1,
  "last": true
}
```

### 3. Transaction Details (`GET /admin/transactions/{transactionId}`)
Returns a single `AdminTransactionDto` (masked card number) or `404 Not Found` if the ID does not exist.

## Customer APIs (System 2)

All `/customer/**` endpoints require `Authorization: Bearer <jwt-token>` with role `CUSTOMER` (`SUPER_ADMIN` and mismatched customer requests receive `403 Forbidden`; unauthenticated requests receive `401 Unauthorized`). Customer identity is derived strictly from the JWT token, and card numbers are masked (`****XXXX`).

Sample customer login credentials (see [Sample Development Credentials](#sample-development-credentials)):
- `alice` / `alice123` (`CUST-1001`, card `4111111111111111`, PIN `1234`)
- `bob` / `bob123` (`CUST-1002`, card `5500000000000002`, PIN `5678`)

### 1. Customer Account (`GET /customer/account`)
```json
{
  "customer_id": "CUST-1001",
  "customer_name": "Alice Johnson",
  "card_number": "****1111",
  "current_balance": 5000.00,
  "account_status": "ACTIVE"
}
```

### 2. Customer Transaction History (`GET /customer/transactions`)
Optional query parameters:
- `status`: `SUCCESS` or `DECLINED`
- `type`: `WITHDRAW` or `TOPUP`
- `page` (default `0`), `size` (default `20`, max `100`)
- `sortDir` (`asc` or `desc`, sorted by `timestamp`)

```json
{
  "content": [
    {
      "transaction_id": 1,
      "card_number": "****1111",
      "type": "withdraw",
      "amount": 200.00,
      "status": "SUCCESS",
      "decline_reason": null,
      "timestamp": "2026-12-01T09:00:00"
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 1,
  "total_pages": 1,
  "last": true
}
```

### 3. Customer Top-Up (`POST /customer/topup`)
- **Request**:
```json
{
  "card_number": "4111111111111111",
  "pin": "1234",
  "amount": 500
}
```
- **Response (`SUCCESS`)**:
```json
{
  "transaction_id": 10,
  "card_number": "****1111",
  "type": "topup",
  "amount": 500,
  "status": "SUCCESS",
  "balance": 5500.00,
  "decline_reason": null,
  "timestamp": "2026-12-03T20:10:00"
}
```







