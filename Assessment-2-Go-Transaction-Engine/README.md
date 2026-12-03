# Transaction Processing Engine

A modular, high-performance Go backend transaction processing engine built using Go standard libraries only.

## Overview

The **Transaction Processing Engine** provides core infrastructure for managing debit/credit card accounts, validating security credentials (SHA-256 PIN verification), executing balance updates, preventing double-spending, and maintaining immutable transaction histories via a RESTful HTTP API.

## Technologies Used

- **Language:** Go (1.22+)
- **Standard Library Only:** Zero external frameworks, ORMs, or third-party packages.
- **HTTP Routing:** Standard library `net/http` using modern pattern matching.
- **Data Exchange:** JSON format with strict payload validations.
- **In-Memory Storage:** Go maps protected with `sync.RWMutex` and atomic critical sections.
- **Security:** SHA-256 PIN hashing with constant-time verification (`crypto/subtle`). Plaintext PINs and PIN hashes are never stored in transaction records or output to logs.
- **Concurrency:** Thread-safe balance updates and transaction logging; simultaneous withdrawals cannot exceed available funds.

## Project Structure

```
transaction-processing-engine/
├── .gitignore               # Git ignore rules for Go binaries and temporary files
├── main.go                  # Application entry point, HTTP server bootstrap & graceful shutdown
├── go.mod                   # Go module definition (transaction-processing-engine)
├── models/
│   ├── card.go              # Card entity model and status constants (ACTIVE, BLOCKED)
│   └── transaction.go       # Transaction entity model, types, and statuses
├── storage/
│   ├── memory.go            # Thread-safe in-memory map storage with sample cards & atomic operations
│   └── memory_test.go       # Unit tests for in-memory storage operations
├── services/
│   ├── transaction_service.go # Core transaction, balance, and history business logic
│   ├── security.go          # SHA-256 PIN hashing and constant-time verification
│   └── security_test.go     # Unit tests for security and hashing functions
├── handlers/
│   ├── transaction.go       # POST /api/transaction HTTP handler
│   ├── balance.go           # GET /api/card/balance/{cardNumber} HTTP handler
│   ├── history.go           # GET /api/card/transactions/{cardNumber} HTTP handler
│   └── handlers_test.go     # Comprehensive API, integration, and concurrency test suite
├── utils/
│   └── response.go          # Standard JSON API response envelopes and status codes
├── Transaction_Processing_Engine.postman_collection.json # Complete Postman collection with test scripts
└── README.md                # Project documentation and specifications
```

## Pre-seeded Sample Cards

The in-memory storage preloads the following sample accounts for testing:

| Card Number | Card Holder | Test PIN (Plaintext) | Initial Balance | Status | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `4532750012345678` | Alice Smith | `1234` | $1,500.00 | `ACTIVE` | Primary active test card |
| `5425230087654321` | Bob Johnson | `9876` | $450.75 | `ACTIVE` | Secondary active test card |
| `4000123456789010` | Charlie Davis | `4321` | $100.00 | `BLOCKED` | Blocked test card |

> **Security Note:** Plaintext PINs are never stored in memory. The storage map only contains their SHA-256 hashes generated during initialization.

## REST API Specification

### 1. Process Transaction
- **Method:** `POST`
- **Path:** `/api/transaction`
- **Content-Type:** `application/json`
- **Body Example:**
  ```json
  {
    "cardNumber": "4532750012345678",
    "pin": "1234",
    "type": "withdraw",
    "amount": 100
  }
  ```
- **Supported Types:** `withdraw`, `topup`
- **Validation Pipeline (evaluated strictly in order):**
  1. Request method must be POST (`405 Method Not Allowed`).
  2. Request body must be valid JSON with all required fields (`400 Bad Request`).
  3. Card number must exist (`code: "05", message: "Invalid card"`).
  4. Card status must be ACTIVE (`code: "05", message: "Invalid card"`).
  5. PIN must match stored SHA-256 hash (`code: "06", message: "Invalid PIN"`).
  6. Transaction type must be withdraw or topup (`code: "02"`).
  7. Amount must be greater than zero and a valid finite number (`code: "02"`).
  8. Withdrawal must not exceed available balance (`code: "99", message: "Insufficient balance"`).

- **Success Response (HTTP 200 OK):**
  ```json
  {
    "code": "00",
    "message": "Transaction successful",
    "balance": 1400
  }
  ```

- **Failure Responses:**
  - *Invalid Card / Blocked Card:* `HTTP 400 Bad Request`
    ```json
    {
      "code": "05",
      "message": "Invalid card"
    }
    ```
  - *Invalid PIN:* `HTTP 400 Bad Request`
    ```json
    {
      "code": "06",
      "message": "Invalid PIN"
    }
    ```
  - *Insufficient Balance:* `HTTP 400 Bad Request`
    ```json
    {
      "code": "99",
      "message": "Insufficient balance"
    }
    ```
  - *Method Not Allowed:* `HTTP 405 Method Not Allowed`
    ```json
    {
      "code": "01",
      "message": "Method not allowed"
    }
    ```

