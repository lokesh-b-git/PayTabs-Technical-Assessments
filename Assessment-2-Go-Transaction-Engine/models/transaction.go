package models

import "time"

// TransactionType defines the allowed operations for a transaction.
type TransactionType string

const (
	// TypeWithdraw represents a balance withdrawal operation.
	TypeWithdraw TransactionType = "withdraw"
	// TypeTopup represents a balance top-up operation.
	TypeTopup TransactionType = "topup"
)

// TransactionStatus represents the final status of a processed transaction.
type TransactionStatus string

const (
	// StatusSuccess indicates the transaction completed successfully.
	StatusSuccess TransactionStatus = "SUCCESS"
	// StatusFailed indicates the transaction failed.
	StatusFailed TransactionStatus = "FAILED"
)

// Transaction represents a financial transaction record.
type Transaction struct {
	TransactionID string            `json:"transactionId"`
	CardNumber    string            `json:"cardNumber"`
	Type          TransactionType   `json:"type"`
	Amount        float64           `json:"amount"`
	Status        TransactionStatus `json:"status"`
	Timestamp     time.Time         `json:"timestamp"`
}