### 2. Check Card Balance
- **Method:** `GET`
- **Path:** `/api/card/balance/{cardNumber}`
- **Success Response (HTTP 200 OK):**
  ```json
  {
    "code": "00",
    "message": "Balance inquiry successful",
    "cardNumber": "4532750012345678",
    "balance": 1500
  }
  ```
- **Error Response (HTTP 404 Not Found / 400 Bad Request):**
  ```json
  {
    "code": "05",
    "message": "Invalid card"
  }
  ```

### 3. Get Card Transaction History
- **Method:** `GET`
- **Path:** `/api/card/transactions/{cardNumber}`
- **Success Response (HTTP 200 OK):**
  ```json
  [
    {
      "transactionId": "tx_a1b2c3d4e5f6",
      "cardNumber": "4532750012345678",
      "type": "withdraw",
      "amount": 100,
      "status": "SUCCESS",
      "timestamp": "2026-11-30T17:15:00Z"
    }
  ]
  ```
- **Empty History Response (HTTP 200 OK):**
  ```json
  []
  ```
- **Nonexistent Card (HTTP 404 Not Found):**
  ```json
  {
    "code": "05",
    "message": "Invalid card"
  }
  ```

## Assessment Response Codes

| Code | HTTP Status | Meaning |
| :--- | :--- | :--- |
| `00` | 200 OK | Transaction successful / Balance inquiry successful |
| `01` | 405 Method Not Allowed | Method not allowed |
| `02` | 400 Bad Request | Invalid request / Invalid JSON / Missing fields / Invalid type / Invalid amount |
| `05` | 400 / 404 | Invalid card (nonexistent or blocked) |
| `06` | 400 Bad Request | Invalid PIN |
| `99` | 400 Bad Request | Insufficient balance |

## Installation and Setup

1. Ensure Go 1.22 or higher is installed:
   ```bash
   go version
   ```
2. Clone or open the repository folder:
   ```bash
   cd TransactionProcessingEngine
   ```
3. Initialize and tidy module dependencies:
   ```bash
   go mod tidy
   ```

## Running the Application

Start the HTTP server on port `8080`:
```bash
go run main.go
```

The server starts and outputs:
```
2026/11/30 23:01:00 Starting Transaction Processing Engine...
2026/11/30 23:01:00 In-memory storage initialized with 3 sample cards:
 - Card: 4532750012345678 | Holder: Alice Smith    | Balance: $ 1500.00 | Status: ACTIVE 
 - Card: 5425230087654321 | Holder: Bob Johnson    | Balance: $  450.75 | Status: ACTIVE 
 - Card: 4000123456789010 | Holder: Charlie Davis  | Balance: $  100.00 | Status: BLOCKED
2026/11/30 23:01:00 HTTP Server listening on http://localhost:8080
```
To shut down the server cleanly, press `Ctrl + C` (triggers graceful shutdown).

## Testing Instructions

### 1. Run Automated Test Suite
```bash
go test -count=1 -v ./...
```

### 2. Race Detector Note
On Windows systems, running `go test -race ./...` requires a GCC/MinGW C compiler (`CGO_ENABLED=1`). If GCC is not installed, Go reports `-race requires cgo`.
Concurrency safety is independently tested and verified via `TestConcurrentSimultaneousWithdrawals`, which executes 10 simultaneous withdrawals across concurrent goroutines on a shared account, proving that balance updates are atomic, double-spending is impossible, and no negative balance can occur.

### 3. Build Executable
```bash
go build ./...
```

## How to Import the Postman Collection

The project includes an assessment Postman collection file: `Transaction_Processing_Engine.postman_collection.json`.

1. Launch **Postman**.
2. Click the **Import** button (top left corner).
3. Drag and drop `Transaction_Processing_Engine.postman_collection.json` (or click **files** and browse to the project folder).
4. Start the application:
   ```bash
   go run main.go
   ```
5. In Postman, open the imported collection **Transaction Processing Engine**.
6. The collection includes 10 pre-configured requests (A through J):
   - **A. Successful Withdrawal** (`POST /api/transaction`)
   - **B. Successful Top-Up** (`POST /api/transaction`)
   - **C. Invalid Card** (`POST /api/transaction`)
   - **D. Invalid PIN** (`POST /api/transaction`)
   - **E. Blocked Card** (`POST /api/transaction`)
   - **F. Insufficient Balance** (`POST /api/transaction`)
   - **G. Invalid Transaction Type** (`POST /api/transaction`)
   - **H. Invalid Amount** (`POST /api/transaction`)
   - **I. Check Card Balance** (`GET /api/card/balance/4532750012345678`)
   - **J. View Transaction History** (`GET /api/card/transactions/4532750012345678`)
7. Each request includes automated test scripts (`pm.test`) that validate HTTP status codes, assessment response codes (`00`, `05`, `06`, `99`, `02`), and returned JSON schemas.
8. Click **Run collection** to run the complete test suite automatically in Postman.
